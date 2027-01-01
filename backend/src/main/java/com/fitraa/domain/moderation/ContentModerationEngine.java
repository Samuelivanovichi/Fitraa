package com.fitraa.domain.moderation;

import com.fitraa.domain.exception.BadRequestException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * Local deterministic content safety engine for Fitraa UGC (Stories, Feed, Comments, Avatars).
 *
 * <p>Combines:
 * <ul>
 *   <li>Advanced PT-BR + EN obscene/hate/violence text moderation (resistant to leetspeak,
 *       accents, letter stretching, and punctuation splitting);</li>
 *   <li>Multi-color-space (YCbCr + HSV + RGB) skin-continuity and graphic blood/gore image
 *       heuristics tuned to permit normal gym/fitness photos while blocking explicit nudity
 *       and graphic violent imagery;</li>
 *   <li>Suspicious filename / NSFW tag rejection.</li>
 * </ul>
 */
public final class ContentModerationEngine {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NON_ALNUM_SPACE = Pattern.compile("[^a-z0-9\\s]+");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");
    private static final Pattern REPEATED_CHARS = Pattern.compile("(.)\\1{2,}");

    /** Exact single-token profanity / obscenity / hate / illegal terms (checked on whole words). */
    private static final Set<String> BLOCKED_EXACT_WORDS = Set.of(
            // PT-BR obscenidades e termos sexuais explícitos
            "porra", "caralho", "krl", "krlh", "crlh", "buceta", "boceta", "xoxota", "xereca",
            "perereca", "rola", "piroca", "pica", "cacete", "pau", "penis", "vagina", "boquete",
            "punheta", "siririca", "gozar", "gozei", "gozo", "transar", "trepar", "foder", "fuder",
            "foda", "fodase", "fodido", "fudido", "puta", "putaria", "putinha", "prostituta",
            "vadia", "vagabunda", "piranha", "rapariga", "arrombado", "arrombada", "cuzinho",
            "cuzao", "cu", "bunda", "rabo", "peitinho", "tetas", "mamilos", "nudes", "nude",
            "porno", "pornografia", "sexo", "sacanagem", "orgia", "suruba", "hentai", "onlyfans",
            "xvideos", "pornhub", "redtube", "xnxx", "estupro", "estuprar", "estuprador",
            "pedofilo", "pedofilia", "zoofilia",
            // PT-BR ofensas graves / discurso de ódio / violência
            "viado", "viadinho", "bicha", "sapatona", "traveco", "boiola", "crioulo", "macaco",
            "nazista", "hitler", "suicidio", "suicidar", "matar", "assassinar",
            "esfaquear", "degolar", "fuzilar", "metralhar", "terrorismo", "terrorista",
            "cocaina", "crack", "heroina", "maconha", "trembolona", "durateston", "deca", "hemogenin",
            "anabolizante", "esteroides",
            // EN profanity / explicit / violence
            "fuck", "fucking", "fucker", "motherfucker", "shit", "bitch", "whore", "slut",
            "cunt", "dick", "cock", "pussy", "blowjob", "handjob", "cumshot", "porn", "nsfw",
            "nigger", "faggot", "retard", "rape", "rapist", "kys", "gore"
    );

    /** Multi-word phrases (checked as normalized space-bounded substrings). */
    private static final List<String> BLOCKED_PHRASES = List.of(
            "vai tomar no cu", "tomar no cu", "toma no cu", "vtnc", "vai se foder", "vai se fuder",
            "vsf", "filho da puta", "filha da puta", "fdp", "pqp", "puta que pariu",
            "preto imundo", "bomba venda",
            "chupa meu", "chupa minha", "manda nudes", "manda foto pelada", "foto pelado",
            "foto pelada", "sem roupa", "te matar", "vou te matar", "se mata", "se mate",
            "corta os pulsos", "dar um tiro", "vendo bomba", "vendo anabolizante", "vendo trembolona",
            "suck my dick", "go die", "kill yourself", "send nudes", "child porn"
    );

    /** Filename markers that indicate explicit/violent source files. */
    private static final List<String> BLOCKED_FILENAME_HINTS = List.of(
            "nsfw", "porn", "xxx", "nude", "hentai", "gore", "blood_splatter", "explicit"
    );

    private ContentModerationEngine() {
    }

    public record ModerationDecision(
            boolean allowed,
            String category,
            String reasonPt
    ) {
        public static ModerationDecision ok() {
            return new ModerationDecision(true, "CLEAN", null);
        }

        public static ModerationDecision blocked(String category, String reasonPt) {
            return new ModerationDecision(false, category, reasonPt);
        }
    }

    /**
     * Evaluates user-authored text (captions, comments, notes) for obscene, sexual, hateful,
     * violent, or illegal content. Resistant to leetspeak, accents, stretching, and spacing tricks.
     */
    public static ModerationDecision moderateText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return ModerationDecision.ok();
        }

        String normalized = normalizeForModeration(rawText);
        if (normalized.isBlank()) {
            return ModerationDecision.ok();
        }

        // Also build a collapsed version with repeated letters reduced (e.g. "pooooorraaa" -> "pora" / "porra")
        String squashed = collapseRepeats(normalized);
        String padded = " " + normalized + " ";
        String paddedSquashed = " " + squashed + " ";

        // 1. Check multi-word offensive/violent phrases
        for (String phrase : BLOCKED_PHRASES) {
            String target = " " + phrase + " ";
            if (padded.contains(target) || paddedSquashed.contains(target)) {
                return ModerationDecision.blocked(
                        "OBSCENE_OR_ABUSIVE_TEXT",
                        "Texto bloqueado pela moderação automática por conter linguagem obscena, ofensiva ou agressiva."
                );
            }
        }

        // 2. Check individual whole words (avoids false positives like "computador", "disputa", "acúmulo")
        String[] tokens = normalized.split(" ");
        for (String tk : tokens) {
            if (tk.isEmpty()) continue;
            if (BLOCKED_EXACT_WORDS.contains(tk)) {
                return ModerationDecision.blocked(
                        "OBSCENE_OR_ABUSIVE_TEXT",
                        "Texto bloqueado pela moderação automática por conter termos obscenos, impróprios ou agressivos."
                );
            }
            String tkSquashed = collapseRepeats(tk);
            if (BLOCKED_EXACT_WORDS.contains(tkSquashed)) {
                return ModerationDecision.blocked(
                        "OBSCENE_OR_ABUSIVE_TEXT",
                        "Texto bloqueado pela moderação automática por conter termos obscenos, impróprios ou agressivos."
                );
            }
        }

        // 3. Detect obfuscated spaced-out letters (e.g. "p u t a", "c a r a l h o", "f d p")
        StringBuilder singleLetterRuns = new StringBuilder();
        for (int i = 0; i < tokens.length; i++) {
            if (tokens[i].length() == 1) {
                singleLetterRuns.append(tokens[i]);
            } else {
                if (singleLetterRuns.length() >= 3) {
                    String glued = singleLetterRuns.toString();
                    if (BLOCKED_EXACT_WORDS.contains(glued) || BLOCKED_PHRASES.contains(glued)) {
                        return ModerationDecision.blocked(
                                "OBSCENE_OR_ABUSIVE_TEXT",
                                "Texto bloqueado pela moderação automática por tentativa de burlar o filtro de linguagem."
                        );
                    }
                }
                singleLetterRuns.setLength(0);
            }
        }
        if (singleLetterRuns.length() >= 3) {
            String glued = singleLetterRuns.toString();
            if (BLOCKED_EXACT_WORDS.contains(glued) || BLOCKED_PHRASES.contains(glued)) {
                return ModerationDecision.blocked(
                        "OBSCENE_OR_ABUSIVE_TEXT",
                        "Texto bloqueado pela moderação automática por tentativa de burlar o filtro de linguagem."
                );
            }
        }

        return ModerationDecision.ok();
    }

    public static void assertTextAllowed(String rawText) {
        ModerationDecision decision = moderateText(rawText);
        if (!decision.allowed()) {
            throw new BadRequestException("content-moderation-text-blocked", decision.reasonPt());
        }
    }

    /**
     * Evaluates an uploaded image (Story, Feed photo, or Avatar) for sensitive sexual/nudity
     * content or graphic blood/violence imagery using multi-color-space pixel & spatial analysis.
     */
    public static ModerationDecision moderateImage(byte[] imageBytes, String originalFilename) {
        if (originalFilename != null && !originalFilename.isBlank()) {
            String lowName = normalizeForModeration(originalFilename);
            for (String hint : BLOCKED_FILENAME_HINTS) {
                if (lowName.contains(hint)) {
                    return ModerationDecision.blocked(
                            "SENSITIVE_FILENAME",
                            "Imagem bloqueada pela moderação automática por indicação de conteúdo sensível."
                    );
                }
            }
        }

        if (imageBytes == null || imageBytes.length == 0) {
            return ModerationDecision.ok();
        }

        BufferedImage decoded;
        try {
            decoded = ImageIO.read(new ByteArrayInputStream(imageBytes));
        } catch (IOException ex) {
            return ModerationDecision.blocked(
                    "UNREADABLE_IMAGE",
                    "Não foi possível verificar a imagem enviada com segurança. Envie um JPEG ou PNG válido."
            );
        }
        if (decoded == null) {
            return ModerationDecision.blocked(
                    "UNREADABLE_IMAGE",
                    "Formato de imagem não verificável. Envie um JPEG ou PNG válido."
            );
        }
        if (decoded.getWidth() < 16 || decoded.getHeight() < 16) {
            // Very small icons/synthetic test images bypass spatial heuristic
            return ModerationDecision.ok();
        }

        return moderateBufferedImage(decoded);
    }

    public static ModerationDecision moderateBufferedImage(BufferedImage source) {
        if (source == null || source.getWidth() < 16 || source.getHeight() < 16) {
            return ModerationDecision.ok();
        }

        // Downscale to <= 160px on longest side for fast (<15ms), deterministic analysis
        int maxDim = 160;
        double scale = Math.min(1.0, (double) maxDim / Math.max(source.getWidth(), source.getHeight()));
        int w = Math.max(16, (int) Math.round(source.getWidth() * scale));
        int h = Math.max(16, (int) Math.round(source.getHeight() * scale));

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(source, 0, 0, w, h, null);
        } finally {
            g.dispose();
        }

        int totalPixels = w * h;
        int skinPixels = 0;
        int centerSkinPixels = 0;
        int centerPixels = 0;
        int lowerCenterSkinPixels = 0;
        int lowerCenterPixels = 0;
        int skinEdgeTransitions = 0;

        int bloodPixels = 0;
        int bloodTextureEdges = 0;

        int xMin = (int) (w * 0.18);
        int xMax = (int) (w * 0.82);
        int yMin = (int) (h * 0.18);
        int yMax = (int) (h * 0.85);
        int yLowerMin = (int) (h * 0.45);
        int yLowerMax = (int) (h * 0.90);

        boolean[][] skinMask = new boolean[h][w];
        boolean[][] bloodMask = new boolean[h][w];

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int gr = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;

                boolean inCenter = x >= xMin && x <= xMax && y >= yMin && y <= yMax;
                boolean inLowerCenter = x >= xMin && x <= xMax && y >= yLowerMin && y <= yLowerMax;
                if (inCenter) centerPixels++;
                if (inLowerCenter) lowerCenterPixels++;

                boolean isSkin = isHumanSkinPixel(r, gr, b);
                skinMask[y][x] = isSkin;
                if (isSkin) {
                    skinPixels++;
                    if (inCenter) centerSkinPixels++;
                    if (inLowerCenter) lowerCenterSkinPixels++;
                }

                boolean isBlood = isGraphicBloodPixel(r, gr, b);
                bloodMask[y][x] = isBlood;
                if (isBlood) {
                    bloodPixels++;
                }
            }
        }

        // Measure boundary transitions inside center (clothing straps/seams/gym equipment create sharp non-skin transitions)
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                if (skinMask[y][x] != skinMask[y][x - 1] || skinMask[y][x] != skinMask[y - 1][x]) {
                    skinEdgeTransitions++;
                }
                if (bloodMask[y][x]) {
                    // Check local color irregularity around blood pixels (splatter/wounds have irregular luminance/edges,
                    // whereas flat red shirts or red walls are uniform)
                    int c = img.getRGB(x, y);
                    int left = img.getRGB(x - 1, y);
                    int up = img.getRGB(x, y - 1);
                    int diff = Math.abs(((c >> 16) & 0xFF) - ((left >> 16) & 0xFF))
                            + Math.abs(((c >> 16) & 0xFF) - ((up >> 16) & 0xFF))
                            + Math.abs(((c >> 8) & 0xFF) - ((left >> 8) & 0xFF));
                    if (diff > 28) {
                        bloodTextureEdges++;
                    }
                }
            }
        }

        double globalSkinRatio = (double) skinPixels / totalPixels;
        double centerSkinRatio = centerPixels > 0 ? (double) centerSkinPixels / centerPixels : 0.0;
        double lowerCenterSkinRatio = lowerCenterPixels > 0 ? (double) lowerCenterSkinPixels / lowerCenterPixels : 0.0;
        double skinFragmentation = skinPixels > 0 ? (double) skinEdgeTransitions / skinPixels : 1.0;

        // 1. Explicit nudity / sexual content block:
        // Calibrated so regular gym mirror selfies (shirtless chest/arms with shorts or background) pass,
        // while close-up explicit nudity (overwhelming unbroken skin across center AND lower torso/pelvic zone) is blocked.
        boolean extremeUnbrokenNudity = globalSkinRatio >= 0.62
                && centerSkinRatio >= 0.72
                && lowerCenterSkinRatio >= 0.68
                && skinFragmentation < 0.24;

        boolean explicitCloseUp = globalSkinRatio >= 0.78
                && centerSkinRatio >= 0.82
                && skinFragmentation < 0.18;

        if (extremeUnbrokenNudity || explicitCloseUp) {
            return ModerationDecision.blocked(
                    "SENSITIVE_SEXUAL_IMAGE",
                    "Imagem bloqueada pela moderação automática por indícios de conteúdo sexual ou nudez explícita. Publique fotos adequadas ao ambiente de treino."
            );
        }

        // 2. Graphic violence / gore / blood splatter block:
        // Requires high concentration of arterial/dark crimson pixels WITH irregular wound/splatter texture
        // (avoids blocking solid red gym shirts, red Fitraa accents, or red gym equipment).
        double bloodRatio = (double) bloodPixels / totalPixels;
        double bloodIrregularity = bloodPixels > 0 ? (double) bloodTextureEdges / bloodPixels : 0.0;
        if (bloodRatio >= 0.24 && bloodIrregularity >= 0.22) {
            return ModerationDecision.blocked(
                    "SENSITIVE_VIOLENT_IMAGE",
                    "Imagem bloqueada pela moderação automática por indícios de conteúdo violento ou sangue explícito."
            );
        }

        return ModerationDecision.ok();
    }

    public static void assertImageAllowed(byte[] imageBytes, String originalFilename) {
        ModerationDecision decision = moderateImage(imageBytes, originalFilename);
        if (!decision.allowed()) {
            throw new BadRequestException("content-moderation-image-blocked", decision.reasonPt());
        }
    }

    /**
     * Multi-color-space human skin classifier (Kovac RGB + Chai/Ngan YCbCr + HSV bounds)
     * supporting light, medium, olive, brown, and dark skin tones.
     */
    private static boolean isHumanSkinPixel(int r, int g, int b) {
        // YCbCr check
        double y = 0.299 * r + 0.587 * g + 0.114 * b;
        double cb = 128.0 - 0.168736 * r - 0.331264 * g + 0.5 * b;
        double cr = 128.0 + 0.5 * r - 0.418688 * g - 0.081312 * b;
        boolean ycbcrSkin = y > 45.0 && cb >= 77.0 && cb <= 127.0 && cr >= 133.0 && cr <= 175.0;
        if (!ycbcrSkin) {
            return false;
        }

        // RGB dominance check (excludes pure gray/white/blue/green backgrounds)
        int maxC = Math.max(r, Math.max(g, b));
        int minC = Math.min(r, Math.min(g, b));
        boolean rgbSkin = r > 65 && g > 30 && b > 15
                && r > g && r > b
                && (maxC - minC) > 15
                && Math.abs(r - g) > 10;
        if (!rgbSkin) {
            return false;
        }

        // HSV Hue/Saturation check (Hue in warm skin range 0°..50° or 345°..360°)
        double delta = maxC - minC;
        double sat = maxC > 0 ? delta / maxC : 0.0;
        if (sat < 0.14 || sat > 0.78) {
            return false;
        }
        double hue;
        if (delta == 0) {
            hue = 0;
        } else if (maxC == r) {
            hue = 60.0 * (((g - b) / delta) % 6.0);
        } else if (maxC == g) {
            hue = 60.0 * (((b - r) / delta) + 2.0);
        } else {
            hue = 60.0 * (((r - g) / delta) + 4.0);
        }
        if (hue < 0) hue += 360.0;
        return hue <= 48.0 || hue >= 342.0;
    }

    /**
     * Identifies saturated arterial/dark crimson pixels typical of graphic blood/gore.
     */
    private static boolean isGraphicBloodPixel(int r, int g, int b) {
        return r >= 115 && r <= 235
                && g <= 52 && b <= 52
                && r > g * 2.5
                && r > b * 2.5
                && Math.abs(g - b) < 35;
    }

    static String normalizeForModeration(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        // Decode common leetspeak substitutions before stripping punctuation
        StringBuilder leet = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            switch (c) {
                case '@' -> leet.append('a');
                case '4' -> leet.append('a');
                case '3' -> leet.append('e');
                case '1' -> leet.append('i');
                case '!' -> leet.append('i');
                case '0' -> leet.append('o');
                case '$' -> leet.append('s');
                case '5' -> leet.append('s');
                case '7' -> leet.append('t');
                default -> leet.append(c);
            }
        }
        String decomposed = Normalizer.normalize(leet.toString(), Normalizer.Form.NFD);
        String noAccents = COMBINING_MARKS.matcher(decomposed).replaceAll("");
        String clean = NON_ALNUM_SPACE.matcher(noAccents).replaceAll(" ");
        return MULTI_SPACE.matcher(clean).replaceAll(" ").trim();
    }

    private static String collapseRepeats(String input) {
        return REPEATED_CHARS.matcher(input).replaceAll("$1");
    }
}
