package ru.mirea.trainingcentre.security;

import org.junit.jupiter.api.Test;
import ru.mirea.trainingcentre.error.BadRequestException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsStrongPassword() {
        assertThatCode(() -> policy.validate("Correct-Horse-2026!", "manager@training-centre.example.org"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPasswordContainingLogin() {
        assertThatThrownBy(() -> policy.validate("Manager-Strong-2026!", "manager@example.edu"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsShortPassword() {
        assertThatThrownBy(() -> policy.validate("Ab1!x", "manager@example.edu"))
                .isInstanceOf(BadRequestException.class);
    }
}
