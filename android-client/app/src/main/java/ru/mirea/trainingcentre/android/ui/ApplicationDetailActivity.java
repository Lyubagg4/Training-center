package ru.mirea.trainingcentre.android.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

import ru.mirea.trainingcentre.android.R;
import ru.mirea.trainingcentre.android.model.ApiModels;
import ru.mirea.trainingcentre.android.ui.adapter.NoteAdapter;
import ru.mirea.trainingcentre.android.util.UiText;

/** Карточка заявки на обучение, архивирование и CRUD заметок менеджера. */
public final class ApplicationDetailActivity extends SecureActivity {
    public static final String EXTRA_APPLICATION_ID = "application_id";

    private String applicationId;
    private ApiModels.Application application;
    private TextView details;
    private View edit;
    private TextView archive;
    private View permanentDelete;
    private View addNote;
    private View notesSection;
    private NoteAdapter noteAdapter;

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (!requireSession()) return;
        setContentView(R.layout.activity_application_detail);

        applicationId = getIntent().getStringExtra(EXTRA_APPLICATION_ID);
        if (applicationId == null || applicationId.trim().isEmpty()) {
            message("Не указан идентификатор заявки");
            finish();
            return;
        }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        details = findViewById(R.id.details);
        edit = findViewById(R.id.edit);
        archive = findViewById(R.id.archive);
        permanentDelete = findViewById(R.id.permanentDelete);
        addNote = findViewById(R.id.addNote);
        notesSection = findViewById(R.id.notesSection);

        noteAdapter = new NoteAdapter(this::editNote);
        RecyclerView notes = findViewById(R.id.notes);
        notes.setLayoutManager(new LinearLayoutManager(this));
        notes.setAdapter(noteAdapter);

        edit.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        archive.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        addNote.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        notesSection.setVisibility(currentUser().canEdit() ? View.VISIBLE : View.GONE);
        permanentDelete.setVisibility(View.GONE);

        edit.setOnClickListener(v -> {
            Intent intent = new Intent(this, ApplicationEditActivity.class);
            intent.putExtra(ApplicationEditActivity.EXTRA_APPLICATION_ID, applicationId);
            startActivity(intent);
        });
        archive.setOnClickListener(v -> toggleArchive());
        permanentDelete.setOnClickListener(v -> permanentDelete());
        addNote.setOnClickListener(v -> editNote(null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (api().session().hasAccessToken()) loadApplication();
    }

    private void loadApplication() {
        enqueue(
                api().secureApi().application(applicationId),
                result -> {
                    application = result;
                    if (application == null) {
                        errorDialog("Заявка", "Карточка не найдена");
                        return;
                    }
                    renderApplication();
                    if (currentUser().canEdit()) loadNotes();
                },
                failure -> errorDialog("Не удалось загрузить карточку", failure)
        );
    }

    private void renderApplication() {
        StringBuilder text = new StringBuilder();
        text.append(application.participantName == null ? "—" : application.participantName);
        if (application.number != null && !application.number.trim().isEmpty()) {
            text.append(" (заявка ").append(application.number).append(')');
        }
        text.append("\n\n");
        append(text, "Курс", application.courseCode == null ? "Без курса" : application.courseCode);
        append(text, "Статус", UiText.status(application.status));
        append(text, "Запрошенные часы", UiText.hours(application.requestedHours));
        append(text, "Платная", UiText.yesNo(application.paid));
        append(text, "Приоритет", UiText.priority(application.priorityLevel));
        append(text, "Email", application.email);
        append(text, "Телефон", application.phone);
        append(text, "Желаемая дата начала", application.desiredStartDate);
        append(text, "Теги", application.tags == null || application.tags.isEmpty()
                ? "—" : String.join(", ", application.tags));
        append(text, "Архив", UiText.yesNo(application.archived));
        append(text, "Обновлено", application.updatedAt);
        details.setText(text.toString());

        archive.setText(application.archived ? "Восстановить" : "В архив");
        permanentDelete.setVisibility(currentUser().isAdmin() && application.archived ? View.VISIBLE : View.GONE);
    }

    private void toggleArchive() {
        if (application == null) return;
        String title = application.archived ? "Восстановить заявку?" : "Переместить заявку в архив?";
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage("Операция будет записана в журнал аудита.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton(application.archived ? "Восстановить" : "В архив", (d, w) -> {
                    if (application.archived) {
                        enqueue(api().secureApi().restoreApplication(applicationId), value -> {
                            application = value;
                            renderApplication();
                            message("Заявка восстановлена");
                        }, failure -> errorDialog("Операция не выполнена", failure));
                    } else {
                        enqueue(api().secureApi().archiveApplication(applicationId), value -> {
                            application = value;
                            renderApplication();
                            message("Заявка перемещена в архив");
                        }, failure -> errorDialog("Операция не выполнена", failure));
                    }
                })
                .show();
    }

    private void permanentDelete() {
        if (!currentUser().isAdmin() || application == null || !application.archived) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удалить навсегда?")
                .setMessage("Это необратимая административная операция. Используйте её только для ошибочно созданных данных.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> enqueue(
                        api().secureApi().permanentDeleteApplication(applicationId),
                        unused -> {
                            message("Заявка удалена");
                            finish();
                        },
                        failure -> errorDialog("Удаление не выполнено", failure)
                ))
                .show();
    }

    private void loadNotes() {
        enqueue(
                api().secureApi().notes(applicationId),
                notes -> noteAdapter.submit(notes),
                failure -> errorDialog("Не удалось загрузить заметки", failure)
        );
    }

    /** Один диалог обслуживает создание, изменение и удаление заметки. */
    private void editNote(@Nullable ApiModels.Note note) {
        View view = getLayoutInflater().inflate(R.layout.dialog_note, null, false);
        EditText body = view.findViewById(R.id.noteBody);
        CheckBox pinned = view.findViewById(R.id.notePinned);
        TextView error = view.findViewById(R.id.noteError);

        if (note != null) {
            body.setText(note.body);
            pinned.setChecked(note.pinned);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(note == null ? "Новая заметка" : "Изменение заметки")
                .setView(view)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null);

        if (note != null) {
            builder.setNeutralButton("Удалить", null);
        }

        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String text = body.getText() == null ? "" : body.getText().toString().trim();
                if (text.trim().isEmpty()) {
                    error.setText("Введите текст заметки");
                    error.setVisibility(View.VISIBLE);
                    return;
                }

                ApiModels.NoteRequest request = new ApiModels.NoteRequest(
                        text,
                        pinned.isChecked(),
                        note == null ? null : note.version
                );

                if (note == null) {
                    enqueue(api().secureApi().createNote(applicationId, request), saved -> {
                        dialog.dismiss();
                        loadNotes();
                    }, failure -> showError(error, failure));
                } else {
                    enqueue(api().secureApi().updateNote(applicationId, note.id, request), saved -> {
                        dialog.dismiss();
                        loadNotes();
                    }, failure -> showError(error, failure));
                }
            });

            if (note != null) {
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("Удалить заметку?")
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Удалить", (d, w) -> enqueue(
                                        api().secureApi().deleteNote(applicationId, note.id),
                                        unused -> {
                                            dialog.dismiss();
                                            loadNotes();
                                        },
                                        failure -> showError(error, failure)
                                ))
                                .show());
            }
        });
        dialog.show();
    }

    private static void append(StringBuilder out, String label, @Nullable String value) {
        out.append(label).append(": ").append(value == null || value.trim().isEmpty() ? "—" : value).append('\n');
    }

    private static void showError(TextView view, String text) {
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }
}
