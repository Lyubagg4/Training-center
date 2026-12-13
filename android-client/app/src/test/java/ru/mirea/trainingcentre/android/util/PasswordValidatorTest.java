package ru.mirea.trainingcentre.android.util;

import org.junit.Test;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/** Проверка клиентской копии серверной PasswordPolicy. Реальные пароли не используются. */
public class PasswordValidatorTest {
    @Test
    public void acceptsStrongPassword() {
        assertNull(PasswordValidator.validate("Zayavka!2026-Qa", "admin@example.org"));
    }

    @Test
    public void rejectsShortPassword() {
        assertNotNull(PasswordValidator.validate("Sh0rt!pa", "admin@example.org"));
    }

    @Test
    public void rejectsPasswordWithoutSpecialCharacter() {
        assertNotNull(PasswordValidator.validate("Zayavka2026Qa", "admin@example.org"));
    }

    @Test
    public void rejectsPasswordContainingEmailLocalPart() {
        assertNotNull(PasswordValidator.validate("Adm1!admin-secret-2026", "admin@example.org"));
    }
}
