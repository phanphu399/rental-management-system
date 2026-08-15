package com.rental.security;

import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import com.rental.common.error.InvalidPasswordException;

/**
 * V1 password policy (decision D5): 8-72 characters, at least one letter and
 * one digit. BCrypt truncates input at 72 bytes, so the policy also enforces
 * the UTF-8 byte length limit explicitly. Enforced at both DTO (length) and
 * domain level (full policy).
 */
@Component
public class PasswordPolicy {

    public static final int MIN_LENGTH = 8;

    public void validate(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new InvalidPasswordException("Password must be at least 8 characters long");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidPasswordException("Password must be at most 72 bytes long");
        }
        if (!password.chars().anyMatch(Character::isLetter)) {
            throw new InvalidPasswordException("Password must contain at least one letter");
        }
        if (!password.chars().anyMatch(Character::isDigit)) {
            throw new InvalidPasswordException("Password must contain at least one digit");
        }
    }
}
