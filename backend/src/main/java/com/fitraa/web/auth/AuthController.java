package com.fitraa.web.auth;

import com.fitraa.application.auth.AuthSessionResult;
import com.fitraa.application.auth.ChangePasswordUseCase;
import com.fitraa.application.auth.ForgotPasswordUseCase;
import com.fitraa.application.auth.GoogleAuthUseCase;
import com.fitraa.application.auth.LoginUserUseCase;
import com.fitraa.application.auth.LogoutAllSessionsUseCase;
import com.fitraa.application.auth.LogoutUserUseCase;
import com.fitraa.application.auth.RefreshSessionUseCase;
import com.fitraa.application.auth.RegisterUserUseCase;
import com.fitraa.application.auth.ResetPasswordUseCase;
import com.fitraa.domain.exception.UnauthorizedException;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import com.fitraa.infrastructure.security.ClientIpResolver;
import com.fitraa.infrastructure.security.RefreshTokenCookieFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registro, login, recuperação de senha, alteração de senha e revogação de sessões")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String MOBILE_CLIENT_HEADER = "X-Fitraa-Client";
    private static final String REFRESH_TOKEN_HEADER = "X-Refresh-Token";

    private final RegisterUserUseCase registerUserUseCase;
    private final LoginUserUseCase loginUserUseCase;
    private final GoogleAuthUseCase googleAuthUseCase;
    private final RefreshSessionUseCase refreshSessionUseCase;
    private final LogoutUserUseCase logoutUserUseCase;
    private final LogoutAllSessionsUseCase logoutAllSessionsUseCase;
    private final ForgotPasswordUseCase forgotPasswordUseCase;
    private final ResetPasswordUseCase resetPasswordUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;
    private final RefreshTokenCookieFactory cookieFactory;
    private final ClientIpResolver clientIpResolver;

    public AuthController(
            RegisterUserUseCase registerUserUseCase,
            LoginUserUseCase loginUserUseCase,
            GoogleAuthUseCase googleAuthUseCase,
            RefreshSessionUseCase refreshSessionUseCase,
            LogoutUserUseCase logoutUserUseCase,
            LogoutAllSessionsUseCase logoutAllSessionsUseCase,
            ForgotPasswordUseCase forgotPasswordUseCase,
            ResetPasswordUseCase resetPasswordUseCase,
            ChangePasswordUseCase changePasswordUseCase,
            RefreshTokenCookieFactory cookieFactory,
            ClientIpResolver clientIpResolver
    ) {
        this.registerUserUseCase = registerUserUseCase;
        this.loginUserUseCase = loginUserUseCase;
        this.googleAuthUseCase = googleAuthUseCase;
        this.refreshSessionUseCase = refreshSessionUseCase;
        this.logoutUserUseCase = logoutUserUseCase;
        this.logoutAllSessionsUseCase = logoutAllSessionsUseCase;
        this.forgotPasswordUseCase = forgotPasswordUseCase;
        this.resetPasswordUseCase = resetPasswordUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
        this.cookieFactory = cookieFactory;
        this.clientIpResolver = clientIpResolver;
    }

    @PostMapping("/register")
    @Operation(summary = "Cadastra um novo usuário com senha Argon2id e inicia sessão")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest
    ) {
        boolean mobile = isMobileClient(httpRequest);
        AuthSessionResult session = registerUserUseCase.execute(new RegisterUserUseCase.RegisterCommand(
                request.email(),
                request.password(),
                request.fullName(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT),
                clientIpResolver.resolve(httpRequest),
                request.lgpdConsentAccepted(),
                request.healthDataConsentAccepted(),
                mobile
        ));

        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookieFactory.create(session.rawRefreshToken()).toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(AuthResponse.from(session, mobile));
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica usuário e emite Access Token JWT + Refresh Token HttpOnly")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        boolean mobile = isMobileClient(httpRequest);
        AuthSessionResult session = loginUserUseCase.execute(new LoginUserUseCase.LoginCommand(
                request.email(),
                request.password(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT),
                clientIpResolver.resolve(httpRequest),
                mobile
        ));

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.create(session.rawRefreshToken()).toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(AuthResponse.from(session, mobile));
    }

    @PostMapping("/google")
    @Operation(summary = "Autentica ou cria conta rapidamente via Google Sign-In (ID Token verificado)")
    public ResponseEntity<AuthResponse> loginWithGoogle(
            @Valid @RequestBody GoogleLoginRequest request,
            HttpServletRequest httpRequest
    ) {
        boolean mobile = isMobileClient(httpRequest);
        AuthSessionResult session = googleAuthUseCase.execute(new GoogleAuthUseCase.GoogleAuthCommand(
                request.idToken(),
                request.lgpdConsentAccepted(),
                request.healthDataConsentAccepted(),
                httpRequest.getHeader(HttpHeaders.USER_AGENT),
                clientIpResolver.resolve(httpRequest),
                mobile
        ));

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.create(session.rawRefreshToken()).toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(AuthResponse.from(session, mobile));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotaciona o Refresh Token do cookie HttpOnly ou header mobile e emite novo Access Token JWT")
    public ResponseEntity<AuthResponse> refresh(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String rawRefreshToken = extractRefreshToken(httpRequest);
        // Only treat as mobile response if client explicitly presented X-Refresh-Token header (prevents web cookie extraction via spoofed X-Fitraa-Client)
        boolean presentedHeaderToken = httpRequest.getHeader(REFRESH_TOKEN_HEADER) != null
                && !httpRequest.getHeader(REFRESH_TOKEN_HEADER).isBlank();
        boolean mobile = isMobileClient(httpRequest) && presentedHeaderToken;
        try {
            AuthSessionResult session = refreshSessionUseCase.execute(new RefreshSessionUseCase.RefreshCommand(
                    rawRefreshToken,
                    httpRequest.getHeader(HttpHeaders.USER_AGENT),
                    clientIpResolver.resolve(httpRequest),
                    mobile
            ));

            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, cookieFactory.create(session.rawRefreshToken()).toString())
                    .header(HttpHeaders.PRAGMA, "no-cache")
                    .cacheControl(CacheControl.noStore())
                    .body(AuthResponse.from(session, mobile));
        } catch (UnauthorizedException ex) {
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieFactory.clear().toString());
            throw ex;
        }
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoga Refresh Token persistido, invalida Access Token no Redis e limpa o cookie")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        String rawRefreshToken = extractRefreshToken(httpRequest);
        String rawAccessToken = extractBearerToken(httpRequest);

        logoutUserUseCase.execute(new LogoutUserUseCase.LogoutCommand(rawRefreshToken, rawAccessToken));

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clear().toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @PostMapping("/logout-all")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    @Operation(summary = "Encerra todas as sessões ativas do usuário em todos os dispositivos")
    public ResponseEntity<MessageResponse> logoutAll(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            HttpServletRequest httpRequest
    ) {
        logoutAllSessionsUseCase.execute(currentUser.userId(), extractBearerToken(httpRequest));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clear().toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(new MessageResponse("Todas as sessões foram encerradas com segurança."));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Solicita redefinição de senha via e-mail (resposta genérica anti-enumeração)")
    public ResponseEntity<MessageResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        forgotPasswordUseCase.execute(request.email());
        return ResponseEntity.ok()
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(new MessageResponse(
                        "Se o e-mail informado estiver cadastrado, enviaremos instruções de redefinição em instantes."
                ));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Redefine a senha utilizando token único temporário e revoga todas as sessões ativas")
    public ResponseEntity<MessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        resetPasswordUseCase.execute(request.token(), request.newPassword());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clear().toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(new MessageResponse("Senha redefinida com sucesso. Faça login com sua nova senha."));
    }

    @PostMapping("/change-password")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    @Operation(summary = "Altera a senha do usuário autenticado verificando a senha atual e revogando sessões anteriores")
    public ResponseEntity<MessageResponse> changePassword(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        changePasswordUseCase.execute(currentUser.userId(), request.currentPassword(), request.newPassword());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clear().toString())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore())
                .body(new MessageResponse("Senha atualizada com sucesso. Faça login novamente."));
    }

    private boolean isMobileClient(HttpServletRequest request) {
        String client = request.getHeader(MOBILE_CLIENT_HEADER);
        return client != null && client.trim().equalsIgnoreCase("mobile");
    }

    private String extractRefreshToken(HttpServletRequest request) {
        String cookieToken = extractRefreshCookie(request);
        if (cookieToken != null && !cookieToken.isBlank()) {
            return cookieToken;
        }
        String headerToken = request.getHeader(REFRESH_TOKEN_HEADER);
        return (headerToken != null && !headerToken.isBlank()) ? headerToken.trim() : null;
    }

    private String extractRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        String expectedName = cookieFactory.cookieName();
        for (Cookie cookie : cookies) {
            if (expectedName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String extractBearerToken(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            return authHeader.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
