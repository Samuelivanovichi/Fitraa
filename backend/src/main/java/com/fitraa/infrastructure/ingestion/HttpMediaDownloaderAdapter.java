package com.fitraa.infrastructure.ingestion;

import com.fitraa.application.exercise.port.MediaDownloaderPort;
import com.fitraa.infrastructure.config.ExerciseIngestionProperties;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class HttpMediaDownloaderAdapter implements MediaDownloaderPort {

    private static final Logger log = LoggerFactory.getLogger(HttpMediaDownloaderAdapter.class);
    private static final int MAX_MEDIA_BYTES = 10 * 1024 * 1024; // 10 MB

    private final HttpClient httpClient;
    private final Duration requestTimeout;
    private final boolean downloadEnabled;

    public HttpMediaDownloaderAdapter(ExerciseIngestionProperties properties) {
        this.requestTimeout = Duration.ofSeconds(properties.mediaTimeoutSeconds());
        this.downloadEnabled = properties.downloadMedia();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.requestTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public Optional<DownloadedMedia> download(String sourceUrl) {
        if (!downloadEnabled || sourceUrl == null || sourceUrl.isBlank()) {
            return Optional.empty();
        }

        URI uri;
        try {
            uri = URI.create(sourceUrl.trim());
            if (!isSafePublicUri(uri)) {
                log.warn("Blocked unsafe/internal media URL (SSRF defense): {}", uri.getHost());
                return Optional.empty();
            }
        } catch (IllegalArgumentException ex) {
            log.warn("Invalid exercise media URL '{}': {}", sourceUrl, ex.getMessage());
            return Optional.empty();
        }

        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .GET()
                    .timeout(requestTimeout)
                    .header("User-Agent", "FITRAA-Catalog-Ingestor/1.0")
                    .header("Accept", "image/gif,image/webp,image/png,image/jpeg,*/*;q=0.5")
                    .build();

            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    log.debug("Media download returned HTTP {} for {}", response.statusCode(), sourceUrl);
                    return Optional.empty();
                }

                byte[] bytes = readBounded(body, MAX_MEDIA_BYTES);
                if (bytes == null || bytes.length < 12) {
                    return Optional.empty();
                }

                String headerContentType = response.headers()
                        .firstValue("Content-Type")
                        .map(ct -> ct.split(";")[0].trim().toLowerCase(Locale.ROOT))
                        .orElse("");

                return detectValidImageFormat(bytes, headerContentType);
            }
        } catch (Exception ex) {
            log.debug("Failed to download media from {}: {}", sourceUrl, ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<DownloadedMedia> detectValidImageFormat(byte[] bytes, String headerContentType) {
        // GIF87a or GIF89a
        if (bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == '8') {
            return Optional.of(new DownloadedMedia(bytes, "image/gif", "gif"));
        }
        // PNG
        if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return Optional.of(new DownloadedMedia(bytes, "image/png", "png"));
        }
        // JPEG
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return Optional.of(new DownloadedMedia(bytes, "image/jpeg", "jpg"));
        }
        // WEBP (RIFF....WEBP)
        if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return Optional.of(new DownloadedMedia(bytes, "image/webp", "webp"));
        }

        log.debug("Rejected non-image payload (Content-Type='{}')", headerContentType);
        return Optional.empty();
    }

    public static boolean isSafePublicUri(URI uri) {
        if (uri == null || uri.getHost() == null || uri.getHost().isBlank()) {
            return false;
        }
        String scheme = uri.getScheme();
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
            return false;
        }
        String host = uri.getHost().trim().toLowerCase(Locale.ROOT);
        if ("localhost".equals(host) || host.endsWith(".local") || host.endsWith(".internal")
                || "metadata.google.internal".equals(host)) {
            return false;
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                return false;
            }
            for (InetAddress addr : addresses) {
                if (addr.isAnyLocalAddress()
                        || addr.isLoopbackAddress()
                        || addr.isLinkLocalAddress()
                        || addr.isSiteLocalAddress()
                        || addr.isMulticastAddress()) {
                    return false;
                }
                byte[] raw = addr.getAddress();
                // Block CGNAT 100.64.0.0/10 & AWS/GCP metadata 169.254.169.254 & IPv6 ULA fc00::/7
                if (raw.length == 4) {
                    int b0 = raw[0] & 0xFF;
                    int b1 = raw[1] & 0xFF;
                    if (b0 == 0 || (b0 == 100 && b1 >= 64 && b1 <= 127) || (b0 == 169 && b1 == 254)) {
                        return false;
                    }
                } else if (raw.length == 16) {
                    int b0 = raw[0] & 0xFF;
                    if ((b0 & 0xFE) == 0xFC) {
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private byte[] readBounded(InputStream input, int maxBytes) throws Exception {
        byte[] buffer = input.readNBytes(maxBytes + 1);
        if (buffer.length > maxBytes) {
            return null;
        }
        return buffer;
    }
}
