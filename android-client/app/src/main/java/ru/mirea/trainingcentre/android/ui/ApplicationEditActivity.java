package ru.mirea.trainingcentre.android.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

import ru.mirea.trainingcentre.android.R;
import ru.mirea.trainingcentre.android.model.ApiModels;
import ru.mirea.trainingcentre.android.util.PhoneFormatter;
import ru.mirea.trainingcentre.android.util.PhoneMask;
import ru.mirea.trainingcentre.android.util.UiText;

/** Создание и редактирование заявки на обучение. */
public final class ApplicationEditActivity extends SecureActivity {
    public static final String EXTRA_APPLICATION_ID = "application_id";

    private EditText number;
    private EditText participantName;
    private EditText email;
    private EditText phone;
    private EditText desiredStartDate;
    private EditText requestedHours;
    private EditText tags;
    private Spinner course;
    private Spinner status;
    private CheckBox paid;
    private ProgressBar progress;
    private View save;

    private final List<ApiModels.Course> courses = new ArrayList<>();
    private ApiModels.Application application;
    private String applicationId;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        if (!currentUser().canEdit()) {
            message("Недостаточно прав для изменения заявок");
            finish();
            return;
        }
        setContentView(R.layout.activity_application_edit);

        applicationId = getIntent().getStringExtra(EXTRA_APPLICATION_ID);
        bindViews();
        configureControls();
        loadCourses();
    }

    private void bindViews() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(applicationId == null ? "Новая заявка" : "Изменение заявки");

        number = findViewById(R.id.number);
        participantName = findViewById(R.id.participantName);
        email = findViewById(R.id.email);
        phone = findViewById(R.id.phone);
        desiredStartDate = findViewById(R.id.desiredStartDate);
        course = findViewById(R.id.course);
        status = findViewById(R.id.status);
        requestedHours = findViewById(R.id.requestedHours);
        paid = findViewById(R.id.paid);
        tags = findViewById(R.id.tags);
        save = findViewById(R.id.save);
        progress = findViewById(R.id.progress);
    }

    private void configureControls() {
        PhoneMask.attach(phone);
        phone.setHint("+7-999-999-99-99");
        desiredStartDate.setHint("YYYY-MM-DD");
        requestedHours.setHint("Часы 1–999");

        ApiModels.ApplicationStatus[] statuses = ApiModels.ApplicationStatus.values();
        String[] statusLabels = Arrays.stream(statuses).map(UiText::status).toArray(String[]::new);
        status.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, statusLabels));

        save.setOnClickListener(v -> save());
    }

    private void loadCourses() {
        setLoading(true);
        enqueue(
                api().secureApi().courses(false),
                result -> {
                    courses.clear();
                    if (result != null) courses.addAll(result);
                    List<String> labels = new ArrayList<>();
                    labels.add("Без курса");
                    for (ApiModels.Course item : courses) labels.add(UiText.course(item));
                    course.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));

                    if (applicationId == null) {
                        setLoading(false);
                    } else {
                        loadApplication();
                    }
                },
                failure -> {
                    setLoading(false);
                    errorDialog("Не удалось загрузить справочник курсов", failure);
                }
        );
    }

    private void loadApplication() {
        enqueue(
                api().secureApi().application(applicationId),
                result -> {
                    setLoading(false);
                    if (result == null) {
                        errorDialog("Заявка", "Карточка не найдена");
                        return;
                    }
                    application = result;
                    populate(result);
                },
                failure -> {
                    setLoading(false);
                    errorDialog("Не удалось загрузить карточку", failure);
                }
        );
    }

    private void populate(ApiModels.Application value) {
        number.setText(value.number);
        participantName.setText(value.participantName);
        email.setText(value.email);
        phone.setText(value.phone == null || value.phone.trim().isEmpty() ? "" : PhoneFormatter.format(value.phone));
        desiredStartDate.setText(value.desiredStartDate);
        requestedHours.setText(value.requestedHours == null ? "" : UiText.hours(value.requestedHours));
        paid.setChecked(value.paid);
        tags.setText(value.tags == null ? "" : TextUtils.join(", ", value.tags));

        int statusPosition = Arrays.asList(ApiModels.ApplicationStatus.values()).indexOf(value.status);
        if (statusPosition >= 0) status.setSelection(statusPosition);

        if (value.courseId != null) {
            for (int i = 0; i < courses.size(); i++) {
                if (value.courseId.equals(courses.get(i).id)) {
                    course.setSelection(i + 1);
                    break;
                }
            }
        }
    }

    private void save() {
        ApiModels.ApplicationRequest request = buildRequest();
        if (request == null) return;

        setLoading(true);
        if (applicationId == null) {
            enqueue(
                    api().secureApi().createApplication(request),
                    saved -> {
                        setLoading(false);
                        message("Заявка создана");
                        finish();
                    },
                    failure -> {
                        setLoading(false);
                        errorDialog("Не удалось сохранить заявку", failure);
                    }
            );
        } else {
            enqueue(
                    api().secureApi().updateApplication(applicationId, request),
                    saved -> {
                        setLoading(false);
                        message("Заявка обновлена");
                        finish();
                    },
                    failure -> {
                        setLoading(false);
                        errorDialog("Не удалось сохранить заявку", failure);
                    }
            );
        }
    }

    @Nullable
    private ApiModels.ApplicationRequest buildRequest() {
        String numberValue = value(number).trim();
        String name = value(participantName).trim();
        String emailValue = value(email).trim();
        String phoneValue = value(phone).trim();
        String startDate = value(desiredStartDate).trim();
        String hoursText = value(requestedHours).trim().replace(',', '.');

        if (name.trim().isEmpty()) {
            participantName.setError("Введите имя участника");
            participantName.requestFocus();
            return null;
        }
        if (!emailValue.trim().isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(emailValue).matches()) {
            email.setError("Некорректный email");
            email.requestFocus();
            return null;
        }
        if (!phoneValue.trim().isEmpty() && !PhoneFormatter.isComplete(phoneValue)) {
            phone.setError("Формат: +7-999-999-99-99");
            phone.requestFocus();
            return null;
        }
        if (!startDate.trim().isEmpty()) {
            try {
                LocalDate date = LocalDate.parse(startDate);
                // Серверная валидация требует будущую или сегодняшнюю дату начала обучения.
                if (date.isBefore(LocalDate.now())) {
                    desiredStartDate.setError("Дата начала не может быть в прошлом");
                    desiredStartDate.requestFocus();
                    return null;
                }
            } catch (DateTimeParseException ex) {
                desiredStartDate.setError("Формат даты: YYYY-MM-DD");
                desiredStartDate.requestFocus();
                return null;
            }
        }

        BigDecimal hours;
        if (hoursText.trim().isEmpty()) {
            requestedHours.setError("Укажите запрошенные часы");
            requestedHours.requestFocus();
            return null;
        }
        try {
            hours = new BigDecimal(hoursText);
            if (hours.compareTo(BigDecimal.ONE) < 0 || hours.compareTo(new BigDecimal("999")) > 0) {
                requestedHours.setError("Допустимо от 1 до 999");
                requestedHours.requestFocus();
                return null;
            }
        } catch (NumberFormatException ex) {
            requestedHours.setError("Введите число от 1 до 999");
            requestedHours.requestFocus();
            return null;
        }

        LinkedHashSet<String> parsedTags = parseTags(value(tags));
        if (parsedTags.size() > 20) {
            tags.setError("Не больше 20 тегов");
            tags.requestFocus();
            return null;
        }

        ApiModels.ApplicationRequest request = new ApiModels.ApplicationRequest();
        request.number = nullable(numberValue);
        request.participantName = name;
        request.email = nullable(emailValue);
        request.phone = nullable(phoneValue);
        request.desiredStartDate = nullable(startDate);
        request.courseId = course.getSelectedItemPosition() <= 0
                ? null
                : courses.get(course.getSelectedItemPosition() - 1).id;
        request.status = ApiModels.ApplicationStatus.values()[status.getSelectedItemPosition()];
        request.requestedHours = hours;
        request.paid = paid.isChecked();
        request.tags = parsedTags;
        // При изменении передаётся актуальная version для оптимистичной блокировки.
        request.version = application == null ? null : application.version;
        return request;
    }

    private static LinkedHashSet<String> parseTags(String raw) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (!value.trim().isEmpty()) result.add(value);
        }
        return result;
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        save.setEnabled(!loading);
    }

    private static String nullable(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.trim().isEmpty() ? null : trimmed;
    }

    private static String value(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }
}
