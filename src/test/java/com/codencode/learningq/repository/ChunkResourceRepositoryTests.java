package com.codencode.learningq.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.codencode.learningq.entity.ChunkResource;
import com.codencode.learningq.entity.ChunkResourceType;
import com.codencode.learningq.entity.Course;
import com.codencode.learningq.entity.CourseChunk;
import com.codencode.learningq.entity.CourseDifficulty;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
class ChunkResourceRepositoryTests {

    private static final Instant NOW = Instant.parse("2026-12-04T03:04:05.123456789Z");
    private static final Instant STORED_TIME = Instant.parse("2026-12-04T03:04:05.123456Z");
    private static final String VIDEO_URL = "https://example.com/videos/gcd";
    private static final String ARTICLE_URL = "https://example.com/notes/gcd";

    @Autowired
    CourseRepository courses;

    @Autowired
    CourseChunkRepository chunks;

    @Autowired
    ChunkResourceRepository resources;

    @Autowired
    EntityManager entityManager;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void resourcesRoundTripInOrderWithDistinctSegmentsOfTheSameVideo() {
        UUID chunkId = saveChunk();
        ChunkResource article = resources.saveAndFlush(article(chunkId, 3));
        ChunkResource laterVideo = resources.saveAndFlush(video(chunkId, 2, 45, null));
        ChunkResource firstVideo = resources.saveAndFlush(ChunkResource.create(chunkId, ChunkResourceType.VIDEO,
                "GCD introduction", VIDEO_URL, 1, 0, 45, "Example author", "CC BY 4.0", NOW));
        resources.saveAndFlush(video(saveChunk(), 1, 0, 45));
        entityManager.clear();

        List<ChunkResource> ordered = resources.findByChunkIdOrderBySequenceNumberAsc(chunkId);

        assertEquals(List.of(firstVideo.getId(), laterVideo.getId(), article.getId()),
                ordered.stream().map(ChunkResource::getId).toList());
        ChunkResource reloaded = ordered.getFirst();
        assertEquals(chunkId, reloaded.getChunkId());
        assertEquals(ChunkResourceType.VIDEO, reloaded.getResourceType());
        assertEquals("GCD introduction", reloaded.getTitle());
        assertEquals(VIDEO_URL, reloaded.getUrl());
        assertEquals(1, reloaded.getSequenceNumber());
        assertEquals(0, reloaded.getStartSeconds());
        assertEquals(45, reloaded.getEndSeconds());
        assertEquals("Example author", reloaded.getCredit());
        assertEquals("CC BY 4.0", reloaded.getLicense());
        assertEquals(STORED_TIME, reloaded.getCreatedAt());
        assertEquals(STORED_TIME, reloaded.getUpdatedAt());
        assertNull(ordered.get(1).getEndSeconds());
        assertEquals(ChunkResourceType.ARTICLE, ordered.getLast().getResourceType());
        assertNull(ordered.getLast().getStartSeconds());
        assertNull(ordered.getLast().getEndSeconds());
    }

    @Test
    void databaseRejectsDuplicatePositionsWithinAChunk() {
        UUID chunkId = saveChunk();
        resources.saveAndFlush(article(chunkId, 1));

        assertThrows(DataIntegrityViolationException.class, () -> resources.saveAndFlush(video(chunkId, 1, 0, 45)));
    }

    @Test
    void databaseRejectsRepeatedLinksEvenWhenTheBoundsAreAbsent() {
        UUID chunkId = saveChunk();
        resources.saveAndFlush(article(chunkId, 1));

        assertThrows(DataIntegrityViolationException.class, () -> resources.saveAndFlush(article(chunkId, 2)));
    }

    @Test
    void databaseRejectsInvalidProtocolAndVideoBounds() {
        UUID id = resources.saveAndFlush(video(saveChunk(), 1, 0, 45)).getId();
        String idCondition = " WHERE id = UNHEX(REPLACE(?, '-', ''))";

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE chunk_resources SET url = ?" + idCondition, "http://example.com/videos/gcd", id.toString()));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE chunk_resources SET end_seconds = start_seconds" + idCondition, id.toString()));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE chunk_resources SET start_seconds = NULL" + idCondition, id.toString()));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE chunk_resources SET resource_type = 'PRACTICE'" + idCondition, id.toString()));
    }

    @Test
    void modelValidatesHttpsUrlSyntaxAndEncodedLength() {
        UUID chunkId = UUID.randomUUID();
        for (String url : List.of("http://example.com/notes", "https:/notes", "/notes",
                "https://user@example.com/notes", "https://example.com/" + "a".repeat(2048))) {
            assertThrows(IllegalArgumentException.class, () -> ChunkResource.create(chunkId, ChunkResourceType.ARTICLE,
                    "Notes", url, 1, null, null, null, null, NOW), url);
        }

        ChunkResource encoded = ChunkResource.create(chunkId, ChunkResourceType.PRACTICE, "Examples",
                "HTTPS://example.com/exercícios", 1, null, null, null, null, NOW);
        assertEquals("https://example.com/exerc%C3%ADcios", encoded.getUrl());
    }

    @Test
    void modelRejectsInvalidVideoRangesAndBoundsOnOtherResources() {
        UUID chunkId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> video(chunkId, 1, -1, 45));
        assertThrows(IllegalArgumentException.class, () -> video(chunkId, 1, null, 45));
        assertThrows(IllegalArgumentException.class, () -> video(chunkId, 1, 45, 45));
        assertThrows(IllegalArgumentException.class, () -> ChunkResource.create(chunkId, ChunkResourceType.ARTICLE,
                "GCD notes", ARTICLE_URL, 1, 0, null, null, null, NOW));
    }

    private UUID saveChunk() {
        Course course = courses.saveAndFlush(Course.create("repo-" + UUID.randomUUID(), "Number Theory",
                "Practise number theory.", CourseDifficulty.BEGINNER, NOW));
        return chunks.saveAndFlush(CourseChunk.create(course.getId(), 1, "Understand GCD",
                "Work through the examples.", 15, NOW)).getId();
    }

    private static ChunkResource video(UUID chunkId, int sequence, Integer start, Integer end) {
        return ChunkResource.create(chunkId, ChunkResourceType.VIDEO, "GCD video",
                VIDEO_URL, sequence, start, end, null, null, NOW);
    }

    private static ChunkResource article(UUID chunkId, int sequence) {
        return ChunkResource.create(chunkId, ChunkResourceType.ARTICLE, "GCD notes",
                ARTICLE_URL, sequence, null, null, null, null, NOW);
    }
}
