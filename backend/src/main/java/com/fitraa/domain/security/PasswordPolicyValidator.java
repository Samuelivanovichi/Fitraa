package com.fitraa.domain.security;

import com.fitraa.domain.exception.BadRequestException;
import java.util.Locale;
import java.util.Set;

/**
 * NIST SP 800-63B aligned password policy validator blocking breached, trivial,
 * repetitive, sequential, and identifier-derived passwords.
 */
public final class PasswordPolicyValidator {

    private static final Set<String> COMMON_BREACHED_PASSWORDS = Set.of(
            "12345678", "123456789", "1234567890", "01234567", "0123456789",
            "87654321", "987654321", "00000000", "11111111", "22222222",
            "password", "password1", "password123", "passw0rd", "p@ssword",
            "qwerty12", "qwerty123", "qwertyuiop", "asdfghjk", "zxcvbnm1",
            "abc12345", "abcd1234", "admin123", "admin1234", "welcome1",
            "letmein1", "iloveyou", "sunshine", "princess", "football",
            "brasil123", "senha123", "senha1234", "minhasenha", "mudar123",
            "academia", "academia1", "academia123", "treino123", "fitraa123"
    );

    private PasswordPolicyValidator() {
    }

    public static void validateForAccount(String password, String email, String fullName) {
        if (password == null || password.length() < 8 || password.length() > 128) {
            throw new BadRequestException("invalid-password", "A senha deve ter entre 8 e 128 caracteres.");
        }
        String trimmed = password.trim();
        if (trimmed.length() < 8) {
            throw new BadRequestException("invalid-password", "A senha não pode ser composta apenas por espaços.");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (COMMON_BREACHED_PASSWORDS.contains(lower)) {
            throw new BadRequestException(
                    "weak-password",
                    "Esta senha é muito comum e fácil de adivinhar. Escolha uma combinação mais segura."
            );
        }
        // Reject all-identical characters (e.g., "aaaaaaaa")
        char first = password.charAt(0);
        boolean allSame = true;
        for (int i = 1; i < password.length(); i++) {
            if (password.charAt(i) != first) {
                allSame = false;
                break;
            }
        }
        if (allSame) {
            throw new BadRequestException(
                    "weak-password",
                    "A senha não pode repetir apenas o mesmo caractere."
            );
        }
        // Reject passwords directly matching email or email local part
        if (email != null && !email.isBlank()) {
            String normEmail = email.trim().toLowerCase(Locale.ROOT);
            int at = normEmail.indexOf('@');
            String localPart = at > 0 ? normEmail.substring(0, at) : normEmail;
            if (lower.equals(normEmail) || (localPart.length() >= 4 && lower.equals(localPart))) {
                throw new BadRequestException(
                        "weak-password",
                        "A senha não pode ser igual ao seu e-mail."
                );
            }
        }
        // Reject passwords identical to user's full name
        if (fullName != null && fullName.trim().length() >= 4) {
            if (lower.equals(fullName.trim().toLowerCase(Locale.ROOT))) {
                throw new BadRequestException(
                        "weak-password",
                        "A senha não pode ser igual ao seu nome."
                );
            }
        }
    }
}
