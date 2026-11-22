package ru.mirea.trainingcentre.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.trainingcentre.dto.NoteDtos.NoteRequest;
import ru.mirea.trainingcentre.dto.NoteDtos.NoteResponse;
import ru.mirea.trainingcentre.service.NoteService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/applications/{applicationId}/notes")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
public class NoteController {
    private final NoteService notes;

    public NoteController(NoteService notes) { this.notes = notes; }

    @GetMapping
    public List<NoteResponse> list(@PathVariable UUID applicationId) { return notes.list(applicationId); }

    @PostMapping
    public ResponseEntity<NoteResponse> create(@PathVariable UUID applicationId,
                                               @Valid @RequestBody NoteRequest request) {
        return ResponseEntity.status(201).body(notes.create(applicationId, request));
    }

    @PutMapping("/{noteId}")
    public NoteResponse update(@PathVariable UUID applicationId, @PathVariable UUID noteId,
                               @Valid @RequestBody NoteRequest request) {
        return notes.update(applicationId, noteId, request);
    }

    @DeleteMapping("/{noteId}")
    public ResponseEntity<Void> delete(@PathVariable UUID applicationId, @PathVariable UUID noteId) {
        notes.delete(applicationId, noteId);
        return ResponseEntity.noContent().build();
    }
}
