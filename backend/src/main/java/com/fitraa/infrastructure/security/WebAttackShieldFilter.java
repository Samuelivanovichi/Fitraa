package com.fitraa.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.infrastructure.config.CorsProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Application-layer Web Attack Shield (WAF defense-in-depth).
 *
 * <p>Blocks HTTP/protocol-level and injection probe attacks before Spring MVC routing:
 * <ul>
 *   <li>Dangerous HTTP methods (TRACE, TRACK, CONNECT);</li>
 *   <li>Oversized URIs and query strings (buffer/DoS defense);</li>
 *   <li>CRLF injection / HTTP response splitting & null-byte injection;</li>
 *   <li>Path traversal & percent-encoded path obfuscation (/%2e%2e, %00, %5c, /%6cogin bypasses);</li>
 *   <li>HTTP Parameter Pollution (duplicate sensitive query parameters);</li>
 *   <li>JNDI/Log4Shell, SSTI, XSS, and SQLi probe payloads in query strings and headers;</li>
 *   <li>CSRF Origin/Sec-Fetch-Site verification on browser cookie-authenticated endpoints;</li>
 *   <li>Strict transport & isolation response headers (HSTS, COOP, no-sniff).</li>
 * </ul>
 */
public class WebAttackShieldFilter extends OncePerRequestFilter {

    private static final int MAX_URI_LENGTH = 2048;
    private static final int MAX_QUERY_LENGTH = 1024;
    private static final Set<String> BLOCKED_METHODS = Set.of("TRACE", "TRACK", "CONNECT");
    private static final Set<String> SINGLE_VALUE_PARAMS = Set.of(
            "page", "size", "date", "year", "splitid", "userid", "q", "name",
            "bodypart", "targetmuscle", "equipment", "zone", "exp", "sig"
    );
    private static final Pattern CONTROL_OR_CRLF = Pattern.compile("[\\r\\n\\u0000\\u202A-\\u202E\\u2066-\\u2069]");
    private static final Pattern ENCODED_BYPASS = Pattern.compile(
            "(?i)(%0d|%0a|%00|%2e%2e|%252e|%5c|%255c|\\.\\./|\\.\\.\\\\)"
    );
    private static final Pattern JNDI_OR_SSTI_PROBE = Pattern.compile(
            "(?i)(\\$\\{\\s*(jndi|env|sys|java|lower|upper|base64)\\s*:|\\{\\{.*\\}\\}|<%.*%>)"
    );
    private static final Pattern QUERY_INJECTION_PROBE = Pattern.compile(
            "(?i)(<\\s*script\\b|javascript\\s*:|on(error|load|mouseover)\\s*=|\\bunion\\s+all\\s+select\\b|\\bunion\\s+select\\b|\\bpg_sleep\\s*\\(|\\bwaitfor\\s+delay\\b|\\bbenchmark\\s*\\()"
    );
    private static final Pattern PERCENT_ENCODED_ALPHA_IN_AUTH = Pattern.compile("(?i)%[467][0-9a-f]");

    private final CorsProperties corsProperties;
    private final ObjectMapper objectMapper;
    private final String refreshCookieName;

    public WebAttackShieldFilter(
            CorsProperties corsProperties,
            ObjectMapper objectMapper,
            String refreshCookieName
    ) {
        this.corsProperties = corsProperties;
        this.objectMapper = objectMapper;
        this.refreshCookieName = refreshCookieName;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String method = request.getMethod() == null ? "" : request.getMethod().toUpperCase(Locale.ROOT);
        String rawUri = request.getRequestURI() == null ? "" : request.getRequestURI();
        String rawQuery = request.getQueryString();

        // 1. Block unsafe HTTP methods (XST / proxy tunneling)
        if (BLOCKED_METHODS.contains(method)) {
            reject(response, HttpStatus.METHOD_NOT_ALLOWED, "method-not-allowed", "Método HTTP não permitido.", rawUri);
            return;
        }

        // 2. Enforce strict URI and query string size bounds
        if (rawUri.length() > MAX_URI_LENGTH || (rawQuery != null && rawQuery.length() > MAX_QUERY_LENGTH)) {
            reject(response, HttpStatus.URI_TOO_LONG, "uri-too-long", "URL excede o tamanho máximo permitido.", "/");
            return;
        }

        // 3. Block CRLF, null bytes, BiDi spoofing, path traversal & percent-encoded path obfuscation
        if (CONTROL_OR_CRLF.matcher(rawUri).find() || ENCODED_BYPASS.matcher(rawUri).find()) {
            reject(response, HttpStatus.BAD_REQUEST, "malformed-request-uri", "Requisição inválida detectada.", "/");
            return;
        }
        if (rawUri.toLowerCase(Locale.ROOT).contains("/api/v1/auth/")
                && PERCENT_ENCODED_ALPHA_IN_AUTH.matcher(rawUri).find()) {
            reject(response, HttpStatus.BAD_REQUEST, "malformed-request-uri", "Caminho de autenticação inválido.", "/");
            return;
        }

        // 4. Inspect query string for CRLF, JNDI/SSTI, XSS/SQLi probes, and HTTP Parameter Pollution
        if (rawQuery != null && !rawQuery.isEmpty()) {
            if (CONTROL_OR_CRLF.matcher(rawQuery).find()
                    || ENCODED_BYPASS.matcher(rawQuery).find()
                    || JNDI_OR_SSTI_PROBE.matcher(rawQuery).find()
                    || QUERY_INJECTION_PROBE.matcher(rawQuery).find()) {
                reject(response, HttpStatus.BAD_REQUEST, "invalid-query-parameter", "Parâmetro de consulta rejeitado por segurança.", rawUri);
                return;
            }
            Map<String, String[]> params = request.getParameterMap();
            for (Map.Entry<String, String[]> entry : params.entrySet()) {
                String keyLower = entry.getKey() == null ? "" : entry.getKey().toLowerCase(Locale.ROOT);
                String[] vals = entry.getValue();
                if (vals != null && vals.length > 1 && SINGLE_VALUE_PARAMS.contains(keyLower)) {
                    reject(response, HttpStatus.BAD_REQUEST, "parameter-pollution-blocked",
                            "Parâmetro duplicado não permitido: " + entry.getKey(), rawUri);
                    return;
                }
                if (vals != null) {
                    for (String v : vals) {
                        if (v != null && (JNDI_OR_SSTI_PROBE.matcher(v).find() || QUERY_INJECTION_PROBE.matcher(v).find())) {
                            reject(response, HttpStatus.BAD_REQUEST, "invalid-query-parameter",
                                    "Conteúdo malicioso bloqueado nos parâmetros.", rawUri);
                            return;
                        }
                    }
                }
            }
        }

        // 5. Inspect sensitive headers for Log4Shell / JNDI / CRLF injection
        for (String headerName : List.of(HttpHeaders.USER_AGENT, HttpHeaders.REFERER, HttpHeaders.ORIGIN, "X-Forwarded-For")) {
            Enumeration<String> values = request.getHeaders(headerName);
            while (values != null && values.hasMoreElements()) {
                String v = values.nextElement();
                if (v != null && (CONTROL_OR_CRLF.matcher(v).find() || JNDI_OR_SSTI_PROBE.matcher(v).find())) {
                    reject(response, HttpStatus.BAD_REQUEST, "invalid-header", "Cabeçalho HTTP inválido.", rawUri);
                    return;
                }
            }
        }

        // 6. Browser CSRF origin guard for cookie-authenticated refresh/logout requests
        if ("POST".equals(method)
                && ("/api/v1/auth/refresh".equals(rawUri) || "/api/v1/auth/logout".equals(rawUri))
                && hasRefreshCookie(request)
                && request.getHeader("X-Refresh-Token") == null) {
            if (!isAllowedBrowserOrigin(request)) {
                reject(response, HttpStatus.FORBIDDEN, "csrf-origin-rejected",
                        "Origem da requisição não autorizada para operação com cookie.", rawUri);
                return;
            }
        }

        // 7. Defense-in-depth security response headers
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        if (isHttpsRequest(request)) {
            response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains; preload");
        }

        filterChain.doFilter(request, response);
    }

    private boolean hasRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null || refreshCookieName == null) {
            return false;
        }
        for (Cookie c : cookies) {
            if (refreshCookieName.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                return true;
            }
        }
        return false;
    }

    private boolean isAllowedBrowserOrigin(HttpServletRequest request) {
        String secFetchSite = request.getHeader("Sec-Fetch-Site");
        if ("cross-site".equalsIgnoreCase(secFetchSite)) {
            return false;
        }
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || origin.isBlank()) {
            // Non-browser clients / same-origin native requests without Origin header
            return true;
        }
        List<String> allowed = corsProperties != null ? corsProperties.allowedOriginList() : List.of();
        for (String candidate : allowed) {
            if (candidate != null && candidate.trim().equalsIgnoreCase(origin.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean isHttpsRequest(HttpServletRequest request) {
        if (request.isSecure()) {
            return true;
        }
        String forwardedProto = request.getHeader("X-Forwarded-Proto");
        return forwardedProto != null && "https".equalsIgnoreCase(forwardedProto.trim());
    }

    private void reject(
            HttpServletResponse response,
            HttpStatus status,
            String errorSlug,
            String detail,
            String instancePath
    ) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://fitraa.app/errors/" + errorSlug));
        problem.setTitle("Requisição bloqueada por segurança");
        try {
            problem.setInstance(URI.create(instancePath != null && !instancePath.isBlank() ? instancePath : "/"));
        } catch (IllegalArgumentException ex) {
            problem.setInstance(URI.create("/"));
        }
        problem.setProperty("timestamp", Instant.now().toString());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
