package ru.mirea.trainingcentre.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.trainingcentre.config.AppProperties;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.Course;
import ru.mirea.trainingcentre.domain.TrainingApplication;
import ru.mirea.trainingcentre.domain.UserAccount;
import ru.mirea.trainingcentre.dto.ApplicationDtos.ApplicationRequest;
import ru.mirea.trainingcentre.dto.ApplicationDtos.ApplicationResponse;
import ru.mirea.trainingcentre.dto.ImportDtos.ImportMode;
import ru.mirea.trainingcentre.dto.ImportDtos.ImportPreview;
import ru.mirea.trainingcentre.dto.ImportDtos.ImportResult;
import ru.mirea.trainingcentre.dto.ImportDtos.RowIssue;
import ru.mirea.trainingcentre.error.BadRequestException;
import ru.mirea.trainingcentre.filter.ApplicationSpecifications;
import ru.mirea.trainingcentre.filter.SmartFilterParser;
import ru.mirea.trainingcentre.repository.ApplicationRepository;
import ru.mirea.trainingcentre.repository.CourseRepository;
import ru.mirea.trainingcentre.security.CurrentUserService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class CsvApplicationService {
    private static final String[] HEADERS = {
            "number", "participantName", "email", "phone",
            "desiredStartDate", "course", "status", "requestedHours", "paid", "tags"
    };

    private final ApplicationRepository applications;
    private final CourseRepository courses;
    private final ApplicationService applicationService;
    private final CurrentUserService currentUser;
    private final SmartFilterParser parser;
    private final ApplicationMapper mapper;
    private final Validator validator;
    private final AppProperties properties;
    private final AuditService audit;

    public CsvApplicationService(ApplicationRepository applications, CourseRepository courses,
                                 ApplicationService applicationService, CurrentUserService currentUser,
                                 SmartFilterParser parser, ApplicationMapper mapper, Validator validator,
                                 AppProperties properties, AuditService audit) {
        this.applications = applications;
        this.courses = courses;
        this.applicationService = applicationService;
        this.currentUser = currentUser;
        this.parser = parser;
        this.mapper = mapper;
        this.validator = validator;
        this.properties = properties;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public ImportPreview preview(MultipartFile file, ImportMode mode) {
        ParsedFile parsed = parse(file, mode == null ? ImportMode.CREATE_ONLY : mode);
        return new ImportPreview(parsed.totalRows(), parsed.rows().size(), parsed.issues().size(), parsed.issues());
    }

    @Transactional
    public ImportResult apply(MultipartFile file, ImportMode mode) {
        ImportMode effectiveMode = mode == null ? ImportMode.CREATE_ONLY : mode;
        ParsedFile parsed = parse(file, effectiveMode);
        UserAccount actor = currentUser.requireEntity();
        int created = 0;
        int updated = 0;
        int skipped = parsed.issues().size();
        List<RowIssue> runtimeIssues = new ArrayList<>(parsed.issues());

        for (ParsedRow row : parsed.rows()) {
            try {
                TrainingApplication existing = applications.findByNumberIgnoreCase(row.request().number()).orElse(null);
                if (existing != null && effectiveMode == ImportMode.CREATE_ONLY) {
                    runtimeIssues.add(new RowIssue(row.rowNumber(), "number", "Запись уже существует"));
                    skipped++;
                    continue;
                }
                applicationService.upsertFromImport(existing, row.request(), actor);
                if (existing == null) created++; else updated++;
            } catch (RuntimeException ex) {
                runtimeIssues.add(new RowIssue(row.rowNumber(), "row", safeMessage(ex)));
                skipped++;
            }
        }
        audit.record("APPLICATION_CSV_IMPORTED", "APPLICATION", null, "Импортирован CSV с заявками",
                Map.of("created", created, "updated", updated, "skipped", skipped, "mode", effectiveMode.name()));
        return new ImportResult(parsed.totalRows(), created, updated, skipped, List.copyOf(runtimeIssues));
    }

    @Transactional(readOnly = true)
    public void export(String query, OutputStream output) throws IOException {
        output.write("\ufeff".getBytes(StandardCharsets.UTF_8));
        try (Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder().setHeader(HEADERS).get())) {
            int page = 0;
            while (true) {
                var result = applications.findAll(ApplicationSpecifications.from(parser.parse(query)),
                        PageRequest.of(page, 500, Sort.by("participantName").ascending()));
                for (TrainingApplication application : result.getContent()) {
                    ApplicationResponse dto = mapper.toResponse(application);
                    printer.printRecord(
                            safeCell(dto.number()), safeCell(dto.participantName()), safeCell(dto.email()),
                            safeCell(dto.phone()), dto.desiredStartDate(), safeCell(dto.courseCode()),
                            dto.status(), dto.requestedHours(), dto.paid(),
                            safeCell(String.join("|", dto.tags())));
                }
                if (result.isLast()) break;
                page++;
            }
            printer.flush();
        }
        audit.record("APPLICATION_CSV_EXPORTED", "APPLICATION", null, "Экспортирована выборка заявок",
                Map.of("query", query == null ? "" : query));
    }

    private ParsedFile parse(MultipartFile file, ImportMode mode) {
        if (file == null || file.isEmpty()) throw new BadRequestException("Выберите непустой CSV-файл");
        List<ParsedRow> validRows = new ArrayList<>();
        List<RowIssue> issues = new ArrayList<>();
        Set<String> numbersInFile = new LinkedHashSet<>();
        int total = 0;

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();
        try (Reader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser csv = CSVParser.parse(reader, format)) {
            validateHeaders(csv.getHeaderMap());
            for (CSVRecord record : csv) {
                total++;
                long rowNumber = record.getRecordNumber() + 1;
                if (total > properties.importLimits().maxRows()) {
                    throw new BadRequestException("CSV содержит больше " + properties.importLimits().maxRows() + " строк");
                }
                try {
                    ParsedRow row = toRow(record, rowNumber);
                    Set<ConstraintViolation<ApplicationRequest>> violations = validator.validate(row.request());
                    if (!violations.isEmpty()) {
                        for (ConstraintViolation<ApplicationRequest> violation : violations) {
                            issues.add(new RowIssue(rowNumber, violation.getPropertyPath().toString(), violation.getMessage()));
                        }
                        continue;
                    }
                    String key = row.request().number().toLowerCase(Locale.ROOT);
                    if (!numbersInFile.add(key)) {
                        issues.add(new RowIssue(rowNumber, "number", "Дубликат number внутри файла"));
                        continue;
                    }
                    if (mode == ImportMode.CREATE_ONLY && applications.existsByNumberIgnoreCase(row.request().number())) {
                        issues.add(new RowIssue(rowNumber, "number", "Запись уже существует"));
                        continue;
                    }
                    validRows.add(row);
                } catch (RuntimeException ex) {
                    issues.add(new RowIssue(rowNumber, "row", safeMessage(ex)));
                }
            }
        } catch (IOException ex) {
            throw new BadRequestException("Не удалось прочитать CSV в UTF-8");
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Некорректная структура CSV: " + ex.getMessage());
        }
        return new ParsedFile(total, List.copyOf(validRows), List.copyOf(issues));
    }

    private ParsedRow toRow(CSVRecord record, long rowNumber) {
        String number = required(record, "number");
        String courseCode = nullable(record, "course");
        Course course = courseCode == null ? null : courses.findByCodeIgnoreCase(courseCode)
                .orElseThrow(() -> new BadRequestException("Учебная программа не найдена: " + courseCode));
        if (course != null && !course.isActive()) throw new BadRequestException("Программа неактивна: " + courseCode);

        ApplicationRequest request = new ApplicationRequest(
                number,
                required(record, "participantName"),
                nullable(record, "email"),
                nullable(record, "phone"),
                parseDate(nullable(record, "desiredStartDate")),
                course == null ? null : course.getId(),
                parseStatus(required(record, "status")),
                parseHours(nullable(record, "requestedHours")),
                parseBoolean(nullable(record, "paid")),
                parseTags(nullable(record, "tags")),
                null);
        return new ParsedRow(rowNumber, request);
    }

    private static void validateHeaders(Map<String, Integer> actual) {
        for (String header : HEADERS) {
            if (!actual.containsKey(header)) throw new BadRequestException("Отсутствует колонка: " + header);
        }
    }

    private static String required(CSVRecord record, String field) {
        String value = nullable(record, field);
        if (value == null) throw new BadRequestException("Не заполнено поле " + field);
        return value;
    }

    private static String nullable(CSVRecord record, String field) {
        String value = record.get(field);
        if (value == null) return null;
        value = value.replace("\ufeff", "").trim();
        return value.isEmpty() ? null : value;
    }

    private static LocalDate parseDate(String value) {
        if (value == null) return null;
        try { return LocalDate.parse(value); }
        catch (DateTimeParseException ex) { throw new BadRequestException("Дата должна иметь формат YYYY-MM-DD"); }
    }

    private static BigDecimal parseHours(String value) {
        if (value == null) return null;
        try { return new BigDecimal(value.replace(',', '.')); }
        catch (NumberFormatException ex) { throw new BadRequestException("Некорректный requestedHours"); }
    }

    private static boolean parseBoolean(String value) {
        if (value == null) return false;
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "1", "yes", "да" -> true;
            case "false", "0", "no", "нет" -> false;
            default -> throw new BadRequestException("paid принимает true/false или да/нет");
        };
    }

    private static ApplicationStatus parseStatus(String value) {
        String normalized = value.toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "new", "новая", "новый" -> ApplicationStatus.NEW;
            case "under_review", "на_рассмотрении", "рассмотрение" -> ApplicationStatus.UNDER_REVIEW;
            case "approved", "одобрена", "одобрен" -> ApplicationStatus.APPROVED;
            case "rejected", "отклонена", "отклонен" -> ApplicationStatus.REJECTED;
            case "cancelled", "canceled", "отменена", "отменен" -> ApplicationStatus.CANCELLED;
            default -> throw new BadRequestException("Неизвестный status: " + value);
        };
    }

    private static Set<String> parseTags(String value) {
        if (value == null) return Set.of();
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        Arrays.stream(value.split("\\|")).map(String::trim).filter(v -> !v.isEmpty())
                .map(v -> v.toLowerCase(Locale.ROOT)).forEach(tags::add);
        return tags;
    }

    private static String safeCell(Object value) {
        if (value == null) return "";
        String cell = String.valueOf(value);
        if (!cell.isEmpty() && "=+-@\t\r".indexOf(cell.charAt(0)) >= 0) return "'" + cell;
        return cell;
    }

    private static String safeMessage(RuntimeException ex) {
        String message = ex.getMessage();
        return message == null || message.isBlank() ? "Некорректная строка" : message;
    }

    private record ParsedRow(long rowNumber, ApplicationRequest request) { }
    private record ParsedFile(int totalRows, List<ParsedRow> rows, List<RowIssue> issues) { }
}
