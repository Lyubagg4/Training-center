package ru.mirea.trainingcentre.android.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Locale;
import java.util.stream.Collectors;

import ru.mirea.trainingcentre.android.model.ApiModels;

/**
 * Единая локализация технических enum-кодов backend для Android UI.
 *
 * <p>JSON enum-коды остаются без изменений, а русские названия задаются только
 * на уровне интерфейса.</p>
 */
public final class UiText {
    private UiText() {
    }

    public static String role(ApiModels.Role role) {
        if (role == null) return "—";
        return switch (role) {
            case ADMIN -> "Администратор";
            case MANAGER -> "Менеджер";
            case VIEWER -> "Наблюдатель";
        };
    }

    public static String roles(Collection<ApiModels.Role> roles) {
        if (roles == null || roles.isEmpty()) return "—";
        return roles.stream().map(UiText::role).collect(Collectors.joining(", "));
    }

    public static String status(ApiModels.ApplicationStatus status) {
        if (status == null) return "—";
        return switch (status) {
            case NEW -> "Новая";
            case UNDER_REVIEW -> "На рассмотрении";
            case APPROVED -> "Одобрена";
            case REJECTED -> "Отклонена";
            case CANCELLED -> "Отменена";
        };
    }

    public static String priority(ApiModels.PriorityLevel priority) {
        if (priority == null) return "—";
        return switch (priority) {
            case NOT_APPLICABLE -> "Не рассчитывается";
            case LOW -> "Низкий";
            case MEDIUM -> "Средний";
            case HIGH -> "Высокий";
            case CRITICAL -> "Критический";
        };
    }

    public static String educationType(ApiModels.EducationType type) {
        if (type == null) return "—";
        return switch (type) {
            case FULL_TIME -> "Очная";
            case PART_TIME -> "Очно-заочная";
            case ONLINE -> "Онлайн";
        };
    }

    /** Форматирует числовой показатель часов без лишних нулей после целого значения. */
    public static String hours(BigDecimal hours) {
        if (hours == null) return "—";
        BigDecimal normalized = hours.setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
        return normalized.toPlainString();
    }

    public static String yesNo(boolean value) {
        return value ? "Да" : "Нет";
    }

    public static String course(ApiModels.Course course) {
        if (course == null) return "Без курса";
        StringBuilder result = new StringBuilder(course.code == null ? "" : course.code);
        if (course.name != null && !course.name.trim().isEmpty()) result.append(" — ").append(course.name);
        return result.toString();
    }

    public static String auditEvent(String eventType) {
        if (eventType == null) return "—";
        if (eventType.startsWith("APPLICATION_BULK_")) return "Массовая операция с заявками";
        return switch (eventType) {
            case "LOGIN_SUCCESS" -> "Успешный вход";
            case "LOGIN_FAILED" -> "Неудачный вход";
            case "LOGOUT" -> "Выход";
            case "REFRESH_REUSE_DETECTED" -> "Повторное использование refresh-токена";
            case "PASSWORD_CHANGED" -> "Смена пароля";
            case "INITIAL_PASSWORD_CHANGED" -> "Установка постоянного пароля";
            case "APPLICATION_CREATED" -> "Создание заявки";
            case "APPLICATION_UPDATED" -> "Изменение заявки";
            case "APPLICATION_ARCHIVED" -> "Архивирование заявки";
            case "APPLICATION_RESTORED" -> "Восстановление заявки";
            case "APPLICATION_PERMANENTLY_DELETED" -> "Окончательное удаление заявки";
            case "APPLICATION_CSV_IMPORTED" -> "Импорт CSV";
            case "APPLICATION_CSV_EXPORTED" -> "Экспорт CSV";
            case "COURSE_CREATED" -> "Создание курса";
            case "COURSE_UPDATED" -> "Изменение курса";
            case "COURSE_ACTIVATED" -> "Включение курса";
            case "COURSE_DEACTIVATED" -> "Отключение курса";
            case "NOTE_CREATED" -> "Создание заметки";
            case "NOTE_UPDATED" -> "Изменение заметки";
            case "NOTE_DELETED" -> "Удаление заметки";
            case "USER_CREATED" -> "Создание пользователя";
            case "USER_UPDATED" -> "Изменение пользователя";
            case "USER_PASSWORD_RESET" -> "Сброс пароля пользователя";
            default -> eventType.toLowerCase(Locale.ROOT).replace('_', ' ');
        };
    }
}
