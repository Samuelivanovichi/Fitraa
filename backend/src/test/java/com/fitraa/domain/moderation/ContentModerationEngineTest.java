package com.fitraa.domain.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.moderation.ContentModerationEngine.ModerationDecision;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class ContentModerationEngineTest {

    @Test
    void shouldBlockObsceneTextIncludingLeetspeakAndObfuscation() {
        assertThat(ContentModerationEngine.moderateText("vai se foder seu lixo").allowed()).isFalse();
        assertThat(ContentModerationEngine.moderateText("c@r4lho que m3rd@").allowed()).isFalse();
        assertThat(ContentModerationEngine.moderateText("manda nudes no privado").allowed()).isFalse();
        assertThat(ContentModerationEngine.moderateText("p u t a que pariu").allowed()).isFalse();
        assertThat(ContentModerationEngine.moderateText("vendo trembolona barato").allowed()).isFalse();
        assertThat(ContentModerationEngine.moderateText("pooooorraaaa").allowed()).isFalse();
    }

    @Test
    void shouldAllowNormalBrazilianGymTextWithoutFalsePositives() {
        assertThat(ContentModerationEngine.moderateText("Treino pesado de peito e tríceps hoje!").allowed()).isTrue();
        assertThat(ContentModerationEngine.moderateText("Disputa insana no supino, bati recorde pessoal!").allowed()).isTrue();
        assertThat(ContentModerationEngine.moderateText("Foco no glúteo e posterior de coxa, 4x12 limpo.").allowed()).isTrue();
        assertThat(ContentModerationEngine.moderateText("Computador da academia travou mas o treino foi pago!").allowed()).isTrue();
        assertThat(ContentModerationEngine.moderateText("").allowed()).isTrue();
    }

    @Test
    void shouldBlockExplicitSkinFloodAndGoreBloodSplatterImages() {
        // Explicit skin-flood image (unbroken human skin across full frame)
        BufferedImage skinImg = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g1 = skinImg.createGraphics();
        g1.setColor(new Color(224, 172, 138));
        g1.fillRect(0, 0, 120, 120);
        g1.dispose();
        ModerationDecision skinDec = ContentModerationEngine.moderateBufferedImage(skinImg);
        assertThat(skinDec.allowed()).isFalse();
        assertThat(skinDec.category()).isEqualTo("SENSITIVE_SEXUAL_IMAGE");

        // Irregular arterial blood splatter image
        BufferedImage goreImg = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 120; y++) {
            for (int x = 0; x < 120; x++) {
                boolean dark = ((x * 7 + y * 13) % 3) == 0;
                int r = dark ? 145 : 210;
                int gr = dark ? 10 : 28;
                int b = dark ? 12 : 24;
                goreImg.setRGB(x, y, new Color(r, gr, b).getRGB());
            }
        }
        ModerationDecision goreDec = ContentModerationEngine.moderateBufferedImage(goreImg);
        assertThat(goreDec.allowed()).isFalse();
        assertThat(goreDec.category()).isEqualTo("SENSITIVE_VIOLENT_IMAGE");
    }

    @Test
    void shouldAllowNormalGymSelfieAndUniformRedShirtPhoto() {
        // Gym mirror selfie: dark gym background + small face/arm skin + dark shirt
        BufferedImage gymImg = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = gymImg.createGraphics();
        g.setColor(new Color(28, 30, 38));
        g.fillRect(0, 0, 120, 120);
        g.setColor(new Color(210, 160, 130));
        g.fillOval(45, 18, 30, 32); // face
        g.setColor(new Color(195, 25, 45)); // uniform red gym shirt (must NOT be flagged as gore)
        g.fillRect(32, 52, 56, 54);
        g.dispose();

        ModerationDecision gymDec = ContentModerationEngine.moderateBufferedImage(gymImg);
        assertThat(gymDec.allowed()).isTrue();
    }

    @Test
    void shouldBlockSuspiciousNsfwFilename() {
        ModerationDecision dec = ContentModerationEngine.moderateImage(new byte[0], "nsfw_explicit_01.jpg");
        assertThat(dec.allowed()).isFalse();
    }
}
