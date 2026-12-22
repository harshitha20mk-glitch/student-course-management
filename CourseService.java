package com.example.course;

import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Service layer implementing business logic and validation rules for course management.
 */
@Service
public class CourseService {

    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @Transactional(readOnly = true)
    public List<Course> getAllCourses(Boolean activeOnly, String instructor, String search) {
        if (instructor != null && !instructor.isBlank()) {
            return courseRepository.findByInstructorContainingIgnoreCase(instructor.trim());
        }
        if (search != null && !search.isBlank()) {
            return courseRepository.findByTitleContainingIgnoreCase(search.trim());
        }
        if (Boolean.TRUE.equals(activeOnly)) {
            return courseRepository.findByActiveTrue();
        }
        return courseRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Course getCourseById(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public Course getCourseByCode(String code) {
        String normalizedCode = normalizeCode(code);
        return courseRepository.findByCodeIgnoreCase(normalizedCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found with code: " + normalizedCode));
    }

    @Transactional
    public Course createCourse(Course course) {
        String normalizedCode = normalizeCode(course.getCode());
        if (courseRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A course with code '" + normalizedCode + "' already exists");
        }

        course.setCode(normalizedCode);
        course.setTitle(trimRequired(course.getTitle(), "Course title is required"));
        course.setInstructor(trimRequired(course.getInstructor(), "Instructor name is required"));
        course.setDescription(course.getDescription() != null ? course.getDescription().trim() : null);

        if (course.getEnrolledStudents() == null) {
            course.setEnrolledStudents(0);
        }

        validateAcademicLimits(course.getCredits(), course.getMaxCapacity(), course.getEnrolledStudents());
        return courseRepository.save(course);
    }

    @Transactional
    public Course updateCourse(Long id, Course updatedCourse) {
        Course existing = getCourseById(id);

        String normalizedCode = normalizeCode(updatedCourse.getCode());
        if (!existing.getCode().equalsIgnoreCase(normalizedCode)
                && courseRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A course with code '" + normalizedCode + "' already exists");
        }

        int enrolled = updatedCourse.getEnrolledStudents() != null
                ? updatedCourse.getEnrolledStudents()
                : existing.getEnrolledStudents();

        validateAcademicLimits(updatedCourse.getCredits(), updatedCourse.getMaxCapacity(), enrolled);

        existing.setCode(normalizedCode);
        existing.setTitle(trimRequired(updatedCourse.getTitle(), "Course title is required"));
        existing.setDescription(updatedCourse.getDescription() != null ? updatedCourse.getDescription().trim() : null);
        existing.setInstructor(trimRequired(updatedCourse.getInstructor(), "Instructor name is required"));
        existing.setCredits(updatedCourse.getCredits());
        existing.setMaxCapacity(updatedCourse.getMaxCapacity());
        existing.setEnrolledStudents(enrolled);
        existing.setActive(updatedCourse.isActive());

        return courseRepository.save(existing);
    }

    @Transactional
    public Course enrollStudent(Long id) {
        Course course = getCourseById(id);

        if (!course.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cannot enroll in an inactive course: " + course.getCode());
        }
        if (!course.hasAvailableSeats()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Course has reached maximum capacity: " + course.getCode());
        }

        course.setEnrolledStudents(course.getEnrolledStudents() + 1);
        return courseRepository.save(course);
    }

    @Transactional
    public Course dropStudent(Long id) {
        Course course = getCourseById(id);

        if (course.getEnrolledStudents() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "No enrolled students to drop from course: " + course.getCode());
        }

        course.setEnrolledStudents(course.getEnrolledStudents() - 1);
        return courseRepository.save(course);
    }

    @Transactional
    public void deleteCourse(Long id) {
        Course course = getCourseById(id);

        if (course.getEnrolledStudents() > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete course '" + course.getCode() + "' while students are still enrolled");
        }

        courseRepository.delete(course);
    }

    private void validateAcademicLimits(Integer credits, Integer maxCapacity, Integer enrolledStudents) {
        if (credits == null || credits < 1 || credits > 10) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Credits must be between 1 and 10");
        }
        if (maxCapacity == null || maxCapacity < 1 || maxCapacity > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Maximum capacity must be between 1 and 500");
        }
        if (enrolledStudents == null || enrolledStudents < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Enrolled students cannot be negative");
        }
        if (enrolledStudents > maxCapacity) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Enrolled students cannot exceed maximum capacity");
        }
    }

    private String normalizeCode(String code) {
        return trimRequired(code, "Course code is required").toUpperCase(Locale.ROOT);
    }

    private String trimRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }
}
