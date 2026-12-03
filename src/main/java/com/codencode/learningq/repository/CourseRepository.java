package com.codencode.learningq.repository;

import java.util.Optional;
import java.util.UUID;

import com.codencode.learningq.entity.Course;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    Optional<Course> findBySlug(String slug);
}
