package ru.mirea.trainingcentre.filter;

import org.springframework.stereotype.Component;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.PriorityLevel;
import ru.mirea.trainingcentre.error.BadRequestException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SmartFilterParser {
    private static final Pattern TOKEN = Pattern.compile("\\\"([^\\\"]*)\\\"|(\\S+)");
    private static final Pattern HOURS = Pattern.compile("^(?:часы|hours|h)(<=|>=|=|<|>)([0-9]+(?:[.,][0-9])?)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public ApplicationFilter parse(String source) {
        List<String> free = new ArrayList<>();
        String course = null;
        ApplicationStatus status = null;
        Boolean paid = null;
        PriorityLevel priority = null;
        String tag = null;
        Boolean archived = false;
        List<ApplicationFilter.HoursConstraint> hours = new ArrayList<>();

        if (source == null || source.isBlank()) {
            return new ApplicationFilter("", null, null, null, null, null, false, List.of());
        }
        if (source.length() > 500) throw new BadRequestException("Строка фильтра слишком длинная");

        Matcher matcher = TOKEN.matcher(source.trim());
        while (matcher.find()) {
            String raw = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            String token = raw.trim();
            if (token.isEmpty()) continue;
            String lower = token.toLowerCase(Locale.ROOT);

            Matcher hoursMatcher = HOURS.matcher(lower);
            if (hoursMatcher.matches()) {
                BigDecimal value = new BigDecimal(hoursMatcher.group(2).replace(',', '.'));
                if (value.compareTo(new BigDecimal("1")) < 0 || value.compareTo(new BigDecimal("999")) > 0) {
                    throw new BadRequestException("Значение часов должно быть от 1 до 999");
                }
                hours.add(new ApplicationFilter.HoursConstraint(operator(hoursMatcher.group(1)), value));
                continue;
            }

            int colon = token.indexOf(':');
            if (colon > 0) {
                String key = lower.substring(0, colon);
                String value = stripQuotes(token.substring(colon + 1).trim());
                String normalized = value.toLowerCase(Locale.ROOT);
                switch (key) {
                    case "курс", "course" -> course = value;
                    case "статус", "status" -> status = status(normalized);
                    case "платная", "платно", "paid" -> paid = booleanValue(normalized, "платная");
                    case "приоритет", "priority" -> priority = priority(normalized);
                    case "тег", "tag" -> tag = value;
                    case "архив", "archived" -> archived = archivedValue(normalized);
                    default -> free.add(token);
                }
            } else {
                free.add(token);
            }
        }
        return new ApplicationFilter(String.join(" ", free), blankToNull(course), status, paid, priority,
                blankToNull(tag), archived, List.copyOf(hours));
    }

    private static ApplicationFilter.Operator operator(String value) {
        return switch (value) {
            case "<" -> ApplicationFilter.Operator.LT;
            case "<=" -> ApplicationFilter.Operator.LTE;
            case "=" -> ApplicationFilter.Operator.EQ;
            case ">=" -> ApplicationFilter.Operator.GTE;
            case ">" -> ApplicationFilter.Operator.GT;
            default -> throw new BadRequestException("Неизвестный оператор сравнения часов");
        };
    }

    private static ApplicationStatus status(String value) {
        return switch (value.replace('-', '_')) {
            case "новая", "новый", "new" -> ApplicationStatus.NEW;
            case "на_рассмотрении", "рассмотрение", "under_review" -> ApplicationStatus.UNDER_REVIEW;
            case "одобрена", "одобрен", "approved" -> ApplicationStatus.APPROVED;
            case "отклонена", "отклонен", "rejected" -> ApplicationStatus.REJECTED;
            case "отменена", "отменен", "cancelled", "canceled" -> ApplicationStatus.CANCELLED;
            default -> throw new BadRequestException("Неизвестный статус: " + value);
        };
    }

    private static PriorityLevel priority(String value) {
        return switch (value) {
            case "не_рассчитывается", "неприменимо", "not_applicable", "n/a" -> PriorityLevel.NOT_APPLICABLE;
            case "низкий", "low" -> PriorityLevel.LOW;
            case "средний", "medium" -> PriorityLevel.MEDIUM;
            case "высокий", "high" -> PriorityLevel.HIGH;
            case "критический", "critical" -> PriorityLevel.CRITICAL;
            default -> throw new BadRequestException("Неизвестный приоритет: " + value);
        };
    }

    private static Boolean booleanValue(String value, String field) {
        return switch (value) {
            case "да", "yes", "true", "1" -> true;
            case "нет", "no", "false", "0" -> false;
            default -> throw new BadRequestException("Поле «" + field + "» принимает да/нет");
        };
    }

    private static Boolean archivedValue(String value) {
        if (value.equals("все") || value.equals("all")) return null;
        return booleanValue(value, "архив");
    }

    private static String stripQuotes(String value) {
        return value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")
                ? value.substring(1, value.length() - 1) : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
