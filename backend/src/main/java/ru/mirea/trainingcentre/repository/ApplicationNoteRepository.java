package ru.mirea.trainingcentre.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.trainingcentre.domain.ApplicationNote;

import java.util.List;
import java.util.UUID;

public interface ApplicationNoteRepository extends JpaRepository<ApplicationNote, UUID> {
    List<ApplicationNote> findByApplicationIdOrderByPinnedDescCreatedAtDesc(UUID applicationId);
}
