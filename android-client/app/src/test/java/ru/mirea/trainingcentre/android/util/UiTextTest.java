package ru.mirea.trainingcentre.android.util;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.EnumSet;

import ru.mirea.trainingcentre.android.model.ApiModels;

import static org.junit.Assert.assertEquals;

/** Проверяет локализацию текущего backend-контракта для UI. */
public class UiTextTest {
    @Test
    public void localizesRoles() {
        assertEquals("Администратор", UiText.role(ApiModels.Role.ADMIN));
        assertEquals("Менеджер", UiText.role(ApiModels.Role.MANAGER));
        assertEquals("Наблюдатель", UiText.role(ApiModels.Role.VIEWER));
        // EnumSet перебирает роли в порядке объявления enum, а не добавления.
        assertEquals("Менеджер, Администратор",
                UiText.roles(EnumSet.of(ApiModels.Role.ADMIN, ApiModels.Role.MANAGER)));
    }

    @Test
    public void localizesApplicationStatuses() {
        assertEquals("Новая", UiText.status(ApiModels.ApplicationStatus.NEW));
        assertEquals("На рассмотрении", UiText.status(ApiModels.ApplicationStatus.UNDER_REVIEW));
        assertEquals("Одобрена", UiText.status(ApiModels.ApplicationStatus.APPROVED));
        assertEquals("Отклонена", UiText.status(ApiModels.ApplicationStatus.REJECTED));
        assertEquals("Отменена", UiText.status(ApiModels.ApplicationStatus.CANCELLED));
    }

    @Test
    public void localizesNotApplicablePriority() {
        assertEquals("Не рассчитывается", UiText.priority(ApiModels.PriorityLevel.NOT_APPLICABLE));
    }

    @Test
    public void formatsHoursWithoutRedundantZeroes() {
        assertEquals("40.5", UiText.hours(new BigDecimal("40.50")));
        assertEquals("72", UiText.hours(new BigDecimal("72.00")));
        assertEquals("999", UiText.hours(new BigDecimal("999")));
    }
}
