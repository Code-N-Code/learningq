package com.codencode.learningq.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.codencode.learningq.entity.CourseChunk;
import com.codencode.learningq.entity.CourseStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseChunkRepository extends JpaRepository<CourseChunk, UUID> {

    List<CourseChunk> findByCourseIdOrderBySequenceNumberAsc(UUID courseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select chunk from CourseChunk chunk where chunk.courseId = :courseId order by chunk.sequenceNumber")
    List<CourseChunk> findOrderedForUpdate(@Param("courseId") UUID courseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<CourseChunk> findByIdAndCourseId(UUID id, UUID courseId);

    @Query("""
            select chunk from CourseChunk chunk
            where chunk.id = :chunkId and chunk.status = :status
              and exists (
                select 1 from Course course
                where course.id = chunk.courseId and course.slug = :slug and course.status = :status
              )
            """)
    Optional<CourseChunk> findByCourseSlugAndStatus(@Param("slug") String slug, @Param("chunkId") UUID chunkId,
                                                   @Param("status") CourseStatus status);
}
