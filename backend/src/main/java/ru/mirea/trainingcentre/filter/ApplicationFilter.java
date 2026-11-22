package ru.mirea.trainingcentre.filter;

import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.PriorityLevel;

import java.math.BigDecimal;
import java.util.List;

public record ApplicationFilter(
        String freeText,
        String course,
        ApplicationStatus status,
        Boolean paid,
        PriorityLevel priority,
        String tag,
        Boolean archived,
        List<HoursConstraint> hours) {
    public enum Operator { LT, LTE, EQ, GTE, GT }
    public record HoursConstraint(Operator operator, BigDecimal value) { }
}
