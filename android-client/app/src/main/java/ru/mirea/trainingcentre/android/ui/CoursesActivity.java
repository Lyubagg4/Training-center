package ru.mirea.trainingcentre.android.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import ru.mirea.trainingcentre.android.R;
import ru.mirea.trainingcentre.android.model.ApiModels;
import ru.mirea.trainingcentre.android.ui.adapter.SimpleListAdapter;
import ru.mirea.trainingcentre.android.util.UiText;

/** Справочник учебных курсов. Изменение доступно только ADMIN. */
public final class CoursesActivity extends SecureActivity {
    private final List<ApiModels.Course> courses = new ArrayList<>();
    private SimpleListAdapter<ApiModels.Course> adapter;
    private EditText search;
    private View progress;
    private View add;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_simple_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Учебные курсы");
        toolbar.setNavigationOnClickListener(v -> finish());

        search = findViewById(R.id.search);
        progress = findViewById(R.id.progress);
        add = findViewById(R.id.add);
        findViewById(R.id.searchButton).setOnClickListener(v -> renderFilter());
        search.setHint("Код или название курса");

        adapter = new SimpleListAdapter<>(course -> {
            if (currentUser().isAdmin()) showCourseActions(course);
        });
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        add.setVisibility(currentUser().isAdmin() ? View.VISIBLE : View.GONE);
        add.setOnClickListener(v -> editCourse(null));
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null && api().session().hasAccessToken()) load();
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        enqueue(
                api().secureApi().courses(false),
                result -> {
                    progress.setVisibility(View.GONE);
                    courses.clear();
                    if (result != null) courses.addAll(result);
                    renderFilter();
                },
                failure -> {
                    progress.setVisibility(View.GONE);
                    errorDialog("Не удалось загрузить курсы", failure);
                }
        );
    }

    private void renderFilter() {
        String q = text(search).trim().toLowerCase(Locale.ROOT);
        List<SimpleListAdapter.Item<ApiModels.Course>> rows = courses.stream()
                .filter(course -> q.trim().isEmpty()
                        || safe(course.code).toLowerCase(Locale.ROOT).contains(q)
                        || safe(course.name).toLowerCase(Locale.ROOT).contains(q))
                .map(course -> new SimpleListAdapter.Item<>(
                        course.code,
                        (course.name == null ? "" : course.name + " · ")
                                + UiText.educationType(course.educationType)
                                + " · " + (course.durationHours == null ? "часы не указаны" : course.durationHours + " ч")
                                + " · " + (course.active ? "активен" : "отключён"),
                        course
                ))
                .collect(Collectors.toList());
        adapter.submit(rows);
    }

    /** Быстрые действия по выбранному курсу: редактирование или переключение активности. */
    private void showCourseActions(ApiModels.Course course) {
        String toggle = course.active ? "Отключить курс" : "Включить курс";
        new MaterialAlertDialogBuilder(this)
                .setTitle(course.code)
                .setItems(new String[]{"Изменить", toggle}, (dialog, which) -> {
                    if (which == 0) {
                        editCourse(course);
                    } else {
                        toggleActive(course);
                    }
                })
                .show();
    }

    /** Отдельный PATCH-endpoint включает и отключает курс без полного обновления. */
    private void toggleActive(ApiModels.Course course) {
        boolean next = !course.active;
        enqueue(
                api().secureApi().setCourseActive(course.id, next, course.version),
                saved -> {
                    message(next ? "Курс включён" : "Курс отключён");
                    load();
                },
                failure -> errorDialog("Не удалось изменить курс", failure)
        );
    }

    private void editCourse(@Nullable ApiModels.Course existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_course, null, false);
        EditText code = view.findViewById(R.id.courseCode);
        EditText name = view.findViewById(R.id.courseName);
        EditText duration = view.findViewById(R.id.courseDuration);
        Spinner educationType = view.findViewById(R.id.courseEducationType);
        CheckBox active = view.findViewById(R.id.courseActive);
        TextView error = view.findViewById(R.id.courseError);

        ApiModels.EducationType[] types = ApiModels.EducationType.values();
        String[] typeLabels = Arrays.stream(types).map(UiText::educationType).toArray(String[]::new);
        educationType.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, typeLabels));

        if (existing != null) {
            code.setText(existing.code);
            name.setText(existing.name);
            duration.setText(existing.durationHours == null ? "" : String.valueOf(existing.durationHours));
            active.setChecked(existing.active);
            int position = Arrays.asList(types).indexOf(existing.educationType);
            if (position >= 0) educationType.setSelection(position);
        } else {
            active.setChecked(true);
        }

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "Новый курс" : "Изменение курса")
                .setView(view)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String codeValue = text(code).trim();
                    if (codeValue.trim().isEmpty()) {
                        showError(error, "Введите код курса");
                        return;
                    }

                    Integer durationHours = null;
                    String durationValue = text(duration).trim();
                    if (!durationValue.trim().isEmpty()) {
                        try {
                            durationHours = Integer.parseInt(durationValue);
                            if (durationHours < 1 || durationHours > 2000) {
                                showError(error, "Длительность должна быть от 1 до 2000 часов");
                                return;
                            }
                        } catch (NumberFormatException ex) {
                            showError(error, "Некорректная длительность");
                            return;
                        }
                    }

                    ApiModels.CourseRequest request = new ApiModels.CourseRequest();
                    request.code = codeValue;
                    request.name = nullable(text(name));
                    request.educationType = types[educationType.getSelectedItemPosition()];
                    request.durationHours = durationHours;
                    request.active = active.isChecked();
                    request.version = existing == null ? null : existing.version;

                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    if (existing == null) {
                        enqueue(api().secureApi().createCourse(request), saved -> {
                            dialog.dismiss();
                            load();
                        }, failure -> {
                            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            showError(error, failure);
                        });
                    } else {
                        enqueue(api().secureApi().updateCourse(existing.id, request), saved -> {
                            dialog.dismiss();
                            load();
                        }, failure -> {
                            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            showError(error, failure);
                        });
                    }
                }));
        dialog.show();
    }

    private static void showError(TextView view, String text) {
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }

    private static String text(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }

    private static String nullable(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.trim().isEmpty() ? null : trimmed;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
