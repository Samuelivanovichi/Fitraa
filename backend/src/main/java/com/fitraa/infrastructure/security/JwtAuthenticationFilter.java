package com.fitraa.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final AccessTokenPort accessTokenPort;
    private final TokenBlacklistPort tokenBlacklistPort;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            AccessTokenPort accessTokenPort,
            TokenBlacklistPort tokenBlacklistPort,
            ObjectMapper objectMapper
    ) {
        this.accessTokenPort = accessTokenPort;
        this.tokenBlacklistPort = tokenBlacklistPort;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            String rawToken = authHeader.substring(BEARER_PREFIX.length()).trim();
            Optional<AccessTokenPort.VerifiedAccessToken> verifiedOpt = accessTokenPort.parseAndVerify(rawToken);

            if (verifiedOpt.isPresent()) {
                AccessTokenPort.VerifiedAccessToken verified = verifiedOpt.get();
                boolean blacklisted;
                boolean revokedByFamily;
                try {
                    blacklisted = tokenBlacklistPort.isAccessTokenBlacklisted(verified.jti());
                    revokedByFamily = tokenBlacklistPort.isIssuedBeforeUserRevocation(
                            verified.userId(),
                            verified.issuedAt()
                    );
                } catch (DataAccessException ex) {
                    log.error("Token revocation store unavailable during JWT validation: {}", ex.getMessage());
                    SecurityContextHolder.clearContext();
                    writeServiceUnavailable(response, request.getRequestURI());
                    return;
                }

                if (!blacklisted && !revokedByFamily) {
                    AuthenticatedUser principal = new AuthenticatedUser(
                            verified.userId(),
                            verified.email(),
                            verified.jti(),
                            verified.expiresAt()
                    );
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_USER"))
                    );
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private void writeServiceUnavailable(HttpServletResponse response, String instancePath) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Serviço de validação de sessão temporariamente indisponível. Tente novamente em instantes."
        );
        problem.setType(URI.create("https://fitraa.app/errors/service-unavailable"));
        problem.setTitle("Serviço temporariamente indisponível");
        problem.setInstance(URI.create(instancePath));
        problem.setProperty("timestamp", Instant.now().toString());

        response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
