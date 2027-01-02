package com.fitraa.infrastructure.config;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.SocketOptions;
import java.net.URI;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

/**
 * Normalizes Redis connection properties (host, username, password, TLS) so
 * cloud providers such as Upstash work reliably even if values contain
 * surrounding whitespace, quotes, or full redis:// / rediss:// URIs.
 */
@Configuration
public class RedisConnectionConfig {

    private static final Logger log = LoggerFactory.getLogger(RedisConnectionConfig.class);

    @Bean
    @Primary
    public LettuceConnectionFactory redisConnectionFactory(RedisProperties properties) {
        String host = clean(properties.getHost());
        int port = properties.getPort();
        String username = clean(properties.getUsername());
        String password = clean(properties.getPassword());
        boolean useSsl = properties.getSsl() != null && properties.getSsl().isEnabled();

        // Support accidental paste of full rediss://default:TOKEN@host:6379 into REDIS_PASSWORD or REDIS_HOST
        String uriCandidate = looksLikeRedisUri(password) ? password
                : (looksLikeRedisUri(host) ? host : clean(properties.getUrl()));
        if (looksLikeRedisUri(uriCandidate)) {
            try {
                URI uri = URI.create(uriCandidate);
                if (uri.getScheme() != null && uri.getScheme().equalsIgnoreCase("rediss")) {
                    useSsl = true;
                }
                if (uri.getHost() != null && !uri.getHost().isBlank()) {
                    host = uri.getHost();
                }
                if (uri.getPort() > 0) {
                    port = uri.getPort();
                }
                if (uri.getUserInfo() != null && !uri.getUserInfo().isBlank()) {
                    int colon = uri.getUserInfo().indexOf(':');
                    if (colon >= 0) {
                        String u = uri.getUserInfo().substring(0, colon);
                        String p = uri.getUserInfo().substring(colon + 1);
                        if (!u.isBlank()) {
                            username = u;
                        }
                        if (!p.isBlank()) {
                            password = p;
                        }
                    } else {
                        password = uri.getUserInfo();
                    }
                }
            } catch (IllegalArgumentException ex) {
                log.warn("Could not parse Redis URI value cleanly (malformed URI syntax; details redacted).");
            }
        }

        // Strip accidental https:// or http:// scheme from REDIS_HOST
        if (host != null && (host.startsWith("https://") || host.startsWith("http://"))) {
            try {
                URI httpUri = URI.create(host);
                if (httpUri.getHost() != null && !httpUri.getHost().isBlank()) {
                    host = httpUri.getHost();
                }
                if (host.endsWith(".upstash.io")) {
                    useSsl = true;
                }
            } catch (IllegalArgumentException ignored) {
                // Keep sanitized host
            }
        }

        if (host == null || host.isBlank()) {
            host = "localhost";
        }
        if (host.endsWith(".upstash.io")) {
            useSsl = true;
            if (username == null || username.isBlank()) {
                username = "default";
            }
        }

        RedisStandaloneConfiguration standalone = new RedisStandaloneConfiguration(host, port);
        if (username != null && !username.isBlank()) {
            standalone.setUsername(username);
        }
        if (password != null && !password.isBlank()) {
            standalone.setPassword(RedisPassword.of(password));
        }

        Duration timeout = properties.getTimeout() != null ? properties.getTimeout() : Duration.ofMillis(1500);
        SocketOptions socketOptions = SocketOptions.builder()
                .connectTimeout(Duration.ofMillis(1500))
                .keepAlive(true)
                .build();
        ClientOptions clientOptions = ClientOptions.builder()
                .socketOptions(socketOptions)
                .autoReconnect(true)
                .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
                .build();

        LettuceClientConfiguration.LettuceClientConfigurationBuilder clientBuilder = LettuceClientConfiguration.builder()
                .commandTimeout(timeout)
                .clientOptions(clientOptions);
        if (useSsl) {
            clientBuilder.useSsl();
        }

        log.info("Configured Redis client -> host='{}', port={}, ssl={}, usernameSet={}, passwordLen={}",
                host, port, useSsl, username != null && !username.isBlank(), password != null ? password.length() : 0);

        return new LettuceConnectionFactory(standalone, clientBuilder.build());
    }

    private static boolean looksLikeRedisUri(String value) {
        if (value == null) {
            return false;
        }
        String lower = value.toLowerCase();
        return lower.startsWith("rediss://") || lower.startsWith("redis://");
    }

    private static String clean(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s.isEmpty() ? null : s;
    }
}
