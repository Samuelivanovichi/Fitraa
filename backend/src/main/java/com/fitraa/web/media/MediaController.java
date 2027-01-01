package com.fitraa.web.media;

import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.exception.ForbiddenOperationException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import com.fitraa.infrastructure.security.SignedMediaUrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media")
@Tag(name = "Media", description = "Streaming confiável same-origin de GIFs/SVGs de exercícios e avatares de usuário")
public class MediaController {

    private static final Pattern EXERCISE_FILENAME_PATTERN = Pattern.compile(
            "^[A-Za-z0-9_-]{2,64}\\.(gif|png|jpg|jpeg|webp|svg)$"
    );
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );
    private static final Pattern AVATAR_FILENAME_PATTERN = Pattern.compile(
            "^[a-f0-9-]{8,64}\\.(jpg|jpeg|png|webp)$"
    );

    private final MediaStoragePort mediaStoragePort;
    private final SignedMediaUrlService signedMediaUrlService;

    public MediaController(
            MediaStoragePort mediaStoragePort,
            SignedMediaUrlService signedMediaUrlService
    ) {
        this.mediaStoragePort = mediaStoragePort;
        this.signedMediaUrlService = signedMediaUrlService;
    }

    @GetMapping("/exercises/{filename:.+}")
    @Operation(summary = "Transmite mídia de exercício (GIF/SVG/imagem) com cache longo e cabeçalho CORP cross-origin")
    public ResponseEntity<byte[]> getExerciseMedia(@PathVariable String filename) {
        if (filename == null || !EXERCISE_FILENAME_PATTERN.matcher(filename).matches()) {
            throw new BadRequestException("invalid-media-filename", "Nome de arquivo de exercício inválido.");
        }

        String objectKey = "exercises/" + filename;
        MediaStoragePort.StoredMedia stored = mediaStoragePort.download(objectKey)
                .orElseThrow(() -> new ResourceNotFoundException("Mídia de exercício não encontrada."));

        return buildMediaResponse(stored, "public, max-age=604800, immutable");
    }

    @GetMapping("/avatars/{userId}/{filename:.+}")
    @Operation(summary = "Transmite foto de perfil do usuário com validação estrita de UUID e nome de arquivo")
    public ResponseEntity<byte[]> getUserAvatar(
            @PathVariable String userId,
            @PathVariable String filename
    ) {
        if (userId == null || !UUID_PATTERN.matcher(userId).matches()) {
            throw new BadRequestException("invalid-avatar-user-id", "Identificador de usuário inválido para avatar.");
        }
        if (filename == null || !AVATAR_FILENAME_PATTERN.matcher(filename).matches()) {
            throw new BadRequestException("invalid-avatar-filename", "Nome de arquivo de avatar inválido.");
        }

        String objectKey = "avatars/" + userId + "/" + filename;
        MediaStoragePort.StoredMedia stored = mediaStoragePort.download(objectKey)
                .orElseThrow(() -> new ResourceNotFoundException("Avatar não encontrado."));

        return buildMediaResponse(stored, "private, max-age=86400, no-transform", true);
    }

    @GetMapping("/social/{userId}/{filename:.+}")
    @Operation(summary = "Transmite foto de treino (storie ou post) protegida por assinatura temporária HMAC ou autenticação")
    public ResponseEntity<byte[]> getSocialMedia(
            @PathVariable String userId,
            @PathVariable String filename,
            @RequestParam(value = "exp", required = false) Long exp,
            @RequestParam(value = "sig", required = false) String sig,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        if (userId == null || !UUID_PATTERN.matcher(userId).matches()) {
            throw new BadRequestException("invalid-social-user-id", "Identificador de usuário inválido para mídia social.");
        }
        if (filename == null || !AVATAR_FILENAME_PATTERN.matcher(filename).matches()) {
            throw new BadRequestException("invalid-social-filename", "Nome de arquivo de mídia inválido.");
        }

        String objectKey = "social/" + userId + "/" + filename;
        boolean validSignature = signedMediaUrlService.verifySignature(objectKey, exp, sig, Instant.now());
        boolean isAuthenticatedOwner = currentUser != null && userId.equalsIgnoreCase(currentUser.userId().toString());
        if (!validSignature && !isAuthenticatedOwner) {
            throw new ForbiddenOperationException("Link de mídia expirado ou não autorizado.");
        }

        MediaStoragePort.StoredMedia stored = mediaStoragePort.download(objectKey)
                .orElseThrow(() -> new ResourceNotFoundException("Foto de treino não encontrada."));

        return buildMediaResponse(stored, "private, max-age=300, no-transform", true);
    }

    private ResponseEntity<byte[]> buildMediaResponse(MediaStoragePort.StoredMedia stored, String cacheControl) {
        return buildMediaResponse(stored, cacheControl, false);
    }

    private static final java.util.Set<String> ALLOWED_MEDIA_TYPES = java.util.Set.of(
            "image/gif",
            "image/png",
            "image/jpeg",
            "image/webp",
            "image/svg+xml"
    );

    private ResponseEntity<byte[]> buildMediaResponse(
            MediaStoragePort.StoredMedia stored,
            String cacheControl,
            boolean privateNoIndex
    ) {
        String rawType = stored.contentType() == null ? "" : stored.contentType().split(";")[0].trim().toLowerCase(java.util.Locale.ROOT);
        MediaType mediaType = ALLOWED_MEDIA_TYPES.contains(rawType)
                ? MediaType.parseMediaType(rawType)
                : MediaType.APPLICATION_OCTET_STREAM;

        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(stored.content().length)
                .header(HttpHeaders.CACHE_CONTROL, cacheControl)
                .header("X-Content-Type-Options", "nosniff")
                .header("Cross-Origin-Resource-Policy", privateNoIndex ? "same-site" : "cross-origin");

        if ("image/svg+xml".equals(rawType)) {
            builder.header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; sandbox");
        }
        if (privateNoIndex) {
            builder.header("X-Robots-Tag", "noindex, nofollow");
        }
        if (stored.eTag() != null && !stored.eTag().isBlank()) {
            builder.eTag(stored.eTag());
        }
        return builder.body(stored.content());
    }
}
