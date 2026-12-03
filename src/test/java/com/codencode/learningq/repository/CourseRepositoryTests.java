package com.codencode.learningq.repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;

import com.codencode.learningq.entity.Course;
import com.codencode.learningq.entity.CourseDifficulty;
import com.codencode.learningq.entity.CourseStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
class CourseRepositoryTests {

    private static final Instant NOW = Instant.parse("2026-12-04T03:04:05.123456789Z");
    private static final Instant STORED_TIME = Instant.parse("2026-12-04T03:04:05.123456Z");

    @Autowired
    CourseRepository repository;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void draftRoundTripsWithBinaryUuidAndUtcMicrosecondTimestamps() {
        Course course = repository.saveAndFlush(newCourse(uniqueSlug()));
        UUID id = course.getId();
        assertNotNull(id);
        entityManager.clear();

        String slug = course.getSlug();
        Course reloaded = repository.findBySlug(slug).orElseThrow();
        assertEquals(id, reloaded.getId());
        assertEquals("Number Theory", reloaded.getTitle());
        assertEquals("Work through examples of Euclid’s algorithm.", reloaded.getDescription());
        assertEquals(CourseDifficulty.BEGINNER, reloaded.getDifficulty());
        assertEquals(CourseStatus.DRAFT, reloaded.getStatus());
        assertEquals(STORED_TIME, reloaded.getCreatedAt());
        assertEquals(STORED_TIME, reloaded.getUpdatedAt());

        assertEquals(id.toString().replace("-", "").toUpperCase(Locale.ROOT),
                jdbc.queryForObject("SELECT HEX(id) FROM courses WHERE slug = ?", String.class, slug));
        LocalDateTime utc = LocalDateTime.ofInstant(STORED_TIME, ZoneOffset.UTC);
        jdbc.queryForObject("SELECT created_at, updated_at FROM courses WHERE slug = ?", (row, rowNumber) -> {
            assertEquals(utc, row.getObject("created_at", LocalDateTime.class));
            assertEquals(utc, row.getObject("updated_at", LocalDateTime.class));
            return null;
        }, slug);
    }

    @Test
    void databaseRejectsDuplicateSlugs() {
        String slug = uniqueSlug();
        repository.saveAndFlush(newCourse(slug));

        assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(newCourse(slug)));
    }

    @Test
    void databaseRejectsInvalidStatusEvenWhenWritesBypassJpa() {
        String slug = uniqueSlug();
        repository.saveAndFlush(newCourse(slug));

        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE courses SET status = ? WHERE slug = ?", "DRAFT ", slug));
    }

    @Test
    void slugFormatIsEnforcedByTheModelAndTheDatabase() {
        assertThrows(IllegalArgumentException.class, () -> newCourse("Number--Theory"));

        String slug = uniqueSlug();
        repository.saveAndFlush(newCourse(slug));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE courses SET slug = ? WHERE slug = ?", "Number--Theory", slug));
    }

    private static Course newCourse(String slug) {
        return Course.create(slug, "Number Theory", "Work through examples of Euclid’s algorithm.",
                CourseDifficulty.BEGINNER, NOW);
    }

    private static String uniqueSlug() {
        return "repo-" + UUID.randomUUID();
    }
}
