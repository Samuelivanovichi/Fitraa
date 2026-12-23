package com.fitraa.web.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Token é obrigatório.")
        @Size(max = 256, message = "Token inválido.")
        String token,

        @NotBlank(message = "Nova senha é obrigatória.")
        @Size(min = 8, max = 128, message = "A nova senha deve ter entre 8 e 128 caracteres.")
        String newPassword
) {
    public ResetPasswordRequest {
        token = token != null ? token.trim() : null;
    }
}
