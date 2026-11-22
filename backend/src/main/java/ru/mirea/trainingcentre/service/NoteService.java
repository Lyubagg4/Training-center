package ru.mirea.trainingcentre.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.trainingcentre.domain.ApplicationNote;
import ru.mirea.trainingcentre.domain.Role;
import ru.mirea.trainingcentre.domain.TrainingApplication;
import ru.mirea.trainingcentre.domain.UserAccount;
import ru.mirea.trainingcentre.dto.NoteDtos.NoteRequest;
import ru.mirea.trainingcentre.dto.NoteDtos.NoteResponse;
import ru.mirea.trainingcentre.error.ConflictException;
import ru.mirea.trainingcentre.error.NotFoundException;
import ru.mirea.trainingcentre.repository.ApplicationNoteRepository;
import ru.mirea.trainingcentre.repository.ApplicationRepository;
import ru.mirea.trainingcentre.security.CurrentUserService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class NoteService {
    private final ApplicationNoteRepository notes;
    private final ApplicationRepository applications;
    private final CurrentUserService currentUser;
    private final AuditService audit;

    public NoteService(ApplicationNoteRepository notes, ApplicationRepository applications,
                       CurrentUserService currentUser, AuditService audit) {
        this.notes = notes;
        this.applications = applications;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> list(UUID applicationId) {
        requireApplication(applicationId);
        return notes.findByApplicationIdOrderByPinnedDescCreatedAtDesc(applicationId)
                .stream().map(NoteService::toResponse).toList();
    }

    @Transactional
    public NoteResponse create(UUID applicationId, NoteRequest request) {
        TrainingApplication application = requireApplication(applicationId);
        UserAccount actor = currentUser.requireEntity();
        ApplicationNote note = new ApplicationNote(UUID.randomUUID(), application, actor,
                request.body().trim(), request.pinned());
        notes.save(note);
        audit.record("NOTE_CREATED", "APPLICATION_NOTE", note.getId(), "Добавлена заметка к заявке",
                Map.of("applicationId", applicationId));
        return toResponse(note);
    }

    @Transactional
    public NoteResponse update(UUID applicationId, UUID noteId, NoteRequest request) {
        ApplicationNote note = requireNote(applicationId, noteId);
        UserAccount actor = currentUser.requireEntity();
        assertOwnerOrAdmin(note, actor);
        if (request.version() == null || request.version() != note.getVersion())
            throw new ConflictException("Заметка уже изменена. Обновите данные");
        note.setBody(request.body().trim());
        note.setPinned(request.pinned());
        audit.record("NOTE_UPDATED", "APPLICATION_NOTE", noteId, "Изменена заметка", Map.of("applicationId", applicationId));
        return toResponse(note);
    }

    @Transactional
    public void delete(UUID applicationId, UUID noteId) {
        ApplicationNote note = requireNote(applicationId, noteId);
        UserAccount actor = currentUser.requireEntity();
        assertOwnerOrAdmin(note, actor);
        notes.delete(note);
        audit.record("NOTE_DELETED", "APPLICATION_NOTE", noteId, "Удалена заметка", Map.of("applicationId", applicationId));
    }

    private TrainingApplication requireApplication(UUID id) {
        return applications.findById(id).orElseThrow(() -> new NotFoundException("Заявка не найдена"));
    }

    private ApplicationNote requireNote(UUID applicationId, UUID noteId) {
        ApplicationNote note = notes.findById(noteId).orElseThrow(() -> new NotFoundException("Заметка не найдена"));
        if (!note.getApplication().getId().equals(applicationId)) throw new NotFoundException("Заметка не найдена");
        return note;
    }

    private static void assertOwnerOrAdmin(ApplicationNote note, UserAccount actor) {
        if (!note.getAuthor().getId().equals(actor.getId()) && !actor.getRoles().contains(Role.ADMIN)) {
            throw new AccessDeniedException("Only note author or administrator can modify it");
        }
    }

    private static NoteResponse toResponse(ApplicationNote note) {
        return new NoteResponse(note.getId(), note.getApplication().getId(), note.getAuthor().getId(),
                note.getAuthor().getDisplayName(), note.getBody(), note.isPinned(),
                note.getCreatedAt(), note.getUpdatedAt(), note.getVersion());
    }
}
