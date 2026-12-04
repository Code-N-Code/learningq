package com.codencode.learningq.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.codencode.learningq.entity.ChunkResource;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChunkResourceRepository extends JpaRepository<ChunkResource, UUID> {

    List<ChunkResource> findByChunkIdOrderBySequenceNumberAsc(UUID chunkId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select resource from ChunkResource resource where resource.chunkId in :chunkIds")
    List<ChunkResource> findByChunkIdsForUpdate(@Param("chunkIds") List<UUID> chunkIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select resource from ChunkResource resource
            where resource.id = :resourceId
              and exists (
                select 1 from CourseChunk chunk where chunk.id = resource.chunkId and chunk.courseId = :courseId
              )
            """)
    Optional<ChunkResource> findByCourseIdAndResourceIdForUpdate(@Param("courseId") UUID courseId,
                                                                @Param("resourceId") UUID resourceId);
}
