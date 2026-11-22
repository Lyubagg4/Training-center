package ru.mirea.trainingcentre.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.PriorityLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ApplicationDtos {
    private ApplicationDtos() {
    }

    public record ApplicationRequest(
            @Size(max = 100) String number,
            @NotBlank @Size(max = 200) String participantName,
            @Email @Size(max = 254) String email,
            @Pattern(regexp = "^\\+7-\\d{3}-\\d{3}-\\d{2}-\\d{2}$", message = "некорректный телефон") String phone,
            @FutureOrPresent LocalDate desiredStartDate,
            UUID courseId,
            @NotNull ApplicationStatus status,
            @DecimalMin("1.0") @DecimalMax("999.0") BigDecimal requestedHours,
            boolean paid,
            @Size(max = 20) Set<@NotBlank @Size(max = 50) String> tags,
            Long version) {
    }

    public record ApplicationResponse(
            UUID id,
            String number,
            String participantName,
            String email,
            String phone,
            LocalDate desiredStartDate,
            UUID courseId,
            String courseCode,
            ApplicationStatus status,
            BigDecimal requestedHours,
            boolean paid,
            PriorityLevel priorityLevel,
            boolean archived,
            Instant archivedAt,
            Set<String> tags,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }

    public enum BulkAction { ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG }

    public record BulkRequest(
            @NotNull @Size(min = 1, max = 500) Set<UUID> ids,
            @NotNull BulkAction action,
            ApplicationStatus status,
            @Size(max = 50) String tag) {
    }

    public record BulkResult(int requested, int succeeded, List<BulkFailure> failures) {
    }

    public record BulkFailure(UUID id, String message) {
    }
}
