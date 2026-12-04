package com.codencode.learningq.entity;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "courses")
public class Course {

    private static final int MAX_SLUG_LENGTH = 160;
    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_DESCRIPTION_BYTES = 65_535;
    private static final Pattern SLUG_PATTERN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(nullable = false, updatable = false, length = 16)
    private UUID id;

    @Column(nullable = false, updatable = false, length = MAX_SLUG_LENGTH, unique = true)
    private String slug;

    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    private CourseDifficulty difficulty;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    private CourseStatus status;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant updatedAt;

    protected Course() {}

    public static Course create(String slug, String title, String description, CourseDifficulty difficulty,
                                Instant now) {
        Course course = new Course();
        course.slug = slug;
        course.title = title;
        course.description = description;
        course.difficulty = difficulty;
        course.validateForPublication();
        course.status = CourseStatus.DRAFT;
        course.createdAt = Objects.requireNonNull(now, "now is required").truncatedTo(ChronoUnit.MICROS);
        course.updatedAt = course.createdAt;
        return course;
    }

    public void validateForPublication() {
        if (slug == null || slug.length() > MAX_SLUG_LENGTH || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new IllegalArgumentException("Course slug must be 1 to 160 lowercase ASCII letters or digits separated by single hyphens");
        }
        validateText(title, description);
        Objects.requireNonNull(difficulty, "difficulty is required");
    }

    public void markPublished(Instant now) {
        changeStatus(CourseStatus.DRAFT, CourseStatus.PUBLISHED, now);
    }

    public void markArchived(Instant now) {
        changeStatus(CourseStatus.PUBLISHED, CourseStatus.ARCHIVED, now);
    }

    public void correctText(String title, String description, Instant now) {
        validateText(title, description);
        if (!this.title.equals(title) || !this.description.equals(description)) {
            updatedAt = now.truncatedTo(ChronoUnit.MICROS);
            this.title = title;
            this.description = description;
        }
    }

    private void changeStatus(CourseStatus expected, CourseStatus next, Instant now) {
        if (status != expected) {
            throw new IllegalStateException("Cannot change course status from " + status + " to " + next);
        }
        updatedAt = now.truncatedTo(ChronoUnit.MICROS);
        status = next;
    }

    private static void validateText(String title, String description) {
        if (title == null || title.isBlank() || title.codePointCount(0, title.length()) > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Course title must contain 1 to 255 characters");
        }
        if (description == null || description.isBlank()
                || description.getBytes(StandardCharsets.UTF_8).length > MAX_DESCRIPTION_BYTES) {
            throw new IllegalArgumentException("Course description is required and must fit in 65,535 UTF-8 bytes");
        }
    }

    public UUID getId() { return id; }
    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public CourseDifficulty getDifficulty() { return difficulty; }
    public CourseStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
