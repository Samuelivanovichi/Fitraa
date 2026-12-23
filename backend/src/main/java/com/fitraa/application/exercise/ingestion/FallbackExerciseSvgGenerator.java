package com.fitraa.application.exercise.ingestion;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class FallbackExerciseSvgGenerator {

    public byte[] generate(String namePt, String bodyPart, String targetMuscle, String equipment) {
        String safeTitle = escapeXml(truncate(namePt, 38));
        String safeBodyPart = escapeXml(bodyPart.toUpperCase(Locale.ROOT));
        String safeTarget = escapeXml(targetMuscle);
        String safeEquipment = escapeXml(equipment);

        String svg = """
                <svg xmlns="http://www.w3.org/2000/svg" width="640" height="480" viewBox="0 0 640 480" role="img" aria-label="%s">
                  <rect width="640" height="480" fill="#08080A"/>
                  <g stroke="#1C1C22" stroke-width="1">
                    <line x1="0" y1="96" x2="640" y2="96"/>
                    <line x1="0" y1="192" x2="640" y2="192"/>
                    <line x1="0" y1="288" x2="640" y2="288"/>
                    <line x1="0" y1="384" x2="640" y2="384"/>
                    <line x1="160" y1="0" x2="160" y2="480"/>
                    <line x1="320" y1="0" x2="320" y2="480"/>
                    <line x1="480" y1="0" x2="480" y2="480"/>
                  </g>
                  <rect x="36" y="36" width="568" height="408" rx="12" fill="#111114" stroke="#27272A" stroke-width="1.5"/>
                  <rect x="64" y="68" width="176" height="28" rx="4" fill="#E11D2E"/>
                  <text x="76" y="87" font-family="system-ui, -apple-system, sans-serif" font-size="11" font-weight="700" letter-spacing="1.2" fill="#FAFAFA">%s</text>
                  <g transform="translate(260, 145)" fill="none" stroke="#FAFAFA" stroke-width="4" stroke-linecap="round" stroke-linejoin="round">
                    <line x1="12" y1="44" x2="108" y2="44"/>
                    <rect x="0" y="24" width="12" height="40" rx="3" fill="#E11D2E" stroke="#E11D2E"/>
                    <rect x="108" y="24" width="12" height="40" rx="3" fill="#E11D2E" stroke="#E11D2E"/>
                    <rect x="16" y="30" width="8" height="28" rx="2" fill="#FAFAFA"/>
                    <rect x="96" y="30" width="8" height="28" rx="2" fill="#FAFAFA"/>
                  </g>
                  <text x="64" y="305" font-family="system-ui, -apple-system, sans-serif" font-size="24" font-weight="700" fill="#FAFAFA">%s</text>
                  <line x1="64" y1="328" x2="576" y2="328" stroke="#27272A" stroke-width="1.5"/>
                  <text x="64" y="362" font-family="system-ui, -apple-system, sans-serif" font-size="12" font-weight="600" fill="#A1A1AA">MÚSCULO ALVO</text>
                  <text x="64" y="384" font-family="system-ui, -apple-system, sans-serif" font-size="15" font-weight="600" fill="#FAFAFA">%s</text>
                  <text x="340" y="362" font-family="system-ui, -apple-system, sans-serif" font-size="12" font-weight="600" fill="#A1A1AA">EQUIPAMENTO</text>
                  <text x="340" y="384" font-family="system-ui, -apple-system, sans-serif" font-size="15" font-weight="600" fill="#FAFAFA">%s</text>
                  <text x="64" y="422" font-family="system-ui, -apple-system, sans-serif" font-size="11" fill="#71717A">FITRAA · DARK LAB CATALOG</text>
                </svg>
                """.formatted(safeTitle, safeBodyPart, safeTitle, safeTarget, safeEquipment);

        return svg.getBytes(StandardCharsets.UTF_8);
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 1) + "…";
    }

    private static String escapeXml(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
