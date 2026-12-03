package com.codencode.learningq.service;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import com.codencode.learningq.entity.CourseChunk;
import com.codencode.learningq.repository.CourseChunkRepository;
import com.codencode.learningq.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseChunkService {

    private final CourseRepository courses;
    private final CourseChunkRepository chunks;

    public CourseChunkService(CourseRepository courses, CourseChunkRepository chunks) {
        this.courses = courses;
        this.chunks = chunks;
    }

    /**
     * Lists internal chunk definitions in sequence order, including drafts and archived chunks.
     * An existing course without chunks yields an empty list.
     *
     * @throws NoSuchElementException if the course does not exist
     */
    @Transactional(readOnly = true)
    public List<CourseChunk> findOrderedDefinitions(UUID courseId) {
        if (!courses.existsById(courseId)) {
            throw new NoSuchElementException("Course does not exist: " + courseId);
        }
        return chunks.findByCourseIdOrderBySequenceNumberAsc(courseId);
    }
}
