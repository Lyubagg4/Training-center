package ru.mirea.trainingcentre.service;

import org.springframework.stereotype.Component;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.PriorityLevel;

import java.math.BigDecimal;

@Component
public class PriorityCalculator {
    private static final BigDecimal LARGE_PROGRAM = new BigDecimal("120");
    private static final BigDecimal MEDIUM_PROGRAM = new BigDecimal("40");

    public PriorityLevel calculate(ApplicationStatus status, BigDecimal requestedHours, boolean paid) {
        if (status == ApplicationStatus.APPROVED
                || status == ApplicationStatus.REJECTED
                || status == ApplicationStatus.CANCELLED) {
            return PriorityLevel.NOT_APPLICABLE;
        }

        boolean large = requestedHours != null && requestedHours.compareTo(LARGE_PROGRAM) >= 0;
        if (paid && large) return PriorityLevel.CRITICAL;
        if (paid || large) return PriorityLevel.HIGH;
        if (requestedHours != null && requestedHours.compareTo(MEDIUM_PROGRAM) >= 0) return PriorityLevel.MEDIUM;
        return PriorityLevel.LOW;
    }
}
