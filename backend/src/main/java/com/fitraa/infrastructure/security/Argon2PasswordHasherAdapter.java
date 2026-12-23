package com.fitraa.infrastructure.security;

import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.infrastructure.config.SecurityProperties;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class Argon2PasswordHasherAdapter implements PasswordHasherPort {

    private final Argon2PasswordEncoder encoder;
    private final String dummyHash;

    public Argon2PasswordHasherAdapter(SecurityProperties properties) {
        SecurityProperties.Argon2 cfg = properties.argon2();
        this.encoder = new Argon2PasswordEncoder(
                cfg.saltLength(),
                cfg.hashLength(),
                cfg.parallelism(),
                cfg.memoryKb(),
                cfg.iterations()
        );
        // Precomputed Argon2id hash used during failed-email login to equalize verification latency
        this.dummyHash = this.encoder.encode("fitraa-timing-mitigation-dummy-secret");
    }

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String encodedHash) {
        if (rawPassword == null || encodedHash == null || encodedHash.isBlank()) {
            return false;
        }
        return encoder.matches(rawPassword, encodedHash);
    }

    @Override
    public void performDummyCheck(String rawPassword) {
        encoder.matches(rawPassword != null ? rawPassword : "", dummyHash);
    }
}
