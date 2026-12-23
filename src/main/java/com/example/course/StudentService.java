package com.example.course;

import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Service layer implementing business logic and validation rules for student registration and management.
 */
@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final EnrollmentRepository enrollmentRepository;

    public StudentService(StudentRepository studentRepository,
                          EnrollmentRepository enrollmentRepository) {
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    @Transactional(readOnly = true)
    public List<Student> getAllStudents() {
        return studentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Student getStudentById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Student not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public Student getStudentByStudentId(String studentId) {
        String normalizedStudentId = normalizeStudentId(studentId);
        return studentRepository.findByStudentIdIgnoreCase(normalizedStudentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Student not found with studentId: " + normalizedStudentId));
    }

    @Transactional
    public Student registerStudent(Student student) {
        String normalizedStudentId = normalizeStudentId(student.getStudentId());
        String normalizedName = trimRequired(student.getName(), "Student name is required");
        String normalizedEmail = normalizeEmail(student.getEmail());

        if (studentRepository.existsByStudentIdIgnoreCase(normalizedStudentId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A student with studentId '" + normalizedStudentId + "' already exists");
        }
        if (studentRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A student with email '" + normalizedEmail + "' already exists");
        }

        student.setStudentId(normalizedStudentId);
        student.setName(normalizedName);
        student.setEmail(normalizedEmail);
        return studentRepository.save(student);
    }

    @Transactional
    public Student updateStudent(Long id, Student updatedStudent) {
        Student existing = getStudentById(id);

        String normalizedStudentId = normalizeStudentId(updatedStudent.getStudentId());
        String normalizedName = trimRequired(updatedStudent.getName(), "Student name is required");
        String normalizedEmail = normalizeEmail(updatedStudent.getEmail());

        if (!existing.getStudentId().equalsIgnoreCase(normalizedStudentId)
                && studentRepository.existsByStudentIdIgnoreCase(normalizedStudentId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A student with studentId '" + normalizedStudentId + "' already exists");
        }
        if (!existing.getEmail().equalsIgnoreCase(normalizedEmail)
                && studentRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A student with email '" + normalizedEmail + "' already exists");
        }

        existing.setStudentId(normalizedStudentId);
        existing.setName(normalizedName);
        existing.setEmail(normalizedEmail);
        return studentRepository.save(existing);
    }

    @Transactional
    public void deleteStudent(Long id) {
        Student student = getStudentById(id);

        if (enrollmentRepository.existsByStudentId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete student '" + student.getStudentId() + "' while still enrolled in courses");
        }

        studentRepository.delete(student);
    }

    private String normalizeStudentId(String studentId) {
        return trimRequired(studentId, "Student ID is required").toUpperCase(Locale.ROOT);
    }

    private String normalizeEmail(String email) {
        return trimRequired(email, "Email address is required").toLowerCase(Locale.ROOT);
    }

    private String trimRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }
}
