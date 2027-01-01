package com.fitraa.web.user;

import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.application.security.SecurityAuditService.SecurityAuditEventView;
import com.fitraa.application.user.DeleteAccountUseCase;
import com.fitraa.application.user.ExportUserDataUseCase;
import com.fitraa.application.user.GetUserProfileUseCase;
import com.fitraa.application.user.UpdatePrivacyConsentUseCase;
import com.fitraa.application.user.UpdateUserProfileUseCase;
import com.fitraa.application.user.UserAvatarService;
import com.fitraa.application.user.UserProfileResult;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import com.fitraa.infrastructure.security.ClientIpResolver;
import com.fitraa.infrastructure.security.RefreshTokenCookieFactory;
import com.fitraa.web.auth.MessageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Profile & LGPD", description = "Perfil, ficha, avatar, privacidade LGPD, exportação e exclusão de conta")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class MeController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final GetUserProfileUseCase getUserProfileUseCase;
    private final UpdateUserProfileUseCase updateUserProfileUseCase;
    private final UserAvatarService userAvatarService;
    private final ExportUserDataUseCase exportUserDataUseCase;
    private final DeleteAccountUseCase deleteAccountUseCase;
    private final UpdatePrivacyConsentUseCase updatePrivacyConsentUseCase;
    private final SecurityAuditService securityAuditService;
    private final RefreshTokenCookieFactory cookieFactory;
    private final ClientIpResolver clientIpResolver;

    public MeController(
            GetUserProfileUseCase getUserProfileUseCase,
            UpdateUserProfileUseCase updateUserProfileUseCase,
            UserAvatarService userAvatarService,
            ExportUserDataUseCase exportUserDataUseCase,
            DeleteAccountUseCase deleteAccountUseCase,
            UpdatePrivacyConsentUseCase updatePrivacyConsentUseCase,
            SecurityAuditService securityAuditService,
            RefreshTokenCookieFactory cookieFactory,
            ClientIpResolver clientIpResolver
    ) {
        this.getUserProfileUseCase = getUserProfileUseCase;
        this.updateUserProfileUseCase = updateUserProfileUseCase;
        this.userAvatarService = userAvatarService;
        this.exportUserDataUseCase = exportUserDataUseCase;
        this.deleteAccountUseCase = deleteAccountUseCase;
        this.updatePrivacyConsentUseCase = updatePrivacyConsentUseCase;
        this.securityAuditService = securityAuditService;
        this.cookieFactory = cookieFactory;
        this.clientIpResolver = clientIpResolver;
    }

    @GetMapping
    @Operation(summary = "Retorna o perfil e ficha do usuário autenticado")
    public ResponseEntity<UserProfileResponse> getMe(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        UserProfileResult profile = getUserProfileUseCase.execute(currentUser.userId());
        return ResponseEntity.ok(UserProfileResponse.from(profile));
    }

    @PutMapping
    @Operation(summary = "Atualiza o perfil, lesões e preferências do usuário autenticado")
    public ResponseEntity<UserProfileResponse> updateMe(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        UpdateUserProfileUseCase.UpdateUserProfileCommand command =
                new UpdateUserProfileUseCase.UpdateUserProfileCommand(
                        request.fullName(),
                        request.weightKg(),
                        request.heightCm(),
                        request.age(),
                        request.sex(),
                        request.fitnessLevel(),
                        request.sessionDurationMinutes(),
                        request.weightUnit(),
                        request.soundEnabled(),
                        request.soundProfile(),
                        request.accentColor(),
                        request.themeMode(),
                        request.themePreset(),
                        request.language(),
                        request.onboardingCompleted(),
                        request.primaryGoal(),
                        request.trainingExperienceMonths(),
                        request.daysPerWeekAvailable(),
                        request.equipmentAccess(),
                        request.sleepHoursAvg(),
                        request.stressLevel(),
                        request.recoveryCapacity(),
                        request.bodyFatPercentage(),
                        request.activityLevel(),
                        request.injuriesLimitations(),
                        request.priorityMuscleGroups(),
                        request.preferredSplitType(),
                        request.missingGymEquipment(),
                        request.homeEquipment(),
                        request.practicedSports(),
                        request.sportFocus()
                );

        UserProfileResult updated = updateUserProfileUseCase.execute(currentUser.userId(), command);
        return ResponseEntity.ok(UserProfileResponse.from(updated));
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Faz upload da foto de perfil (JPEG/PNG/WebP até 5MB) com validação mágica e remoção de EXIF")
    public ResponseEntity<UserProfileResponse> uploadAvatar(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam("file") MultipartFile file
    ) {
        UserProfileResult updated = userAvatarService.uploadAvatar(currentUser.userId(), file);
        return ResponseEntity.ok(UserProfileResponse.from(updated));
    }

    @DeleteMapping("/avatar")
    @Operation(summary = "Remove a foto de perfil do usuário autenticado")
    public ResponseEntity<UserProfileResponse> deleteAvatar(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        UserProfileResult updated = userAvatarService.deleteAvatar(currentUser.userId());
        return ResponseEntity.ok(UserProfileResponse.from(updated));
    }

    @GetMapping("/export")
    @Operation(summary = "LGPD Art. 18, V — Exporta pacote JSON completo com dados pessoais, consentimentos, rotinas e treinos")
    public ResponseEntity<ExportUserDataUseCase.UserDataExportView> exportMyData(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok()
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(exportUserDataUseCase.execute(
                        currentUser.userId(),
                        clientIpResolver.resolve(httpRequest),
                        httpRequest.getHeader(HttpHeaders.USER_AGENT)
                ));
    }

    @PutMapping("/privacy/consent")
    @Operation(summary = "LGPD Art. 7º/8º/11º — Atualiza consentimento de privacidade e dados de saúde")
    public ResponseEntity<UserProfileResponse> updatePrivacyConsent(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdatePrivacyConsentRequest request,
            HttpServletRequest httpRequest
    ) {
        UserProfileResult updated = updatePrivacyConsentUseCase.execute(
                currentUser.userId(),
                Boolean.TRUE.equals(request.lgpdConsentAccepted()),
                Boolean.TRUE.equals(request.healthDataConsentAccepted()),
                clientIpResolver.resolve(httpRequest),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok(UserProfileResponse.from(updated));
    }

    @GetMapping("/security-events")
    @Operation(summary = "LGPD Art. 18, I/II — Lista os últimos eventos de segurança e privacidade da conta")
    public ResponseEntity<List<SecurityAuditEventView>> listSecurityEvents(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok()
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(securityAuditService.listRecentForUser(currentUser.userId(), 20));
    }

    @DeleteMapping
    @Operation(summary = "LGPD Art. 18, VI — Exclui permanentemente a conta e todos os dados pessoais")
    public ResponseEntity<MessageResponse> deleteMyAccount(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody DeleteAccountRequest request,
            HttpServletRequest httpRequest
    ) {
        deleteAccountUseCase.execute(
                currentUser.userId(),
                request.currentPassword(),
                request.confirmEmail(),
                request.confirmationPhrase(),
                extractBearerToken(httpRequest),
                clientIpResolver.resolve(httpRequest),
                httpRequest.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clear().toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(new MessageResponse("Sua conta e todos os dados pessoais foram excluídos permanentemente."));
    }

    private String extractBearerToken(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            return authHeader.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }

    public record DeleteAccountRequest(
            @Size(max = 128, message = "Senha atual inválida.")
            String currentPassword,
            @Size(max = 255, message = "E-mail inválido.")
            String confirmEmail,
            @Size(max = 32, message = "Frase de confirmação inválida.")
            String confirmationPhrase
    ) {
        public DeleteAccountRequest(String currentPassword) {
            this(currentPassword, null, null);
        }
    }

    public record UpdatePrivacyConsentRequest(
            @NotNull(message = "Informe o status de consentimento LGPD.")
            Boolean lgpdConsentAccepted,
            @NotNull(message = "Informe o status de consentimento de dados de saúde.")
            Boolean healthDataConsentAccepted
    ) {
    }
}
