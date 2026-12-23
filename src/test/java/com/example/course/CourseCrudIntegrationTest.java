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
class CourseCrudIntegrationTest {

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
    void courseCrudAndFilters_remainFullyFunctional() throws Exception {
        Course course = new Course("cs101", "Introduction to CS", "Fundamentals", "Dr. Ada Lovelace", 4, 2);

        String createdJson = mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(course)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.code", is("CS101")))
                .andExpect(jsonPath("$.enrolledStudents", is(0)))
                .andExpect(jsonPath("$.active", is(true)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long courseId = objectMapper.readTree(createdJson).get("id").asLong();

        // Duplicate code rejected
        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(course)))
                .andExpect(status().isConflict());

        // Lookup by ID, code, and filter
        mockMvc.perform(get("/api/courses/{id}", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Introduction to CS")));

        mockMvc.perform(get("/api/courses/code/{code}", "cs101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(courseId.intValue())));

        mockMvc.perform(get("/api/courses").param("instructor", "lovelace"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Legacy enroll & drop endpoints still work
        mockMvc.perform(post("/api/courses/{id}/enroll", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolledStudents", is(1)));

        // Cannot delete while enrolledStudents > 0
        mockMvc.perform(delete("/api/courses/{id}", courseId))
                .andExpect(status().isConflict());

        // Update preserves enrolledStudents when omitted (null)
        Course updatePayload = new Course("CS101", "Intro to Computer Science", "Updated", "Dr. Ada Lovelace", 4, 25);
        updatePayload.setEnrolledStudents(null);
        mockMvc.perform(put("/api/courses/{id}", courseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatePayload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Intro to Computer Science")))
                .andExpect(jsonPath("$.enrolledStudents", is(1)))
                .andExpect(jsonPath("$.maxCapacity", is(25)));

        // Drop brings count back to 0, then delete succeeds
        mockMvc.perform(post("/api/courses/{id}/drop", courseId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enrolledStudents", is(0)));

        mockMvc.perform(delete("/api/courses/{id}", courseId))
                .andExpect(status().isNoContent());
    }
}
