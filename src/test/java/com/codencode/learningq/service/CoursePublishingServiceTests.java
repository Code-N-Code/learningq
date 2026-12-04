package com.codencode.learningq.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.codencode.learningq.config.ClockConfig;
import com.codencode.learningq.entity.ChunkResource;
import com.codencode.learningq.entity.ChunkResourceType;
import com.codencode.learningq.entity.Course;
import com.codencode.learningq.entity.CourseChunk;
import com.codencode.learningq.entity.CourseDifficulty;
import com.codencode.learningq.entity.CourseStatus;
import com.codencode.learningq.repository.ChunkResourceRepository;
import com.codencode.learningq.repository.CourseChunkRepository;
import com.codencode.learningq.repository.CourseRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@Import({CoursePublishingService.class, PublishedContentService.class, ClockConfig.class})
class CoursePublishingServiceTests {

    private static final Instant CREATED_AT = Instant.parse("2026-12-04T03:04:05.123456Z");
    private static final String RESOURCE_URL = "https://example.com/notes/gcd";

    @Autowired
    CourseRepository courses;

    @Autowired
    CourseChunkRepository chunks;

    @Autowired
    ChunkResourceRepository resources;

    @Autowired
    CoursePublishingService publishing;

    @Autowired
    PublishedContentService published;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void publishingExposesTheReviewedCourseAndChunksAndCanBeRetried() {
        Course course = saveCourse();
        CourseChunk first = saveChunk(course, 1);
        CourseChunk second = saveChunk(course, 2);
        ChunkResource resource = saveResource(first);

        assertTrue(published.findCourse(course.getSlug()).isEmpty());
        assertTrue(published.findChunk(course.getSlug(), first.getId()).isEmpty());

        publishing.publish(course.getId());
        flushAndClear();
        Course publishedCourse = published.findCourse(course.getSlug()).orElseThrow();
        assertEquals(course.getId(), publishedCourse.getId());
        assertEquals(CourseStatus.PUBLISHED, publishedCourse.getStatus());
        var detail = published.findChunk(course.getSlug(), first.getId()).orElseThrow();
        assertEquals(CourseStatus.PUBLISHED, detail.chunk().getStatus());
        assertEquals(List.of(resource.getId()), detail.resources().stream().map(ChunkResource::getId).toList());
        assertTrue(published.findChunk(course.getSlug(), second.getId()).orElseThrow().resources().isEmpty());

        publishing.publish(course.getId());
        flushAndClear();
        assertEquals(publishedCourse.getUpdatedAt(), published.findCourse(course.getSlug()).orElseThrow().getUpdatedAt());
    }

    @Test
    void readingRequiresTheCorrectPublishedCourseAndAPublishedChunk() {
        Course course = saveCourse();
        CourseChunk chunk = saveChunk(course, 1);
        saveResource(chunk);
        publishing.publish(course.getId());
        Course otherCourse = saveCourse();
        saveChunk(otherCourse, 1);
        publishing.publish(otherCourse.getId());
        flushAndClear();

        assertTrue(published.findChunk(otherCourse.getSlug(), chunk.getId()).isEmpty());
        jdbc.update("UPDATE course_chunks SET status = 'DRAFT' WHERE id = UNHEX(REPLACE(?, '-', ''))",
                chunk.getId().toString());
        entityManager.clear();
        assertTrue(published.findChunk(course.getSlug(), chunk.getId()).isEmpty());
    }

    @Test
    void emptyCoursesCannotBePublished() {
        Course course = saveCourse();
        assertThrows(IllegalStateException.class, () -> publishing.publish(course.getId()));
        assertTrue(published.findCourse(course.getSlug()).isEmpty());
    }

    @Test
    void missingCourseMetadataBlocksPublication() {
        Course course = saveCourse();
        saveChunk(course, 1);
        jdbc.update("UPDATE courses SET description = ' ' WHERE slug = ?", course.getSlug());
        entityManager.clear();

        assertThrows(IllegalArgumentException.class, () -> publishing.publish(course.getId()));
        assertTrue(published.findCourse(course.getSlug()).isEmpty());
    }

    @Test
    void gapsInChunkOrderDoNotPublishAnyChunks() {
        Course course = saveCourse();
        CourseChunk first = saveChunk(course, 1);
        saveChunk(course, 3);

        assertThrows(IllegalStateException.class, () -> publishing.publish(course.getId()));
        flushAndClear();
        assertEquals(CourseStatus.DRAFT, chunks.findById(first.getId()).orElseThrow().getStatus());
        assertTrue(published.findCourse(course.getSlug()).isEmpty());
    }

    @Test
    void malformedStoredResourcesBlockPublication() {
        Course course = saveCourse();
        CourseChunk chunk = saveChunk(course, 1);
        ChunkResource resource = saveResource(chunk);
        jdbc.update("UPDATE chunk_resources SET url = 'https:///' WHERE id = UNHEX(REPLACE(?, '-', ''))",
                resource.getId().toString());
        entityManager.clear();

        assertThrows(IllegalArgumentException.class, () -> publishing.publish(course.getId()));
        flushAndClear();
        assertEquals(CourseStatus.DRAFT, chunks.findById(chunk.getId()).orElseThrow().getStatus());
        assertTrue(published.findCourse(course.getSlug()).isEmpty());
    }

    @Test
    void correctionsKeepIdsAndArchivalHidesContentWithoutDeletingIt() {
        Course course = saveCourse();
        CourseChunk chunk = saveChunk(course, 1);
        ChunkResource resource = saveResource(chunk);
        publishing.publish(course.getId());
        flushAndClear();

        publishing.correctCourseText(course.getId(), "Number theory", "Practise number theory.");
        publishing.correctChunkText(course.getId(), chunk.getId(), "Understand GCD", "Work through both examples.");
        publishing.correctResourceUrl(course.getId(), resource.getId(), RESOURCE_URL + "#examples");
        flushAndClear();

        Course corrected = published.findCourse(course.getSlug()).orElseThrow();
        var detail = published.findChunk(course.getSlug(), chunk.getId()).orElseThrow();
        assertEquals(course.getId(), corrected.getId());
        assertEquals("Number theory", corrected.getTitle());
        assertEquals(chunk.getId(), detail.chunk().getId());
        assertEquals(1, detail.chunk().getSequenceNumber());
        assertEquals("Work through both examples.", detail.chunk().getInstructionsMarkdown());
        assertEquals(resource.getId(), detail.resources().getFirst().getId());
        assertEquals(RESOURCE_URL + "#examples", detail.resources().getFirst().getUrl());

        publishing.archive(course.getId());
        flushAndClear();
        assertTrue(published.findCourse(course.getSlug()).isEmpty());
        assertTrue(published.findChunk(course.getSlug(), chunk.getId()).isEmpty());
        assertEquals(CourseStatus.ARCHIVED, courses.findById(course.getId()).orElseThrow().getStatus());
        assertTrue(chunks.existsById(chunk.getId()));
        assertTrue(resources.existsById(resource.getId()));
        assertThrows(IllegalStateException.class, () -> publishing.publish(course.getId()));
    }

    private Course saveCourse() {
        return courses.saveAndFlush(Course.create("repo-" + UUID.randomUUID(), "Number Theory",
                "Practise number theory.", CourseDifficulty.BEGINNER, CREATED_AT));
    }

    private CourseChunk saveChunk(Course course, int position) {
        return chunks.saveAndFlush(CourseChunk.create(course.getId(), position, "Understand GCD",
                "Work through the examples.", 15, CREATED_AT));
    }

    private ChunkResource saveResource(CourseChunk chunk) {
        return resources.saveAndFlush(ChunkResource.create(chunk.getId(), ChunkResourceType.ARTICLE, "GCD notes",
                RESOURCE_URL, 1, null, null, null, null, CREATED_AT));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
