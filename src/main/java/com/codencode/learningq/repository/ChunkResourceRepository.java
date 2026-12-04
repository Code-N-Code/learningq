package com.codencode.learningq.repository;

import java.util.List;
import java.util.UUID;

import com.codencode.learningq.entity.ChunkResource;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChunkResourceRepository extends JpaRepository<ChunkResource, UUID> {

    List<ChunkResource> findByChunkIdOrderBySequenceNumberAsc(UUID chunkId);
}
