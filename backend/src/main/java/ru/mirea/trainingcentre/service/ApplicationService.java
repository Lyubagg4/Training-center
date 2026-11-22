package ru.mirea.trainingcentre.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.trainingcentre.config.AppProperties;
import ru.mirea.trainingcentre.domain.Course;
import ru.mirea.trainingcentre.domain.TrainingApplication;
import ru.mirea.trainingcentre.domain.UserAccount;
import ru.mirea.trainingcentre.dto.ApplicationDtos.ApplicationRequest;
import ru.mirea.trainingcentre.dto.ApplicationDtos.ApplicationResponse;
import ru.mirea.trainingcentre.dto.ApplicationDtos.BulkAction;
import ru.mirea.trainingcentre.dto.ApplicationDtos.BulkFailure;
import ru.mirea.trainingcentre.dto.ApplicationDtos.BulkRequest;
import ru.mirea.trainingcentre.dto.ApplicationDtos.BulkResult;
import ru.mirea.trainingcentre.error.BadRequestException;
import ru.mirea.trainingcentre.error.ConflictException;
import ru.mirea.trainingcentre.error.NotFoundException;
import ru.mirea.trainingcentre.filter.ApplicationFilter;
import ru.mirea.trainingcentre.filter.ApplicationSpecifications;
import ru.mirea.trainingcentre.filter.SmartFilterParser;
import ru.mirea.trainingcentre.repository.ApplicationNoteRepository;
import ru.mirea.trainingcentre.repository.ApplicationRepository;
import ru.mirea.trainingcentre.repository.CourseRepository;
import ru.mirea.trainingcentre.security.CurrentUserService;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ApplicationService {
    private final ApplicationRepository applications;
    private final ApplicationNoteRepository notes;
    private final CourseRepository courses;
    private final CurrentUserService currentUser;
    private final SmartFilterParser parser;
    private final ApplicationMapper mapper;
    private final PriorityCalculator priorityCalculator;
    private final AuditService audit;
    private final AppProperties properties;

    public ApplicationService(ApplicationRepository applications, ApplicationNoteRepository notes,
                              CourseRepository courses, CurrentUserService currentUser,
                              SmartFilterParser parser, ApplicationMapper mapper,
                              PriorityCalculator priorityCalculator, AuditService audit,
                              AppProperties properties) {
        this.applications = applications;
        this.notes = notes;
        this.courses = courses;
        this.currentUser = currentUser;
        this.parser = parser;
        this.mapper = mapper;
        this.priorityCalculator = priorityCalculator;
        this.audit = audit;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public Page<ApplicationResponse> search(String query, Pageable pageable) {
        ApplicationFilter filter = parser.parse(query);
        return applications.findAll(ApplicationSpecifications.from(filter), pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(UUID id) {
        return mapper.toResponse(require(id));
    }

    @Transactional
    public ApplicationResponse create(ApplicationRequest request) {
        UserAccount actor = currentUser.requireEntity();
        validateNumber(request.number(), null);
        TrainingApplication application = new TrainingApplication(UUID.randomUUID(),
                normalizeRequired(request.participantName()), actor);
        apply(application, request, actor);

        TrainingApplication saved = applications.save(application);
        audit.record("APPLICATION_CREATED", "APPLICATION", saved.getId(),
                "Создана заявка " + displayName(saved), Map.of());

        applications.flush();
        return mapper.toResponse(saved);
    }

    @Transactional
    public ApplicationResponse update(UUID id, ApplicationRequest request) {
        TrainingApplication application = require(id);
        verifyVersion(request.version(), application.getVersion());
        validateNumber(request.number(), id);
        UserAccount actor = currentUser.requireEntity();
        apply(application, request, actor);
        audit.record("APPLICATION_UPDATED", "APPLICATION", id,
                "Изменена заявка " + displayName(application), Map.of("version", application.getVersion()));

        TrainingApplication saved = applications.save(application);
        applications.flush();
        return mapper.toResponse(saved);
    }

    @Transactional
    public ApplicationResponse archive(UUID id) {
        TrainingApplication application = require(id);
        archiveInternal(application, currentUser.requireEntity());
        audit.record("APPLICATION_ARCHIVED", "APPLICATION", id,
                "Заявка перемещена в архив", Map.of());
        return mapper.toResponse(application);
    }

    @Transactional
    public ApplicationResponse restore(UUID id) {
        TrainingApplication application = require(id);
        application.setArchived(false);
        application.setArchivedAt(null);
        application.setArchivedBy(null);
        application.setUpdatedBy(currentUser.requireEntity());
        audit.record("APPLICATION_RESTORED", "APPLICATION", id,
                "Заявка восстановлена из архива", Map.of());
        return mapper.toResponse(application);
    }

    @Transactional
    public void permanentDelete(UUID id, String confirmation) {
        if (!properties.permanentDeleteEnabled()) {
            throw new BadRequestException("Безвозвратное удаление отключено конфигурацией сервера");
        }
        if (!"PERMANENTLY_DELETE".equals(confirmation)) {
            throw new BadRequestException("Для удаления требуется заголовок X-Confirm-Delete: PERMANENTLY_DELETE");
        }
        TrainingApplication application = require(id);
        String name = displayName(application);
        applications.delete(application);
        audit.record("APPLICATION_PERMANENTLY_DELETED", "APPLICATION", id,
                "Безвозвратно удалена заявка " + name, Map.of());
    }

    @Transactional
    public BulkResult bulk(BulkRequest request) {
        validateBulkRequest(request);
        UserAccount actor = currentUser.requireEntity();
        int succeeded = 0;
        var failures = new ArrayList<BulkFailure>();
        for (UUID id : request.ids()) {
            TrainingApplication application = applications.findById(id).orElse(null);
            if (application == null) {
                failures.add(new BulkFailure(id, "Заявка не найдена"));
                continue;
            }
            try {
                applyBulk(application, request, actor);
                succeeded++;
            } catch (RuntimeException ex) {
                failures.add(new BulkFailure(id, ex.getMessage()));
            }
        }
        audit.record("APPLICATION_BULK_" + request.action().name(), "APPLICATION", null,
                "Выполнена массовая операция", Map.of("requested", request.ids().size(), "succeeded", succeeded));
        return new BulkResult(request.ids().size(), succeeded, failures);
    }

    TrainingApplication upsertFromImport(TrainingApplication existing, ApplicationRequest request, UserAccount actor) {
        if (existing == null) {
            TrainingApplication created = new TrainingApplication(UUID.randomUUID(),
                    normalizeRequired(request.participantName()), actor);
            apply(created, request, actor);
            return applications.save(created);
        }
        apply(existing, request, actor);
        return existing;
    }

    private void apply(TrainingApplication application, ApplicationRequest request, UserAccount actor) {
        application.setNumber(normalizeNullable(request.number()));
        application.setParticipantName(normalizeRequired(request.participantName()));
        application.setEmail(normalizeEmail(request.email()));
        application.setPhone(normalizeNullable(request.phone()));
        application.setDesiredStartDate(request.desiredStartDate());
        application.setCourse(resolveCourse(request.courseId()));
        application.setStatus(request.status());
        application.setRequestedHours(request.requestedHours());
        application.setPaid(request.paid());
        application.setTags(normalizeTags(request.tags()));
        application.setPriorityLevel(priorityCalculator.calculate(request.status(), request.requestedHours(), request.paid()));
        application.setUpdatedBy(actor);
    }

    private void applyBulk(TrainingApplication application, BulkRequest request, UserAccount actor) {
        switch (request.action()) {
            case ARCHIVE -> archiveInternal(application, actor);
            case RESTORE -> {
                application.setArchived(false);
                application.setArchivedAt(null);
                application.setArchivedBy(null);
                application.setUpdatedBy(actor);
            }
            case SET_STATUS -> {
                application.setStatus(request.status());
                application.setPriorityLevel(priorityCalculator.calculate(application.getStatus(),
                        application.getRequestedHours(), application.isPaid()));
                application.setUpdatedBy(actor);
            }
            case ADD_TAG -> {
                Set<String> tags = new LinkedHashSet<>(application.getTags());
                tags.add(normalizeTag(request.tag()));
                application.setTags(tags);
                application.setUpdatedBy(actor);
            }
            case REMOVE_TAG -> {
                Set<String> tags = new LinkedHashSet<>(application.getTags());
                tags.remove(normalizeTag(request.tag()));
                application.setTags(tags);
                application.setUpdatedBy(actor);
            }
        }
    }

    private static void validateBulkRequest(BulkRequest request) {
        if (request.action() == BulkAction.SET_STATUS && request.status() == null) {
            throw new BadRequestException("Для SET_STATUS требуется status");
        }
        if ((request.action() == BulkAction.ADD_TAG || request.action() == BulkAction.REMOVE_TAG)
                && (request.tag() == null || request.tag().isBlank())) {
            throw new BadRequestException("Для операции с тегом требуется tag");
        }
    }

    private static void archiveInternal(TrainingApplication application, UserAccount actor) {
        application.setArchived(true);
        application.setArchivedAt(Instant.now());
        application.setArchivedBy(actor);
        application.setUpdatedBy(actor);
    }

    private TrainingApplication require(UUID id) {
        return applications.findById(id).orElseThrow(() -> new NotFoundException("Заявка не найдена"));
    }

    private Course resolveCourse(UUID id) {
        if (id == null) return null;
        Course course = courses.findById(id).orElseThrow(() -> new BadRequestException("Учебная программа не найдена"));
        if (!course.isActive()) throw new BadRequestException("Нельзя выбрать неактивную учебную программу");
        return course;
    }

    private void validateNumber(String number, UUID currentId) {
        String normalized = normalizeNullable(number);
        if (normalized == null) return;
        boolean exists = currentId == null
                ? applications.existsByNumberIgnoreCase(normalized)
                : applications.existsByNumberIgnoreCaseAndIdNot(normalized, currentId);
        if (exists) throw new ConflictException("Номер заявки уже используется");
    }

    private static void verifyVersion(Long requested, long actual) {
        if (requested == null) throw new BadRequestException("Для изменения требуется поле version");
        if (requested != actual) throw new ConflictException("Заявка уже изменена. Обновите данные и повторите операцию");
    }

    private static Set<String> normalizeTags(Set<String> tags) {
        if (tags == null) return Set.of();
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String tag : tags) result.add(normalizeTag(tag));
        if (result.size() > 20) throw new BadRequestException("Допустимо не более 20 тегов");
        return result;
    }

    private static String normalizeTag(String value) {
        String normalized = normalizeRequired(value).toLowerCase(Locale.ROOT);
        if (normalized.length() > 50) throw new BadRequestException("Тег длиннее 50 символов");
        return normalized;
    }

    private static String normalizeEmail(String value) {
        String normalized = normalizeNullable(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }

    private static String normalizeRequired(String value) {
        if (value == null || value.trim().isEmpty()) throw new BadRequestException("Обязательное текстовое поле не заполнено");
        return value.trim().replaceAll("\\s+", " ");
    }

    private static String normalizeNullable(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim().replaceAll("\\s+", " ");
    }

    private static String displayName(TrainingApplication application) {
        return application.getNumber() == null
                ? application.getParticipantName()
                : application.getNumber() + " (" + application.getParticipantName() + ")";
    }
}
