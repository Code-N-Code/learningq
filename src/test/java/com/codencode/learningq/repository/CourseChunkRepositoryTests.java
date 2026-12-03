package com.codencode.learningq.repository;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import com.codencode.learningq.entity.Course;
import com.codencode.learningq.entity.CourseChunk;
import com.codencode.learningq.entity.CourseDifficulty;
import com.codencode.learningq.entity.CourseStatus;
import com.codencode.learningq.service.CourseChunkService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@Import(CourseChunkService.class)
class CourseChunkRepositoryTests {

    private static final Instant NOW = Instant.parse("2026-12-04T03:04:05.123456789Z");
    private static final Instant STORED_TIME = Instant.parse("2026-12-04T03:04:05.123456Z");
    private static final String INSTRUCTIONS = "## Practise GCD\n\nWork through the examples.";

    @Autowired
    CourseRepository courses;

    @Autowired
    CourseChunkRepository chunks;

    @Autowired
    CourseChunkService service;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void serviceReturnsDraftDefinitionsInSequenceOrderForTheRequestedCourse() {
        UUID courseId = saveCourse();
        UUID otherCourseId = saveCourse();
        CourseChunk later = chunks.saveAndFlush(newChunk(courseId, 4, 20));
        CourseChunk earlier = chunks.saveAndFlush(newChunk(courseId, 1, 10));
        chunks.saveAndFlush(newChunk(otherCourseId, 1, 15));
        entityManager.clear();

        List<CourseChunk> ordered = service.findOrderedDefinitions(courseId);

        assertEquals(List.of(earlier.getId(), later.getId()), ordered.stream().map(CourseChunk::getId).toList());
        CourseChunk reloaded = ordered.getFirst();
        assertEquals(courseId, reloaded.getCourseId());
        assertEquals(1, reloaded.getSequenceNumber());
        assertEquals("Understand GCD", reloaded.getTitle());
        assertEquals(INSTRUCTIONS, reloaded.getInstructionsMarkdown());
        assertEquals(10, reloaded.getEstimatedMinutes());
        assertEquals(CourseStatus.DRAFT, reloaded.getStatus());
        assertEquals(STORED_TIME, reloaded.getCreatedAt());
        assertEquals(STORED_TIME, reloaded.getUpdatedAt());
    }

    @Test
    void serviceDistinguishesAnEmptyCourseFromAMissingCourse() {
        assertTrue(service.findOrderedDefinitions(saveCourse()).isEmpty());
        assertThrows(NoSuchElementException.class, () -> service.findOrderedDefinitions(UUID.randomUUID()));
    }

    @Test
    void databaseRejectsDuplicatePositionsWithinACourse() {
        UUID courseId = saveCourse();
        chunks.saveAndFlush(newChunk(courseId, 1, 15));

        assertThrows(DataIntegrityViolationException.class, () -> chunks.saveAndFlush(newChunk(courseId, 1, 20)));
    }

    @Test
    void databaseRejectsChunksForMissingCourses() {
        assertThrows(DataIntegrityViolationException.class,
                () -> chunks.saveAndFlush(newChunk(UUID.randomUUID(), 1, 15)));
    }

    @Test
    void modelAndDatabaseEnforceValidDurationAndSequence() {
        UUID courseId = saveCourse();
        assertThrows(IllegalArgumentException.class, () -> newChunk(courseId, 0, 15));
        assertThrows(IllegalArgumentException.class, () -> newChunk(courseId, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> newChunk(courseId, 1, 121));

        UUID chunkId = chunks.saveAndFlush(newChunk(courseId, 1, 120)).getId();
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE course_chunks SET sequence_number = 0 WHERE id = UNHEX(REPLACE(?, '-', ''))",
                        chunkId.toString()));
        String updateDuration = "UPDATE course_chunks SET estimated_minutes = ? WHERE id = UNHEX(REPLACE(?, '-', ''))";
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(updateDuration, 0, chunkId.toString()));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(updateDuration, 121, chunkId.toString()));
    }

    private UUID saveCourse() {
        Course course = Course.create("repo-" + UUID.randomUUID(), "Number Theory", "Practise number theory.",
                CourseDifficulty.BEGINNER, NOW);
        return courses.saveAndFlush(course).getId();
    }

    private static CourseChunk newChunk(UUID courseId, int sequenceNumber, int estimatedMinutes) {
        return CourseChunk.create(courseId, sequenceNumber, "Understand GCD", INSTRUCTIONS, estimatedMinutes, NOW);
    }
}
