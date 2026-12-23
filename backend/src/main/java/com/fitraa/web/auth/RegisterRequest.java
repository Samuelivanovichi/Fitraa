package com.fitraa.web.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "E-mail é obrigatório.")
        @Email(message = "Informe um endereço de e-mail válido.")
        @Size(max = 255, message = "E-mail deve ter no máximo 255 caracteres.")
        String email,

        @NotBlank(message = "Senha é obrigatória.")
        @Size(min = 8, max = 128, message = "Senha deve ter entre 8 e 128 caracteres.")
        String password,

        @NotBlank(message = "Nome completo é obrigatório.")
        @Size(min = 2, max = 120, message = "Nome completo deve ter entre 2 e 120 caracteres.")
        @Pattern(regexp = ".*\\S.*", message = "Nome completo não pode conter apenas espaços.")
        String fullName,

        Boolean lgpdConsentAccepted,

        Boolean healthDataConsentAccepted
) {
    public RegisterRequest {
        email = email != null ? email.trim() : null;
        fullName = fullName != null ? fullName.trim() : null;
    }

    public RegisterRequest(String email, String password, String fullName) {
        this(email, password, fullName, true, true);
    }
}
