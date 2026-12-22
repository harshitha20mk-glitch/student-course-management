package com.example.course;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository providing CRUD and query operations for {@link Course}.
 */
@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    Optional<Course> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<Course> findByActiveTrue();

    List<Course> findByInstructorContainingIgnoreCase(String instructor);

    List<Course> findByTitleContainingIgnoreCase(String title);
}
