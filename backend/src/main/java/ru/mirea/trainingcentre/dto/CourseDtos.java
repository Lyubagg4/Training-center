package ru.mirea.trainingcentre.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ru.mirea.trainingcentre.domain.EducationType;

import java.time.Instant;
import java.util.UUID;

public final class CourseDtos {
    private CourseDtos() {
    }

    public record CourseRequest(
            @NotBlank @Size(max = 50) String code,
            @Size(max = 200) String name,
            EducationType educationType,
            @Min(1) @Max(2000) Integer durationHours,
            Boolean active,
            Long version) {
    }

    public record CourseResponse(
            UUID id,
            String code,
            String name,
            EducationType educationType,
            Integer durationHours,
            boolean active,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }
}
