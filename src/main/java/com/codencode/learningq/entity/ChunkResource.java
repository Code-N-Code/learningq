package com.codencode.learningq.entity;

import java.net.URI;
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
@Table(name = "chunk_resources")
public class ChunkResource {

    private static final int MAX_URL_LENGTH = 2048;
    private static final int MAX_TEXT_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(nullable = false, updatable = false, length = 16)
    private UUID id;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "chunk_id", nullable = false, updatable = false, length = 16)
    private UUID chunkId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "resource_type", nullable = false, length = 16)
    private ChunkResourceType resourceType;

    @Column(nullable = false, length = MAX_TEXT_LENGTH)
    private String title;

    @Column(nullable = false, length = MAX_URL_LENGTH)
    private String url;

    @Column(name = "sequence_number", nullable = false, updatable = false)
    private int sequenceNumber;

    @Column(name = "start_seconds")
    private Integer startSeconds;

    @Column(name = "end_seconds")
    private Integer endSeconds;

    @Column(length = MAX_TEXT_LENGTH)
    private String credit;

    @Column(name = "license_text", length = MAX_TEXT_LENGTH)
    private String license;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant updatedAt;

    protected ChunkResource() {}

    public static ChunkResource create(UUID chunkId, ChunkResourceType type, String title, String url,
                                       int sequenceNumber, Integer startSeconds, Integer endSeconds,
                                       String credit, String license, Instant now) {
        ChunkResource resource = new ChunkResource();
        resource.chunkId = Objects.requireNonNull(chunkId, "chunkId is required");
        resource.resourceType = type;
        resource.title = title;
        resource.url = validatedUrl(url);
        resource.sequenceNumber = sequenceNumber;
        resource.startSeconds = startSeconds;
        resource.endSeconds = endSeconds;
        resource.credit = credit;
        resource.license = license;
        resource.validateDetails();
        resource.createdAt = Objects.requireNonNull(now, "now is required").truncatedTo(ChronoUnit.MICROS);
        resource.updatedAt = resource.createdAt;
        return resource;
    }

    public void validateForPublication() {
        validateDetails();
        validatedUrl(url);
    }

    public void correctUrl(String url, Instant now) {
        String validated = validatedUrl(url);
        if (!this.url.equals(validated)) {
            updatedAt = now.truncatedTo(ChronoUnit.MICROS);
            this.url = validated;
        }
    }

    private void validateDetails() {
        Objects.requireNonNull(resourceType, "resourceType is required");
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Resource title is required");
        }
        if (sequenceNumber < 1) {
            throw new IllegalArgumentException("Resource sequence number must be positive");
        }
        validateTextLength(title, "Resource title");
        validateTextLength(credit, "Resource credit");
        validateTextLength(license, "Resource license");
        validateVideoBounds(resourceType, startSeconds, endSeconds);
    }

    private static String validatedUrl(String value) {
        String invalidUrl = "Resource URL must be an absolute HTTPS URL with a host and no credentials";
        if (value == null) {
            throw new IllegalArgumentException(invalidUrl);
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(invalidUrl);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null
                || uri.getPort() == 0 || uri.getPort() > 65_535 || uri.getRawAuthority().endsWith(":")) {
            throw new IllegalArgumentException(invalidUrl);
        }
        String asciiUrl = "https" + uri.toASCIIString().substring(uri.getScheme().length());
        if (asciiUrl.length() > MAX_URL_LENGTH) {
            throw new IllegalArgumentException("Resource URL must contain at most 2048 characters when encoded");
        }
        return asciiUrl;
    }

    private static void validateVideoBounds(ChunkResourceType type, Integer start, Integer end) {
        if (start == null && end == null) {
            return;
        }
        if (type != ChunkResourceType.VIDEO || start == null || start < 0 || (end != null && end <= start)) {
            throw new IllegalArgumentException(
                    "Only videos may have time bounds. Start must be nonnegative and end must follow start.");
        }
    }

    private static void validateTextLength(String value, String field) {
        if (value != null && value.codePointCount(0, value.length()) > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException(field + " must contain at most 255 characters");
        }
    }

    public UUID getId() { return id; }
    public UUID getChunkId() { return chunkId; }
    public ChunkResourceType getResourceType() { return resourceType; }
    public String getTitle() { return title; }
    public String getUrl() { return url; }
    public int getSequenceNumber() { return sequenceNumber; }
    public Integer getStartSeconds() { return startSeconds; }
    public Integer getEndSeconds() { return endSeconds; }
    public String getCredit() { return credit; }
    public String getLicense() { return license; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
