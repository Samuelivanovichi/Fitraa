package com.fitraa.application.auth.port;

public interface RefreshTokenGeneratorPort {

    String generateOpaqueToken();

    String hashToken(String rawToken);
}
