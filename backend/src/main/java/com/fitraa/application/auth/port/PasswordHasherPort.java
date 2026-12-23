package com.fitraa.application.auth.port;

public interface PasswordHasherPort {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String encodedHash);

    void performDummyCheck(String rawPassword);
}
