package ru.mirea.trainingcentre.service;

import org.junit.jupiter.api.Test;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.PriorityLevel;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PriorityCalculatorTest {
    private final PriorityCalculator calculator = new PriorityCalculator();

    @Test
    void paidLargeProgramIsCritical() {
        assertThat(calculator.calculate(ApplicationStatus.NEW, new BigDecimal("160.0"), true))
                .isEqualTo(PriorityLevel.CRITICAL);
    }

    @Test
    void shortFreeProgramIsLow() {
        assertThat(calculator.calculate(ApplicationStatus.NEW, new BigDecimal("16.0"), false))
                .isEqualTo(PriorityLevel.LOW);
    }

    @Test
    void finishedApplicationHasNoPriority() {
        assertThat(calculator.calculate(ApplicationStatus.APPROVED, new BigDecimal("160.0"), true))
                .isEqualTo(PriorityLevel.NOT_APPLICABLE);
    }

    @Test
    void mediumProgramIsMedium() {
        assertThat(calculator.calculate(ApplicationStatus.UNDER_REVIEW, new BigDecimal("72.0"), false))
                .isEqualTo(PriorityLevel.MEDIUM);
    }

    @Test
    void paidShortProgramIsHigh() {
        assertThat(calculator.calculate(ApplicationStatus.UNDER_REVIEW, new BigDecimal("24.0"), true))
                .isEqualTo(PriorityLevel.HIGH);
    }

    @Test
    void freeLargeProgramIsHigh() {
        assertThat(calculator.calculate(ApplicationStatus.NEW, new BigDecimal("250.0"), false))
                .isEqualTo(PriorityLevel.HIGH);
    }
}
