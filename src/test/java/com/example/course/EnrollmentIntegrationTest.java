package com.example.course;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class EnrollmentIntegrationTest {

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
    void enrollStudent_createsEnrollmentAndUpdatesCourseCount() throws Exception {
        Student student = studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));
        Course course = courseRepository.save(
                new Course("CS101", "Intro CS", "Basics", "Dr. Ada", 4, 2));

        EnrollmentRequest request = new EnrollmentRequest(student.getId(), course.getId());

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.student.studentId", is("S1001")))
                .andExpect(jsonPath("$.course.code", is("CS101")))
                .andExpect(jsonPath("$.enrolledAt").exists());

        Course refreshedCourse = courseRepository.findById(course.getId()).orElseThrow();
        assertEquals(1, refreshedCourse.getEnrolledStudents());
    }

    @Test
    void enrollStudent_duplicateEnrollment_returnsConflictWithoutChangingCount() throws Exception {
        Student student = studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));
        Course course = courseRepository.save(
                new Course("CS101", "Intro CS", "Basics", "Dr. Ada", 4, 10));

        EnrollmentRequest request = new EnrollmentRequest(student.getId(), course.getId());

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        Course refreshedCourse = courseRepository.findById(course.getId()).orElseThrow();
        assertEquals(1, refreshedCourse.getEnrolledStudents());
        assertEquals(1, enrollmentRepository.count());
    }

    @Test
    void enrollStudent_inactiveCourse_returnsBadRequest() throws Exception {
        Student student = studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));
        Course inactiveCourse = new Course("CS999", "Archived Course", "Old", "Dr. Ada", 3, 20);
        inactiveCourse.setActive(false);
        inactiveCourse = courseRepository.save(inactiveCourse);

        EnrollmentRequest request = new EnrollmentRequest(student.getId(), inactiveCourse.getId());

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        assertEquals(0, enrollmentRepository.count());
    }

    @Test
    void enrollStudent_fullCourse_returnsConflict() throws Exception {
        Student first = studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));
        Student second = studentRepository.save(new Student("S1002", "Bob", "bob@example.com"));
        Course course = courseRepository.save(
                new Course("CS102", "Small Seminar", "Cap 1", "Dr. Grace", 2, 1));

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(first.getId(), course.getId()))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(second.getId(), course.getId()))))
                .andExpect(status().isConflict());

        Course refreshedCourse = courseRepository.findById(course.getId()).orElseThrow();
        assertEquals(1, refreshedCourse.getEnrolledStudents());
        assertEquals(1, enrollmentRepository.count());
    }

    @Test
    void viewStudentsInCourseAndCoursesForStudent_returnMatchingRecords() throws Exception {
        Student alice = studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));
        Student bob = studentRepository.save(new Student("S1002", "Bob", "bob@example.com"));
        Course cs101 = courseRepository.save(
                new Course("CS101", "Intro CS", "Basics", "Dr. Ada", 4, 30));
        Course cs201 = courseRepository.save(
                new Course("CS201", "Data Structures", "DS", "Dr. Knuth", 4, 30));

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(alice.getId(), cs101.getId()))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(bob.getId(), cs101.getId()))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(alice.getId(), cs201.getId()))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/courses/{courseId}/students", cs101.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/students/{studentId}/courses", alice.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/enrollments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void removeStudentFromCourseAndDeleteEnrollment_decrementCourseCount() throws Exception {
        Student alice = studentRepository.save(new Student("S1001", "Alice", "alice@example.com"));
        Student bob = studentRepository.save(new Student("S1002", "Bob", "bob@example.com"));
        Course cs101 = courseRepository.save(
                new Course("CS101", "Intro CS", "Basics", "Dr. Ada", 4, 30));

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(alice.getId(), cs101.getId()))))
                .andExpect(status().isCreated());

        MvcResult bobEnrollmentResult = mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(bob.getId(), cs101.getId()))))
                .andExpect(status().isCreated())
                .andReturn();
        Long bobEnrollmentId = objectMapper.readTree(bobEnrollmentResult.getResponse().getContentAsString())
                .get("id").asLong();

        assertEquals(2, courseRepository.findById(cs101.getId()).orElseThrow().getEnrolledStudents());

        // Remove Alice using courseId + studentId endpoint
        mockMvc.perform(delete("/api/courses/{courseId}/students/{studentId}", cs101.getId(), alice.getId()))
                .andExpect(status().isNoContent());

        assertEquals(1, courseRepository.findById(cs101.getId()).orElseThrow().getEnrolledStudents());
        mockMvc.perform(get("/api/courses/{courseId}/students", cs101.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].studentId", is("S1002")));

        // Removing Bob using enrollment ID endpoint
        mockMvc.perform(delete("/api/enrollments/{id}", bobEnrollmentId))
                .andExpect(status().isNoContent());

        assertEquals(0, courseRepository.findById(cs101.getId()).orElseThrow().getEnrolledStudents());
        mockMvc.perform(get("/api/courses/{courseId}/students", cs101.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Removing a non-existent enrollment returns 404
        mockMvc.perform(delete("/api/courses/{courseId}/students/{studentId}", cs101.getId(), alice.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void enrollStudent_missingIdsOrNonExistentEntities_returnProperErrors() throws Exception {
        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(999L, 888L))))
                .andExpect(status().isNotFound());
    }
}
