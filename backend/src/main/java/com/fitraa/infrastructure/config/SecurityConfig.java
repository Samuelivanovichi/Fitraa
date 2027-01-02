package com.fitraa.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.RateLimiterPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.infrastructure.security.AuthRateLimitFilter;
import com.fitraa.infrastructure.security.ClientIpResolver;
import com.fitraa.infrastructure.security.JwtAuthenticationFilter;
import com.fitraa.infrastructure.security.WebAttackShieldFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CorsProperties corsProperties;
    private final SecurityProperties securityProperties;
    private final AccessTokenPort accessTokenPort;
    private final TokenBlacklistPort tokenBlacklistPort;
    private final RateLimiterPort rateLimiterPort;
    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;
    private final boolean swaggerEnabled;

    public SecurityConfig(
            CorsProperties corsProperties,
            SecurityProperties securityProperties,
            AccessTokenPort accessTokenPort,
            TokenBlacklistPort tokenBlacklistPort,
            RateLimiterPort rateLimiterPort,
            ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper,
            @Value("${springdoc.swagger-ui.enabled:false}") boolean swaggerEnabled
    ) {
        this.corsProperties = corsProperties;
        this.securityProperties = securityProperties;
        this.accessTokenPort = accessTokenPort;
        this.tokenBlacklistPort = tokenBlacklistPort;
        this.rateLimiterPort = rateLimiterPort;
        this.clientIpResolver = clientIpResolver;
        this.objectMapper = objectMapper;
        this.swaggerEnabled = swaggerEnabled;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        WebAttackShieldFilter wafFilter = new WebAttackShieldFilter(
                corsProperties,
                objectMapper,
                securityProperties.cookie().refreshTokenName()
        );
        AuthRateLimitFilter rateLimitFilter = new AuthRateLimitFilter(
                rateLimiterPort,
                securityProperties,
                clientIpResolver,
                objectMapper
        );
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(
                accessTokenPort,
                tokenBlacklistPort,
                objectMapper
        );

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .contentSecurityPolicy(csp -> csp
                                .policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .addHeaderWriter(new StaticHeadersWriter(
                                "Permissions-Policy",
                                "camera=(), microphone=(), geolocation=()"
                        ))
                        .addHeaderWriter(new StaticHeadersWriter(
                                "X-Permitted-Cross-Domain-Policies",
                                "none"
                        ))
                        .httpStrictTransportSecurity(hsts -> {
                            if (securityProperties.cookie().secure()) {
                                hsts.includeSubDomains(true).maxAgeInSeconds(31536000);
                            } else {
                                hsts.disable();
                            }
                        })
                )
                .authorizeHttpRequests(auth -> {
                    auth
                            .requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/health/live", "/actuator/health").permitAll()
                            .requestMatchers("/api/v1/media/moderation/**").denyAll()
                            .requestMatchers(HttpMethod.GET, "/api/v1/media/**").permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/v1/shares/mine").authenticated()
                            .requestMatchers(HttpMethod.GET, "/api/v1/shares/*").permitAll()
                            .requestMatchers(
                                    HttpMethod.POST,
                                    "/api/v1/auth/register",
                                    "/api/v1/auth/login",
                                    "/api/v1/auth/google",
                                    "/api/v1/auth/refresh",
                                    "/api/v1/auth/logout",
                                    "/api/v1/auth/forgot-password",
                                    "/api/v1/auth/reset-password"
                            ).permitAll();
                    if (swaggerEnabled) {
                        auth.requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html"
                        ).permitAll();
                    } else {
                        auth.requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html"
                        ).denyAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(wafFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) ->
                                writeProblemDetail(
                                        response,
                                        HttpStatus.UNAUTHORIZED,
                                        "https://fitraa.app/errors/unauthorized",
                                        "Autenticação obrigatória",
                                        "Credenciais válidas são necessárias para acessar este recurso.",
                                        request.getRequestURI()
                                ))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeProblemDetail(
                                        response,
                                        HttpStatus.FORBIDDEN,
                                        "https://fitraa.app/errors/forbidden",
                                        "Acesso negado",
                                        "Você não tem permissão para acessar este recurso.",
                                        request.getRequestURI()
                                ))
                )
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(corsProperties.allowedOriginList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept-Language"));
        configuration.setExposedHeaders(List.of("X-RateLimit-Limit", "X-RateLimit-Remaining", "Retry-After"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    private void writeProblemDetail(
            HttpServletResponse response,
            HttpStatus status,
            String type,
            String title,
            String detail,
            String instancePath
    ) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(type));
        problem.setTitle(title);
        problem.setInstance(URI.create(instancePath));
        problem.setProperty("timestamp", Instant.now().toString());

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
