package ru.mirea.trainingcentre.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.trainingcentre.domain.Course;
import ru.mirea.trainingcentre.domain.EducationType;
import ru.mirea.trainingcentre.dto.CourseDtos.CourseRequest;
import ru.mirea.trainingcentre.dto.CourseDtos.CourseResponse;
import ru.mirea.trainingcentre.error.BadRequestException;
import ru.mirea.trainingcentre.error.ConflictException;
import ru.mirea.trainingcentre.error.NotFoundException;
import ru.mirea.trainingcentre.repository.CourseRepository;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class CourseService {
    private final CourseRepository courses;
    private final AuditService audit;

    public CourseService(CourseRepository courses, AuditService audit) {
        this.courses = courses;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<CourseResponse> list(boolean activeOnly) {
        return (activeOnly ? courses.findByActiveTrueOrderByCodeAsc() : courses.findAllByOrderByCodeAsc())
                .stream().map(CourseService::toResponse).toList();
    }

    @Transactional
    public CourseResponse create(CourseRequest request) {
        String code = normalizeCode(request.code());
        if (courses.existsByCodeIgnoreCase(code)) throw new ConflictException("Учебная программа с таким кодом уже существует");
        Course course = new Course(UUID.randomUUID(), code, normalizeNullable(request.name()),
                request.educationType(), request.durationHours());
        if (request.active() != null) course.setActive(request.active());
        courses.save(course);
        audit.record("COURSE_CREATED", "COURSE", course.getId(), "Создана учебная программа " + code, Map.of());
        return toResponse(course);
    }

    @Transactional
    public CourseResponse update(UUID id, CourseRequest request) {
        Course course = require(id);
        if (request.version() == null || request.version() != course.getVersion())
            throw new ConflictException("Учебная программа уже изменена. Обновите список");
        String code = normalizeCode(request.code());
        courses.findByCodeIgnoreCase(code).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
            throw new ConflictException("Учебная программа с таким кодом уже существует");
        });
        course.setCode(code);
        course.setName(normalizeNullable(request.name()));
        course.setEducationType(request.educationType());
        course.setDurationHours(request.durationHours());
        if (request.active() != null) course.setActive(request.active());
        audit.record("COURSE_UPDATED", "COURSE", id, "Изменена учебная программа " + code, Map.of());
        return toResponse(course);
    }

    @Transactional
    public CourseResponse setActive(UUID id, boolean active, long version) {
        Course course = require(id);
        if (version != course.getVersion()) throw new ConflictException("Учебная программа уже изменена. Обновите список");
        course.setActive(active);
        audit.record(active ? "COURSE_ACTIVATED" : "COURSE_DEACTIVATED", "COURSE", id,
                (active ? "Активирована" : "Деактивирована") + " учебная программа " + course.getCode(), Map.of());
        return toResponse(course);
    }

    private Course require(UUID id) {
        return courses.findById(id).orElseThrow(() -> new NotFoundException("Учебная программа не найдена"));
    }

    private static CourseResponse toResponse(Course course) {
        return new CourseResponse(course.getId(), course.getCode(), course.getName(), course.getEducationType(),
                course.getDurationHours(), course.isActive(), course.getCreatedAt(), course.getUpdatedAt(),
                course.getVersion());
    }

    private static String normalizeCode(String value) {
        if (value == null || value.isBlank()) throw new BadRequestException("Код учебной программы обязателен");
        return value.trim().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    private static String normalizeNullable(String value) {
        return value == null || value.isBlank() ? null : value.trim().replaceAll("\\s+", " ");
    }
}
