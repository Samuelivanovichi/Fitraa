package com.fitraa.web.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleLoginRequest(
        @NotBlank(message = "Token do Google é obrigatório.")
        @Size(max = 4096, message = "Token do Google inválido.")
        String idToken,
        Boolean lgpdConsentAccepted
) {
}
