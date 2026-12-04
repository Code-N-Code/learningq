package com.codencode.learningq.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.codencode.learningq.entity.ChunkResource;
import com.codencode.learningq.entity.Course;
import com.codencode.learningq.entity.CourseChunk;
import com.codencode.learningq.entity.CourseStatus;
import com.codencode.learningq.repository.ChunkResourceRepository;
import com.codencode.learningq.repository.CourseChunkRepository;
import com.codencode.learningq.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublishedContentService {

    private final CourseRepository courses;
    private final CourseChunkRepository chunks;
    private final ChunkResourceRepository resources;

    public PublishedContentService(CourseRepository courses, CourseChunkRepository chunks,
                                   ChunkResourceRepository resources) {
        this.courses = courses;
        this.chunks = chunks;
        this.resources = resources;
    }

    @Transactional(readOnly = true)
    public Optional<Course> findCourse(String slug) {
        return courses.findBySlugAndStatus(slug, CourseStatus.PUBLISHED);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<PublishedChunk> findChunk(String courseSlug, UUID chunkId) {
        return chunks.findByCourseSlugAndStatus(courseSlug, chunkId, CourseStatus.PUBLISHED)
                .map(chunk -> {
                    List<ChunkResource> ordered = resources.findByChunkIdOrderBySequenceNumberAsc(chunk.getId());
                    return new PublishedChunk(chunk, List.copyOf(ordered));
                });
    }

    public record PublishedChunk(CourseChunk chunk, List<ChunkResource> resources) {}
}
