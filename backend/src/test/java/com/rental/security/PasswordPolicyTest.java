package com.rental.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import com.rental.common.error.InvalidPasswordException;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsValidPassword() {
        assertThatCode(() -> policy.validate("Password1")).doesNotThrowAnyException();
    }

    @Test
    void rejectsTooShort() {
        assertThatThrownBy(() -> policy.validate("Aa1")).isInstanceOf(InvalidPasswordException.class);
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> policy.validate(null)).isInstanceOf(InvalidPasswordException.class);
    }

    @Test
    void rejectsWithoutDigit() {
        assertThatThrownBy(() -> policy.validate("Password")).isInstanceOf(InvalidPasswordException.class);
    }

    @Test
    void rejectsWithoutLetter() {
        assertThatThrownBy(() -> policy.validate("12345678")).isInstanceOf(InvalidPasswordException.class);
    }

    @Test
    void rejectsBeyondBcryptByteLimit() {
        String password = "Aa1".repeat(30);
        assertThatThrownBy(() -> policy.validate(password)).isInstanceOf(InvalidPasswordException.class);
    }
}
