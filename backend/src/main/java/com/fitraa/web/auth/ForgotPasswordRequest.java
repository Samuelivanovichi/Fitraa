package com.fitraa.web.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "E-mail é obrigatório.")
        @Email(message = "Informe um endereço de e-mail válido.")
        @Size(max = 255, message = "E-mail deve ter no máximo 255 caracteres.")
        String email
) {
    public ForgotPasswordRequest {
        email = email != null ? email.trim() : null;
    }
}
