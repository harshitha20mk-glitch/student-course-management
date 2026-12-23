package com.example.course;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Service layer managing transactional student enrollments and keeping {@link Course#getEnrolledStudents()} synchronized.
 */
@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final StudentRepository studentRepository;
    private final CourseRepository courseRepository;

    public EnrollmentService(EnrollmentRepository enrollmentRepository,
                             StudentRepository studentRepository,
                             CourseRepository courseRepository) {
        this.enrollmentRepository = enrollmentRepository;
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
    }

    @Transactional
    public Enrollment enrollStudent(Long studentId, Long courseId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Student not found with id: " + studentId));
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found with id: " + courseId));

        if (!course.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Cannot enroll in an inactive course: " + course.getCode());
        }
        if (enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Student '" + student.getStudentId() + "' is already enrolled in course '"
                            + course.getCode() + "'");
        }
        if (!course.hasAvailableSeats()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Course has reached maximum capacity: " + course.getCode());
        }

        Enrollment enrollment = new Enrollment(student, course);
        Enrollment savedEnrollment = enrollmentRepository.save(enrollment);

        int currentEnrolled = course.getEnrolledStudents() != null ? course.getEnrolledStudents() : 0;
        course.setEnrolledStudents(currentEnrolled + 1);
        courseRepository.save(course);

        return savedEnrollment;
    }

    @Transactional(readOnly = true)
    public List<Enrollment> getAllEnrollments() {
        return enrollmentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Enrollment getEnrollmentById(Long id) {
        return enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Enrollment not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public List<Student> getStudentsByCourse(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Course not found with id: " + courseId);
        }
        return enrollmentRepository.findByCourseId(courseId)
                .stream()
                .map(Enrollment::getStudent)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Course> getCoursesByStudent(Long studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Student not found with id: " + studentId);
        }
        return enrollmentRepository.findByStudentId(studentId)
                .stream()
                .map(Enrollment::getCourse)
                .toList();
    }

    @Transactional
    public void removeStudentFromCourse(Long studentId, Long courseId) {
        if (!studentRepository.existsById(studentId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Student not found with id: " + studentId);
        }
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found with id: " + courseId));

        Enrollment enrollment = enrollmentRepository.findByStudentIdAndCourseId(studentId, courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Student with id " + studentId + " is not enrolled in course with id " + courseId));

        enrollmentRepository.delete(enrollment);
        decrementCourseEnrollmentCount(course);
    }

    @Transactional
    public void deleteEnrollment(Long enrollmentId) {
        Enrollment enrollment = getEnrollmentById(enrollmentId);
        Course course = enrollment.getCourse();

        enrollmentRepository.delete(enrollment);
        decrementCourseEnrollmentCount(course);
    }

    private void decrementCourseEnrollmentCount(Course course) {
        int currentEnrolled = course.getEnrolledStudents() != null ? course.getEnrolledStudents() : 0;
        if (currentEnrolled > 0) {
            course.setEnrolledStudents(currentEnrolled - 1);
            courseRepository.save(course);
        }
    }
}
