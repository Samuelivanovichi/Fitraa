package com.fitraa.infrastructure.ingestion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.exercise.ingestion.ExerciseDbRecord;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ExerciseDbSourceParser {

    private static final int MAX_API_PAGES = 200;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public ExerciseDbSourceParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public List<ExerciseDbRecord> readFromFile(Path filePath) throws IOException {
        try (InputStream input = Files.newInputStream(filePath)) {
            JsonNode root = objectMapper.readTree(input);
            return extractRecordsFromNode(root);
        }
    }

    public List<ExerciseDbRecord> readFromJsonString(String json) throws IOException {
        JsonNode root = objectMapper.readTree(json);
        return extractRecordsFromNode(root);
    }

    public List<ExerciseDbRecord> fetchFromApiUrl(
            String initialUrl,
            String apiKeyHeader,
            String apiKey,
            int maxItems
    ) throws IOException, InterruptedException {
        List<ExerciseDbRecord> allRecords = new ArrayList<>();
        String currentUrl = initialUrl;
        int pageCount = 0;

        URI initialUri = URI.create(initialUrl);
        if (!HttpMediaDownloaderAdapter.isSafePublicUri(initialUri)) {
            throw new IOException("Blocked unsafe ExerciseDB API URL (SSRF defense).");
        }
        String allowedScheme = initialUri.getScheme();
        String allowedHost = initialUri.getHost();
        int allowedPort = initialUri.getPort();

        while (currentUrl != null && !currentUrl.isBlank() && pageCount < MAX_API_PAGES) {
            pageCount++;
            URI pageUri = URI.create(currentUrl);
            if (!HttpMediaDownloaderAdapter.isSafePublicUri(pageUri)) {
                throw new IOException("Blocked unsafe pagination URL (SSRF defense).");
            }
            boolean sameOrigin = allowedScheme != null && allowedScheme.equalsIgnoreCase(pageUri.getScheme())
                    && allowedHost != null && allowedHost.equalsIgnoreCase(pageUri.getHost())
                    && allowedPort == pageUri.getPort();

            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(pageUri)
                    .GET()
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json")
                    .header("User-Agent", "FITRAA-Catalog-Ingestor/1.0");

            // Never leak API keys to cross-origin nextPage URLs
            if (sameOrigin && apiKeyHeader != null && !apiKeyHeader.isBlank() && apiKey != null && !apiKey.isBlank()) {
                reqBuilder.header(apiKeyHeader.trim(), apiKey.trim());
            }

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("ExerciseDB API returned HTTP " + response.statusCode() + " for " + currentUrl);
            }

            JsonNode root = objectMapper.readTree(response.body());
            List<ExerciseDbRecord> pageRecords = extractRecordsFromNode(root);
            allRecords.addAll(pageRecords);

            if (maxItems > 0 && allRecords.size() >= maxItems) {
                return allRecords.subList(0, maxItems);
            }

            currentUrl = extractNextPageUrl(root);
        }

        return allRecords;
    }

    private List<ExerciseDbRecord> extractRecordsFromNode(JsonNode root) {
        JsonNode arrayNode = root;
        if (root.isObject() && root.has("data") && root.get("data").isArray()) {
            arrayNode = root.get("data");
        } else if (root.isObject() && root.has("exercises") && root.get("exercises").isArray()) {
            arrayNode = root.get("exercises");
        }

        if (!arrayNode.isArray()) {
            return List.of();
        }

        List<ExerciseDbRecord> records = new ArrayList<>();
        for (JsonNode item : arrayNode) {
            ExerciseDbRecord parsed = parseSingleItem(item);
            if (parsed != null) {
                records.add(parsed);
            }
        }
        return records;
    }

    private ExerciseDbRecord parseSingleItem(JsonNode node) {
        String externalId = firstNonBlank(text(node, "exerciseId"), text(node, "id"), text(node, "externalId"));
        String nameEn = firstNonBlank(text(node, "name"), text(node, "nameEn"));
        if (externalId == null || nameEn == null) {
            return null;
        }

        String bodyPart = firstNonBlank(
                firstArrayString(node, "bodyParts"),
                text(node, "bodyPart"),
                "general"
        );
        String targetMuscle = firstNonBlank(
                firstArrayString(node, "targetMuscles"),
                text(node, "target"),
                text(node, "targetMuscle"),
                "full body"
        );
        String equipment = firstNonBlank(
                firstArrayString(node, "equipments"),
                text(node, "equipment"),
                "body weight"
        );

        List<String> secondaryMuscles = readStringList(node, "secondaryMuscles");
        List<String> instructionsEn = readStringList(node, "instructions");
        List<String> instructionsPt = readStringList(node, "instructionsPt");

        String mediaUrl = firstNonBlank(text(node, "gifUrl"), text(node, "imageUrl"), text(node, "mediaUrl"));

        return new ExerciseDbRecord(
                externalId,
                nameEn,
                text(node, "namePt"),
                bodyPart,
                targetMuscle,
                secondaryMuscles,
                equipment,
                instructionsEn,
                instructionsPt.isEmpty() ? null : instructionsPt,
                text(node, "explanationPt"),
                text(node, "purposePt"),
                mediaUrl
        );
    }

    private String extractNextPageUrl(JsonNode root) {
        if (!root.isObject() || !root.has("metadata")) {
            return null;
        }
        JsonNode metadata = root.get("metadata");
        String nextPage = text(metadata, "nextPage");
        if (nextPage != null && (nextPage.startsWith("http://") || nextPage.startsWith("https://"))) {
            return nextPage;
        }
        return null;
    }

    private static String text(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        String value = node.get(field).asText();
        return (value != null && !value.isBlank()) ? value.trim() : null;
    }

    private static String firstArrayString(JsonNode node, String field) {
        if (node == null || !node.has(field) || !node.get(field).isArray()) {
            return null;
        }
        for (JsonNode elem : node.get(field)) {
            if (elem != null && !elem.isNull() && !elem.asText().isBlank()) {
                return elem.asText().trim();
            }
        }
        return null;
    }

    private static List<String> readStringList(JsonNode node, String field) {
        if (node == null || !node.has(field) || !node.get(field).isArray()) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        for (JsonNode elem : node.get(field)) {
            if (elem != null && !elem.isNull() && !elem.asText().isBlank()) {
                list.add(elem.asText().trim());
            }
        }
        return list;
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate;
            }
        }
        return null;
    }
}
