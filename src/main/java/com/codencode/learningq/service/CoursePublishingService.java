package com.codencode.learningq.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import com.codencode.learningq.entity.ChunkResource;
import com.codencode.learningq.entity.Course;
import com.codencode.learningq.entity.CourseChunk;
import com.codencode.learningq.entity.CourseStatus;
import com.codencode.learningq.repository.ChunkResourceRepository;
import com.codencode.learningq.repository.CourseChunkRepository;
import com.codencode.learningq.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CoursePublishingService {

    private final CourseRepository courses;
    private final CourseChunkRepository chunks;
    private final ChunkResourceRepository resources;
    private final Clock clock;

    public CoursePublishingService(CourseRepository courses, CourseChunkRepository chunks,
                                   ChunkResourceRepository resources, Clock clock) {
        this.courses = courses;
        this.chunks = chunks;
        this.resources = resources;
        this.clock = clock;
    }

    /**
     * Publishes a reviewed draft and all its chunks in one transaction.
     * The author reviews the links and any required rights or attribution before calling this.
     */
    @Transactional
    public void publish(UUID courseId) {
        Course course = lockCourse(courseId);
        if (course.getStatus() == CourseStatus.PUBLISHED) {
            return;
        }
        if (course.getStatus() != CourseStatus.DRAFT) {
            throw new IllegalStateException("Only draft courses can be published");
        }
        course.validateForPublication();

        List<CourseChunk> definitions = chunks.findOrderedForUpdate(courseId);
        if (definitions.isEmpty()) {
            throw new IllegalStateException("A course needs at least one chunk before publication");
        }
        int expectedPosition = 1;
        for (CourseChunk chunk : definitions) {
            if (chunk.getStatus() != CourseStatus.DRAFT || chunk.getSequenceNumber() != expectedPosition) {
                throw new IllegalStateException("Course chunks must be drafts in consecutive positions starting at 1");
            }
            chunk.validateForPublication();
            expectedPosition++;
        }
        List<UUID> chunkIds = definitions.stream().map(CourseChunk::getId).toList();
        resources.findByChunkIdsForUpdate(chunkIds).forEach(ChunkResource::validateForPublication);

        Instant now = clock.instant();
        definitions.forEach(chunk -> chunk.markPublished(now));
        course.markPublished(now);
    }

    @Transactional
    public void archive(UUID courseId) {
        Course course = lockCourse(courseId);
        if (course.getStatus() != CourseStatus.ARCHIVED) {
            course.markArchived(clock.instant());
        }
    }

    @Transactional
    public void correctCourseText(UUID courseId, String title, String description) {
        lockEditableCourse(courseId).correctText(title, description, clock.instant());
    }

    @Transactional
    public void correctChunkText(UUID courseId, UUID chunkId, String title, String instructionsMarkdown) {
        lockEditableCourse(courseId);
        CourseChunk chunk = chunks.findByIdAndCourseId(chunkId, courseId)
                .orElseThrow(() -> new NoSuchElementException("Chunk does not belong to course"));
        chunk.correctText(title, instructionsMarkdown, clock.instant());
    }

    @Transactional
    public void correctResourceUrl(UUID courseId, UUID resourceId, String url) {
        lockEditableCourse(courseId);
        ChunkResource resource = resources.findByCourseIdAndResourceIdForUpdate(courseId, resourceId)
                .orElseThrow(() -> new NoSuchElementException("Resource does not belong to course"));
        resource.correctUrl(url, clock.instant());
    }

    private Course lockCourse(UUID courseId) {
        return courses.findByIdForUpdate(courseId)
                .orElseThrow(() -> new NoSuchElementException("Course does not exist: " + courseId));
    }

    private Course lockEditableCourse(UUID courseId) {
        Course course = lockCourse(courseId);
        if (course.getStatus() == CourseStatus.ARCHIVED) {
            throw new IllegalStateException("Archived courses are read-only");
        }
        return course;
    }
}
