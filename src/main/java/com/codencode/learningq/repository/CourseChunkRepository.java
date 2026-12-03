package com.codencode.learningq.repository;

import java.util.List;
import java.util.UUID;

import com.codencode.learningq.entity.CourseChunk;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseChunkRepository extends JpaRepository<CourseChunk, UUID> {

    List<CourseChunk> findByCourseIdOrderBySequenceNumberAsc(UUID courseId);
}
