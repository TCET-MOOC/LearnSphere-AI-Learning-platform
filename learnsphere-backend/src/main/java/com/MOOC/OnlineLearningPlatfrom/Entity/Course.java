package com.MOOC.OnlineLearningPlatfrom.Entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@EntityListeners(com.MOOC.OnlineLearningPlatfrom.Service.PublicReadInvalidationListener.class)
@Table(name = "courses")
@Data
@NoArgsConstructor
public class Course {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @JsonProperty("courseId")
    public Long getCourseId() {
        return id;
    }

    public void setCourseId(Long courseId) {
        this.id = courseId;
    }

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    private UserAccount teacher;

    public UserAccount getCreator() {
        return teacher;
    }

    public void setCreator(UserAccount creator) {
        this.teacher = creator;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(name = "department")
    private String departmentLabel;

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
        if (department != null && department.getName() != null) {
            this.departmentLabel = department.getName();
        }
    }

    public void setDepartment(String departmentName) {
        this.departmentLabel = departmentName;
    }

    public String getDepartmentLabel() {
        if (departmentLabel != null) {
            return departmentLabel;
        }
        return department != null ? department.getName() : null;
    }

    public void setDepartmentLabel(String departmentLabel) {
        this.departmentLabel = departmentLabel;
    }

    @JsonProperty("departmentId")
    public Long getDepartmentId() {
        return department != null ? department.getDepartmentId() : null;
    }

    @JsonProperty("departmentId")
    public void setDepartmentId(Long departmentId) {
        if (departmentId != null) {
            Department d = new Department();
            d.setDepartmentId(departmentId);
            this.department = d;
        } else {
            this.department = null;
        }
    }

    @com.fasterxml.jackson.annotation.JsonSetter("department")
    public void setDepartmentFromJson(com.fasterxml.jackson.databind.JsonNode node) {
        if (node == null || node.isNull()) {
            this.department = null;
            this.departmentLabel = null;
        } else if (node.isTextual()) {
            this.departmentLabel = node.asText();
        } else if (node.isObject()) {
            if (node.has("departmentId") && !node.get("departmentId").isNull()) {
                setDepartmentId(node.get("departmentId").asLong());
            }
            if (node.has("name") && !node.get("name").isNull()) {
                this.departmentLabel = node.get("name").asText();
            }
        }
    }

    private String thumbnail;

    public String getImageUrl() {
        return thumbnail;
    }

    public void setImageUrl(String imageUrl) {
        this.thumbnail = imageUrl;
    }

    @Enumerated(EnumType.STRING)
    private Status status;

    public Boolean getIsPublished() {
        return status == Status.LIVE;
    }

    public void setIsPublished(Boolean isPublished) {
        if (Boolean.TRUE.equals(isPublished)) {
            this.status = Status.LIVE;
        } else if (Boolean.FALSE.equals(isPublished)) {
            if (this.status == Status.LIVE) {
                this.status = Status.DRAFT;
            }
        }
    }

    private BigDecimal price = BigDecimal.ZERO;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // --- W8-10 (M-16; A-29): optional overview fields; empty sections are hidden, never invented. ---

    @Column(length = 160)
    private String subtitle;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Level level;

    /** BCP-47 tag; defaults to "en". */
    @Column(length = 35, nullable = false)
    private String language;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "learning_outcomes", columnDefinition = "jsonb", nullable = false)
    private List<String> learningOutcomes;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "requirements", columnDefinition = "jsonb", nullable = false)
    private List<String> requirements;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "target_audience", columnDefinition = "jsonb", nullable = false)
    private List<String> targetAudience;

    /** A VIDEO of this course playable without enrolment (W8-13). */
    @Column(name = "preview_content_id")
    private Long previewContentId;

    /** True when a request body carried {@code previewContentId} (even as null, which clears it). */
    @Transient
    @JsonIgnore
    private boolean previewContentIdProvided;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @JsonProperty("previewContentId")
    public void setPreviewContentId(Long previewContentId) {
        this.previewContentId = previewContentId;
        this.previewContentIdProvided = true;
    }

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    @JsonIgnore
    private List<Module> modules = new ArrayList<>();

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Feedback> feedback = new ArrayList<>();

    @OneToMany(mappedBy = "course", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<DiscussionThread> threads = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) this.updatedAt = this.createdAt;
        if (this.language == null || this.language.isBlank()) this.language = "en";
        if (this.learningOutcomes == null) this.learningOutcomes = new ArrayList<>();
        if (this.requirements == null) this.requirements = new ArrayList<>();
        if (this.targetAudience == null) this.targetAudience = new ArrayList<>();
        if (this.status == null) {
            this.status = Status.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public enum Status {
        DRAFT, PENDING, LIVE, ARCHIVED
    }

    /** W8-10: fixed enum, no transitions (A-29). */
    public enum Level {
        BEGINNER, INTERMEDIATE, ADVANCED, ALL_LEVELS
    }
}

