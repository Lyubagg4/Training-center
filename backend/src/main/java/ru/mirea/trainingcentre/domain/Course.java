package ru.mirea.trainingcentre.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "course")
public class Course extends AuditedVersionedEntity {
    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "education_type", length = 32)
    private EducationType educationType;

    @Column(name = "duration_hours")
    private Integer durationHours;

    @Column(nullable = false)
    private boolean active = true;

    protected Course() {
    }

    public Course(UUID id, String code, String name, EducationType educationType, Integer durationHours) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.educationType = educationType;
        this.durationHours = durationHours;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public EducationType getEducationType() { return educationType; }
    public void setEducationType(EducationType educationType) { this.educationType = educationType; }
    public Integer getDurationHours() { return durationHours; }
    public void setDurationHours(Integer durationHours) { this.durationHours = durationHours; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
