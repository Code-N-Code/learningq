package com.codencode.learningq.entity;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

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
@Table(name = "course_chunks")
public class CourseChunk {

    private static final int MAX_TITLE_LENGTH = 255;
    private static final int MAX_ESTIMATED_MINUTES = 120;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(nullable = false, updatable = false, length = 16)
    private UUID id;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "course_id", nullable = false, updatable = false, length = 16)
    private UUID courseId;

    @Column(name = "sequence_number", nullable = false, updatable = false)
    private int sequenceNumber;

    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Column(name = "instructions_markdown", nullable = false, columnDefinition = "LONGTEXT")
    private String instructionsMarkdown;

    @Column(name = "estimated_minutes", nullable = false)
    private int estimatedMinutes;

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

    protected CourseChunk() {}

    public static CourseChunk create(UUID courseId, int sequenceNumber, String title, String instructionsMarkdown,
                                     int estimatedMinutes, Instant now) {
        CourseChunk chunk = new CourseChunk();
        chunk.courseId = Objects.requireNonNull(courseId, "courseId is required");
        chunk.sequenceNumber = sequenceNumber;
        chunk.title = title;
        chunk.instructionsMarkdown = instructionsMarkdown;
        chunk.estimatedMinutes = estimatedMinutes;
        chunk.validateForPublication();
        chunk.status = CourseStatus.DRAFT;
        chunk.createdAt = Objects.requireNonNull(now, "now is required").truncatedTo(ChronoUnit.MICROS);
        chunk.updatedAt = chunk.createdAt;
        return chunk;
    }

    public void validateForPublication() {
        if (sequenceNumber < 1) {
            throw new IllegalArgumentException("Chunk sequence number must be positive");
        }
        validateText(title, instructionsMarkdown);
        if (estimatedMinutes < 1 || estimatedMinutes > MAX_ESTIMATED_MINUTES) {
            throw new IllegalArgumentException("Chunk estimate must be between 1 and 120 minutes");
        }
    }

    public void markPublished(Instant now) {
        if (status != CourseStatus.DRAFT) {
            throw new IllegalStateException("Only draft chunks can be published");
        }
        updatedAt = now.truncatedTo(ChronoUnit.MICROS);
        status = CourseStatus.PUBLISHED;
    }

    public void correctText(String title, String instructionsMarkdown, Instant now) {
        validateText(title, instructionsMarkdown);
        if (!this.title.equals(title) || !this.instructionsMarkdown.equals(instructionsMarkdown)) {
            updatedAt = now.truncatedTo(ChronoUnit.MICROS);
            this.title = title;
            this.instructionsMarkdown = instructionsMarkdown;
        }
    }

    private static void validateText(String title, String instructionsMarkdown) {
        if (title == null || title.isBlank() || title.codePointCount(0, title.length()) > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Chunk title must contain 1 to 255 characters");
        }
        if (instructionsMarkdown == null || instructionsMarkdown.isBlank()) {
            throw new IllegalArgumentException("Chunk instructions are required");
        }
    }

    public UUID getId() { return id; }
    public UUID getCourseId() { return courseId; }
    public int getSequenceNumber() { return sequenceNumber; }
    public String getTitle() { return title; }
    public String getInstructionsMarkdown() { return instructionsMarkdown; }
    public int getEstimatedMinutes() { return estimatedMinutes; }
    public CourseStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
