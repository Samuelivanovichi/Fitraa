package com.fitraa.application.user;

import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.User;
import com.fitraa.domain.moderation.ContentModerationEngine;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.Iterator;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserAvatarService {

    public static final long MAX_AVATAR_BYTES = 5L * 1024L * 1024L;
    public static final int MAX_IMAGE_DIMENSION = 4096;

    private final UserRepository userRepository;
    private final MediaStoragePort mediaStoragePort;

    public UserAvatarService(UserRepository userRepository, MediaStoragePort mediaStoragePort) {
        this.userRepository = userRepository;
        this.mediaStoragePort = mediaStoragePort;
    }

    @Transactional
    public UserProfileResult uploadAvatar(UUID authenticatedUserId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("invalid-avatar", "Arquivo de imagem obrigatório.");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new BadRequestException("avatar-too-large", "A imagem deve ter no máximo 5 MB.");
        }

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("invalid-avatar", "Não foi possível ler o arquivo enviado.");
        }

        if (rawBytes.length == 0 || rawBytes.length > MAX_AVATAR_BYTES) {
            throw new BadRequestException("invalid-avatar", "Tamanho de arquivo de imagem inválido (máximo 5 MB).");
        }

        DetectedImageFormat format = detectAndSanitize(rawBytes);
        ContentModerationEngine.assertImageAllowed(format.sanitizedBytes(), file.getOriginalFilename());

        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);

        String previousObjectKey = user.getAvatarObjectKey();
        String newObjectKey = "avatars/" + user.getId() + "/" + UUID.randomUUID() + "." + format.extension();

        mediaStoragePort.upload(newObjectKey, format.sanitizedBytes(), format.contentType());

        user.updateAvatarObjectKey(newObjectKey, Instant.now());
        User saved = userRepository.save(user);

        if (previousObjectKey != null && !previousObjectKey.isBlank() && !previousObjectKey.equals(newObjectKey)) {
            mediaStoragePort.delete(previousObjectKey);
        }

        return UserProfileResult.from(saved, mediaStoragePort.resolveUrl(saved.getAvatarObjectKey()));
    }

    @Transactional
    public UserProfileResult deleteAvatar(UUID authenticatedUserId) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);

        String previousObjectKey = user.getAvatarObjectKey();
        user.updateAvatarObjectKey(null, Instant.now());
        User saved = userRepository.save(user);

        if (previousObjectKey != null && !previousObjectKey.isBlank()) {
            mediaStoragePort.delete(previousObjectKey);
        }

        return UserProfileResult.from(saved, null);
    }

    public static DetectedImageFormat detectAndSanitize(byte[] rawBytes) {
        if (isJpegMagic(rawBytes)) {
            byte[] reencoded = reencodeSafeImage(rawBytes, "jpg", false);
            return new DetectedImageFormat("jpg", "image/jpeg", reencoded);
        }
        if (isPngMagic(rawBytes)) {
            byte[] reencoded = reencodeSafeImage(rawBytes, "png", true);
            return new DetectedImageFormat("png", "image/png", reencoded);
        }
        // Reject raw WebP (prevents polyglot payloads, unstripped EXIF/XMP, and JDK ImageIO moderation bypass)
        throw new BadRequestException(
                "unsupported-avatar-format",
                "Formato de imagem não suportado. Envie uma foto em JPEG ou PNG."
        );
    }

    private static boolean isJpegMagic(byte[] b) {
        return b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean isPngMagic(byte[] b) {
        return b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 0x50
                && b[2] == 0x4E
                && b[3] == 0x47
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A;
    }

    private static boolean isWebpMagic(byte[] b) {
        return b.length >= 16
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
    }

    private static void validateWebpChunk(byte[] b) {
        boolean vp8 = b[12] == 'V' && b[13] == 'P' && b[14] == '8'
                && (b[15] == ' ' || b[15] == 'L' || b[15] == 'X');
        if (!vp8) {
            throw new BadRequestException("invalid-avatar", "Arquivo WebP corrompido ou inválido.");
        }
        // Reject WebP VP8X images that embed EXIF or XMP metadata (privacy / GPS protection)
        if (b[15] == 'X' && b.length >= 21) {
            int flags = b[20] & 0xFF;
            boolean hasExif = (flags & 0x08) != 0;
            boolean hasXmp = (flags & 0x04) != 0;
            if (hasExif || hasXmp) {
                throw new BadRequestException(
                        "avatar-metadata-blocked",
                        "Imagem WebP contém metadados EXIF/XMP. Envie em JPEG ou PNG para limpeza automática."
                );
            }
        }
    }

    private static byte[] reencodeSafeImage(byte[] rawBytes, String formatName, boolean preserveAlpha) {
        // Check header dimensions BEFORE decoding pixels to prevent decompression-bomb OOM DoS!
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(rawBytes))) {
            if (iis == null) {
                throw new BadRequestException("invalid-avatar", "Arquivo de imagem corrompido ou ilegível.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new BadRequestException("invalid-avatar", "Formato de imagem não reconhecido.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || w > MAX_IMAGE_DIMENSION || h > MAX_IMAGE_DIMENSION
                        || ((long) w * (long) h) > (long) MAX_IMAGE_DIMENSION * MAX_IMAGE_DIMENSION) {
                    throw new BadRequestException(
                            "avatar-dimensions-exceeded",
                            "A imagem excede o limite máximo de 4096x4096 pixels."
                    );
                }
            } finally {
                reader.dispose();
            }
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("invalid-avatar", "Não foi possível validar o cabeçalho da imagem.");
        }

        BufferedImage decoded;
        try {
            decoded = ImageIO.read(new ByteArrayInputStream(rawBytes));
        } catch (IOException ex) {
            throw new BadRequestException("invalid-avatar", "Não foi possível decodificar a imagem enviada.");
        }

        if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
            throw new BadRequestException("invalid-avatar", "Arquivo de imagem corrompido ou ilegível.");
        }
        if (decoded.getWidth() > MAX_IMAGE_DIMENSION || decoded.getHeight() > MAX_IMAGE_DIMENSION) {
            throw new BadRequestException(
                    "avatar-dimensions-exceeded",
                    "A imagem excede o limite máximo de 4096x4096 pixels."
            );
        }

        int targetType = preserveAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage clean = new BufferedImage(decoded.getWidth(), decoded.getHeight(), targetType);
        Graphics2D g2d = clean.createGraphics();
        try {
            if (!preserveAlpha) {
                g2d.setColor(Color.WHITE);
                g2d.fillRect(0, 0, decoded.getWidth(), decoded.getHeight());
            }
            g2d.drawImage(decoded, 0, 0, null);
        } finally {
            g2d.dispose();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            boolean written = ImageIO.write(clean, formatName, out);
            if (!written || out.size() == 0) {
                throw new BadRequestException("invalid-avatar", "Falha ao processar imagem enviada.");
            }
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BadRequestException("invalid-avatar", "Falha ao re-codificar imagem enviada.");
        }
    }

    public record DetectedImageFormat(
            String extension,
            String contentType,
            byte[] sanitizedBytes
    ) {
    }
}
