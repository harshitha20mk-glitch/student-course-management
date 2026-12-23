package com.example.course;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class StudentRegistrationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private CourseRepository courseRepository;

    @BeforeEach
    void setUp() {
        enrollmentRepository.deleteAll();
        studentRepository.deleteAll();
        courseRepository.deleteAll();
    }

    @Test
    void registerStudent_normalizesFieldsAndReturnsCreated() throws Exception {
        Student request = new Student("  s1001  ", "  Alice Johnson  ", "  ALICE@Example.COM ");

        mockMvc.perform(post("/api/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.studentId", is("S1001")))
                .andExpect(jsonPath("$.name", is("Alice Johnson")))
                .andExpect(jsonPath("$.email", is("alice@example.com")));
    }

    @Test
    void registerStudent_missingOrInvalidFields_returnsBadRequest() throws Exception {
        Student invalid = new Student("", "Bob", "not-an-email");

        mockMvc.perform(post("/api/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerStudent_duplicateStudentId_returnsConflict() throws Exception {
        studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));

        Student duplicate = new Student("s1001", "Alice Two", "alice2@example.com");

        mockMvc.perform(post("/api/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict());
    }

    @Test
    void registerStudent_duplicateEmail_returnsConflict() throws Exception {
        studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));

        Student duplicate = new Student("S1002", "Alice Two", "ALICE@example.com");

        mockMvc.perform(post("/api/students")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict());
    }

    @Test
    void getAllAndGetByIdAndStudentId_workAsExpected() throws Exception {
        Student saved = studentRepository.save(new Student("S2001", "Charlie", "charlie@example.com"));
        studentRepository.save(new Student("S2002", "Diana", "diana@example.com"));

        mockMvc.perform(get("/api/students"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/students/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId", is("S2001")))
                .andExpect(jsonPath("$.name", is("Charlie")));

        mockMvc.perform(get("/api/students/student-id/{studentId}", "s2001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", is("charlie@example.com")));

        mockMvc.perform(get("/api/students/{id}", 99999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateStudent_allowsOwnIdentifiersAndRejectsConflicts() throws Exception {
        Student alice = studentRepository.save(new Student("S3001", "Alice", "alice@example.com"));
        studentRepository.save(new Student("S3002", "Bob", "bob@example.com"));

        // Keeping own studentId and email while updating name succeeds
        Student nameUpdate = new Student("s3001", "Alice Updated", "ALICE@example.com");
        mockMvc.perform(put("/api/students/{id}", alice.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nameUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Alice Updated")))
                .andExpect(jsonPath("$.studentId", is("S3001")))
                .andExpect(jsonPath("$.email", is("alice@example.com")));

        // Updating to another student's studentId fails with 409
        Student conflictingId = new Student("S3002", "Alice", "alice@example.com");
        mockMvc.perform(put("/api/students/{id}", alice.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictingId)))
                .andExpect(status().isConflict());

        // Updating to another student's email fails with 409
        Student conflictingEmail = new Student("S3001", "Alice", "bob@example.com");
        mockMvc.perform(put("/api/students/{id}", alice.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictingEmail)))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteStudent_succeedsWhenNotEnrolledAndConflictsWhenEnrolled() throws Exception {
        Student unEnrolled = studentRepository.save(new Student("S4001", "Eve", "eve@example.com"));
        mockMvc.perform(delete("/api/students/{id}", unEnrolled.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/students/{id}", unEnrolled.getId()))
                .andExpect(status().isNotFound());

        Student enrolledStudent = studentRepository.save(new Student("S4002", "Frank", "frank@example.com"));
        Course course = courseRepository.save(
                new Course("CS101", "Intro CS", "Basics", "Dr. Ada", 4, 10));
        enrollmentRepository.save(new Enrollment(enrolledStudent, course));

        mockMvc.perform(delete("/api/students/{id}", enrolledStudent.getId()))
                .andExpect(status().isConflict());
    }
}
