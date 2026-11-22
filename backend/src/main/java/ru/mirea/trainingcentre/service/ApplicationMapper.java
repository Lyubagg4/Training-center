package ru.mirea.trainingcentre.service;

import org.springframework.stereotype.Component;
import ru.mirea.trainingcentre.domain.TrainingApplication;
import ru.mirea.trainingcentre.dto.ApplicationDtos.ApplicationResponse;

import java.util.Set;

@Component
public class ApplicationMapper {
    public ApplicationResponse toResponse(TrainingApplication application) {
        return new ApplicationResponse(application.getId(), application.getNumber(),
                application.getParticipantName(), application.getEmail(), application.getPhone(),
                application.getDesiredStartDate(),
                application.getCourse() == null ? null : application.getCourse().getId(),
                application.getCourse() == null ? null : application.getCourse().getCode(),
                application.getStatus(), application.getRequestedHours(), application.isPaid(),
                application.getPriorityLevel(),
                application.isArchived(), application.getArchivedAt(), Set.copyOf(application.getTags()),
                application.getCreatedAt(), application.getUpdatedAt(), application.getVersion());
    }
}
