package com.fitraa.infrastructure.security;

import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.util.concurrent.Semaphore;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class Argon2PasswordHasherAdapter implements PasswordHasherPort {

    // Caps concurrent Argon2id native allocations to <=2 (<=24MB peak) so simultaneous logins never OOM 512MB containers
    private final Semaphore hashingPermits = new Semaphore(2, true);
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
        hashingPermits.acquireUninterruptibly();
        try {
            return encoder.encode(rawPassword);
        } finally {
            hashingPermits.release();
        }
    }

    @Override
    public boolean matches(String rawPassword, String encodedHash) {
        if (rawPassword == null || encodedHash == null || encodedHash.isBlank()) {
            return false;
        }
        hashingPermits.acquireUninterruptibly();
        try {
            return encoder.matches(rawPassword, encodedHash);
        } finally {
            hashingPermits.release();
        }
    }

    @Override
    public void performDummyCheck(String rawPassword) {
        hashingPermits.acquireUninterruptibly();
        try {
            encoder.matches(rawPassword != null ? rawPassword : "", dummyHash);
        } finally {
            hashingPermits.release();
        }
    }
}
