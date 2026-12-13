package ru.mirea.trainingcentre.android.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import ru.mirea.trainingcentre.android.R;
import ru.mirea.trainingcentre.android.model.ApiModels;
import ru.mirea.trainingcentre.android.util.UiText;

/** RecyclerView adapter карточек заявок с безопасным множественным выбором. */
public final class ApplicationAdapter extends RecyclerView.Adapter<ApplicationAdapter.Holder> {
    private final List<ApiModels.Application> items = new ArrayList<>();
    private final Set<String> selectedIds = new HashSet<>();
    private final Consumer<ApiModels.Application> openApplication;
    private final Consumer<Set<String>> selectionChanged;
    private boolean selectionEnabled;

    public ApplicationAdapter(boolean selectionEnabled,
                              Consumer<ApiModels.Application> openApplication,
                              Consumer<Set<String>> selectionChanged) {
        this.selectionEnabled = selectionEnabled;
        this.openApplication = openApplication;
        this.selectionChanged = selectionChanged;
    }

    public void submit(List<ApiModels.Application> values) {
        items.clear();
        if (values != null) items.addAll(values);
        Set<String> currentIds = new HashSet<>();
        for (ApiModels.Application item : items) currentIds.add(item.id);
        selectedIds.retainAll(currentIds);
        notifyDataSetChanged();
        notifySelection();
    }

    public void setSelectionEnabled(boolean enabled) {
        selectionEnabled = enabled;
        if (!enabled) selectedIds.clear();
        notifyDataSetChanged();
        notifySelection();
    }

    public Set<String> selectedIds() {
        return Collections.unmodifiableSet(new HashSet<>(selectedIds));
    }

    public void clearSelection() {
        selectedIds.clear();
        notifyDataSetChanged();
        notifySelection();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_application, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        ApiModels.Application application = items.get(position);
        holder.name.setText(application.number == null || application.number.trim().isEmpty()
                ? application.participantName
                : application.participantName + " (" + application.number + ")");

        String meta = (application.courseCode == null ? "Без курса" : application.courseCode)
                + " · " + UiText.status(application.status)
                + " · " + UiText.hours(application.requestedHours) + " ч"
                + (application.paid ? " · платная" : "")
                + (application.archived ? " · архив" : "");
        holder.meta.setText(meta);
        holder.priority.setText("Приоритет: " + UiText.priority(application.priorityLevel));

        holder.selected.setVisibility(selectionEnabled ? View.VISIBLE : View.GONE);
        holder.selected.setOnCheckedChangeListener(null);
        holder.selected.setChecked(selectedIds.contains(application.id));
        holder.selected.setOnCheckedChangeListener((button, checked) -> {
            if (checked) selectedIds.add(application.id); else selectedIds.remove(application.id);
            notifySelection();
        });

        holder.itemView.setOnClickListener(v -> openApplication.accept(application));
        holder.itemView.setOnLongClickListener(v -> {
            if (!selectionEnabled) return false;
            holder.selected.setChecked(!holder.selected.isChecked());
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private void notifySelection() {
        selectionChanged.accept(selectedIds());
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final CheckBox selected;
        final TextView name;
        final TextView meta;
        final TextView priority;

        Holder(@NonNull View itemView) {
            super(itemView);
            selected = itemView.findViewById(R.id.selected);
            name = itemView.findViewById(R.id.name);
            meta = itemView.findViewById(R.id.meta);
            priority = itemView.findViewById(R.id.priority);
        }
    }
}
