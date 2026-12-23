# Student Course Management

A Spring Boot REST API for managing academic courses, individual student registrations, and transactional course enrollments. It uses a layered architecture backed by Spring Data JPA, Hibernate, Jakarta Bean Validation, and an in-memory H2 database.

## Features

- **Course Management (existing):** Create, read, update, filter, search, and delete courses with credit/capacity validation and enrollment count tracking.
- **Individual Student Registration (new):** Register, view, update, and delete individual students with required-field validation, email format validation, and duplicate prevention for both `studentId` and `email`.
- **Course Enrollment Management (new):** Link individual students to courses via an `Enrollment` entity backed by database foreign keys, a unique `(student_id, course_id)` constraint, and transactional updates that keep `Course.enrolledStudents` synchronized on enroll and drop.

## Architecture

Requests flow through four layers inside the `com.example.course` package:

```text
HTTP Client
    │
    ▼
Controllers   (CourseController, StudentController, EnrollmentController)
    │
    ▼
Services      (CourseService, StudentService, EnrollmentService)
    │
    ▼
Repositories  (CourseRepository, StudentRepository, EnrollmentRepository)
    │
    ▼
Entities / H2 (Course -> courses, Student -> students, Enrollment -> enrollments)
```

`CourseApplication` bootstraps the Spring Boot application and auto-configures the web server, JPA repositories, validation, and H2 datasource.

## Project Structure

```text
student-course-management/
│
├── pom.xml
├── README.md
├── evaluation-dataset.json
│
└── src/
    ├── main/
    │   ├── java/com/example/course/
    │   │   ├── CourseApplication.java
    │   │   ├── Course.java
    │   │   ├── CourseRepository.java
    │   │   ├── CourseService.java
    │   │   ├── CourseController.java
    │   │   ├── Student.java
    │   │   ├── StudentRepository.java
    │   │   ├── StudentService.java
    │   │   ├── StudentController.java
    │   │   ├── Enrollment.java
    │   │   ├── EnrollmentRequest.java
    │   │   ├── EnrollmentRepository.java
    │   │   ├── EnrollmentService.java
    │   │   └── EnrollmentController.java
    │   │
    │   └── resources/
    │       └── application.properties
    │
    └── test/
        └── java/com/example/course/
            ├── CourseCrudIntegrationTest.java
            ├── StudentRegistrationIntegrationTest.java
            └── EnrollmentIntegrationTest.java
```

## Prerequisites

- **Java:** JDK 17 or newer (`<java.version>17</java.version>` in `pom.xml`)
- **Maven:** Apache Maven 3.8+
- **Framework:** Spring Boot `3.3.5`

## Setup, Running, and Testing

1. Navigate to the project directory:
   ```bash
   cd student-course-management
   ```
2. Run all tests:
   ```bash
   mvn test
   ```
3. Build the project:
   ```bash
   mvn clean package
   ```
4. Run the application:
   ```bash
   mvn spring-boot:run
   ```
5. The API listens on `http://localhost:8080`.
6. The H2 web console is available at `http://localhost:8080/h2-console` using:
   - **JDBC URL:** `jdbc:h2:mem:coursedb`
   - **Username:** `sa`
   - **Password:** *(empty)*

## Configuration

Key settings in `src/main/resources/application.properties`:

| Property | Value | Purpose |
| --- | --- | --- |
| `spring.application.name` | `student-course-management` | Application identifier |
| `server.port` | `8080` | Embedded Tomcat HTTP port |
| `server.error.include-message` | `always` | Includes error messages in HTTP error responses |
| `spring.datasource.url` | `jdbc:h2:mem:coursedb` | In-memory H2 JDBC connection URL |
| `spring.h2.console.enabled` | `true` | Enables the H2 browser console |
| `spring.h2.console.path` | `/h2-console` | Path for the H2 web console |
| `spring.jpa.hibernate.ddl-auto` | `update` | Automatically creates/updates the `courses`, `students`, and `enrollments` tables |
| `spring.jpa.show-sql` | `true` | Logs generated SQL statements |
| `spring.jpa.open-in-view` | `false` | Disables Open Session in View for predictable DB transactions |

## Data Models

### `Course` (`courses` table)

| Field | Column | Type | Constraints / Default |
| --- | --- | --- | --- |
| `id` | `id` | `Long` | Primary key, auto-generated (`IDENTITY`) |
| `code` | `code` | `String` | Required, unique, max 20 chars (normalized to uppercase) |
| `title` | `title` | `String` | Required, max 120 chars |
| `description` | `description` | `String` | Optional, max 500 chars |
| `instructor` | `instructor` | `String` | Required, max 100 chars |
| `credits` | `credits` | `Integer` | Required, range `1`–`10` |
| `maxCapacity` | `max_capacity` | `Integer` | Required, range `1`–`500` |
| `enrolledStudents` | `enrolled_students` | `Integer` | Non-negative, defaults to `0`, must not exceed `maxCapacity` |
| `active` | `active` | `boolean` | Required, defaults to `true` |

### `Student` (`students` table)

| Field | Column | Type | Constraints / Default |
| --- | --- | --- | --- |
| `id` | `id` | `Long` | Primary key, auto-generated (`IDENTITY`) |
| `studentId` | `student_id` | `String` | Required, unique, max 30 chars (normalized to uppercase) |
| `name` | `name` | `String` | Required, max 100 chars |
| `email` | `email` | `String` | Required, valid email, unique, max 150 chars (normalized to lowercase) |

### `Enrollment` (`enrollments` table)

Unique constraint: `uk_enrollment_student_course` on `(student_id, course_id)`.

| Field | Column | Type | Constraints / Default |
| --- | --- | --- | --- |
| `id` | `id` | `Long` | Primary key, auto-generated (`IDENTITY`) |
| `student` | `student_id` | `Student` | Foreign key to `students.id`, required (`@ManyToOne`, `EAGER`) |
| `course` | `course_id` | `Course` | Foreign key to `courses.id`, required (`@ManyToOne`, `EAGER`) |
| `enrolledAt` | `enrolled_at` | `LocalDateTime` | Required, set automatically on creation (`@PrePersist`) |

## REST API Endpoints

### Courses (`/api/courses`)

| Method | Endpoint | Description | Success Status | Common Error Statuses |
| --- | --- | --- | --- | --- |
| `GET` | `/api/courses` | List courses with optional `active`, `instructor`, or `search` query params (precedence: `instructor`, then `search`, then `active=true`) | `200 OK` | — |
| `GET` | `/api/courses/{id}` | Retrieve a course by numeric ID | `200 OK` | `404 Not Found` |
| `GET` | `/api/courses/code/{code}` | Retrieve a course by code (case-insensitive) | `200 OK` | `404 Not Found` |
| `POST` | `/api/courses` | Create a new course (`Location` header set) | `201 Created` | `400 Bad Request`, `409 Conflict` |
| `PUT` | `/api/courses/{id}` | Update an existing course | `200 OK` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `POST` | `/api/courses/{id}/enroll` | Increment `enrolledStudents` by 1 (existing count-based endpoint) | `200 OK` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `POST` | `/api/courses/{id}/drop` | Decrement `enrolledStudents` by 1 (existing count-based endpoint) | `200 OK` | `400 Bad Request`, `404 Not Found` |
| `DELETE` | `/api/courses/{id}` | Delete a course with zero enrolled students | `204 No Content` | `404 Not Found`, `409 Conflict` |

### Students (`/api/students`)

| Method | Endpoint | Description | Success Status | Common Error Statuses |
| --- | --- | --- | --- | --- |
| `POST` | `/api/students` | Register a new student (`Location` header set) | `201 Created` | `400 Bad Request`, `409 Conflict` |
| `GET` | `/api/students` | Get all registered students | `200 OK` | — |
| `GET` | `/api/students/{id}` | Get a student by database ID | `200 OK` | `404 Not Found` |
| `GET` | `/api/students/student-id/{studentId}` | Get a student by unique `studentId` (case-insensitive) | `200 OK` | `404 Not Found` |
| `PUT` | `/api/students/{id}` | Update student details | `200 OK` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `DELETE` | `/api/students/{id}` | Delete a student with no active enrollments | `204 No Content` | `404 Not Found`, `409 Conflict` |

### Enrollments (`/api`)

| Method | Endpoint | Description | Success Status | Common Error Statuses |
| --- | --- | --- | --- | --- |
| `POST` | `/api/enrollments` | Enroll a student in a course (`Location` header set) | `201 Created` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `GET` | `/api/enrollments` | List all enrollment records | `200 OK` | — |
| `GET` | `/api/enrollments/{id}` | Get an enrollment record by ID | `200 OK` | `404 Not Found` |
| `GET` | `/api/courses/{courseId}/students` | List all students enrolled in a course | `200 OK` | `404 Not Found` |
| `GET` | `/api/students/{studentId}/courses` | List all courses enrolled by a student | `200 OK` | `404 Not Found` |
| `DELETE` | `/api/courses/{courseId}/students/{studentId}` | Remove a student from a course and decrement `enrolledStudents` | `204 No Content` | `404 Not Found` |
| `DELETE` | `/api/enrollments/{id}` | Delete an enrollment by ID and decrement `enrolledStudents` | `204 No Content` | `404 Not Found` |

## Example Request and Response JSON

### 1. Create a Course (`POST /api/courses`)

Request:
```json
{
  "code": "cs101",
  "title": "Introduction to Computer Science",
  "description": "Foundations of algorithms, data structures, and programming.",
  "instructor": "Dr. Ada Lovelace",
  "credits": 4,
  "maxCapacity": 30
}
```

Response (`201 Created`):
```json
{
  "id": 1,
  "code": "CS101",
  "title": "Introduction to Computer Science",
  "description": "Foundations of algorithms, data structures, and programming.",
  "instructor": "Dr. Ada Lovelace",
  "credits": 4,
  "maxCapacity": 30,
  "enrolledStudents": 0,
  "active": true
}
```

### 2. Register a Student (`POST /api/students`)

Request:
```json
{
  "studentId": "s1001",
  "name": "Alice Johnson",
  "email": "Alice.Johnson@Example.com"
}
```

Response (`201 Created`):
```json
{
  "id": 1,
  "studentId": "S1001",
  "name": "Alice Johnson",
  "email": "alice.johnson@example.com"
}
```

### 3. Enroll a Student in a Course (`POST /api/enrollments`)

Request (`studentId` and `courseId` are the database `id` values of the `Student` and `Course` records):
```json
{
  "studentId": 1,
  "courseId": 1
}
```

Response (`201 Created`):
```json
{
  "id": 1,
  "student": {
    "id": 1,
    "studentId": "S1001",
    "name": "Alice Johnson",
    "email": "alice.johnson@example.com"
  },
  "course": {
    "id": 1,
    "code": "CS101",
    "title": "Introduction to Computer Science",
    "description": "Foundations of algorithms, data structures, and programming.",
    "instructor": "Dr. Ada Lovelace",
    "credits": 4,
    "maxCapacity": 30,
    "enrolledStudents": 1,
    "active": true
  },
  "enrolledAt": "2026-12-23T14:15:30.123456"
}
```

### 4. View Students Enrolled in a Course (`GET /api/courses/1/students`)

Response (`200 OK`):
```json
[
  {
    "id": 1,
    "studentId": "S1001",
    "name": "Alice Johnson",
    "email": "alice.johnson@example.com"
  }
]
```

### 5. View Courses Enrolled by a Student (`GET /api/students/1/courses`)

Response (`200 OK`):
```json
[
  {
    "id": 1,
    "code": "CS101",
    "title": "Introduction to Computer Science",
    "description": "Foundations of algorithms, data structures, and programming.",
    "instructor": "Dr. Ada Lovelace",
    "credits": 4,
    "maxCapacity": 30,
    "enrolledStudents": 1,
    "active": true
  }
]
```

### 6. Remove a Student from a Course (`DELETE /api/courses/1/students/1`)

Response: `204 No Content` (the enrollment row is deleted and `Course.enrolledStudents` is decremented by `1`).

## Business Rules

### Courses
- Course codes are trimmed and normalized to uppercase before lookup, creation, or update.
- Duplicate course codes (case-insensitive) are rejected with `409 Conflict`.
- Credits must be between `1` and `10`; `maxCapacity` must be between `1` and `500`.
- `enrolledStudents` cannot be negative and cannot exceed `maxCapacity`.
- Enrolling in an inactive course is rejected with `400 Bad Request`.
- Enrolling in a full course (`enrolledStudents >= maxCapacity`) is rejected with `409 Conflict`.
- Dropping a student when `enrolledStudents <= 0` is rejected with `400 Bad Request`.
- Deleting a course while `enrolledStudents > 0` is rejected with `409 Conflict`.

### Students
- `studentId` is trimmed and normalized to uppercase; `email` is trimmed and normalized to lowercase; `name` is trimmed.
- Required fields (`studentId`, `name`, `email`) and email format are validated with Jakarta Bean Validation (`400 Bad Request`).
- Duplicate `studentId` or `email` (case-insensitive) is rejected with `409 Conflict` on both registration and update.
- Deleting a student who is still enrolled in any course is rejected with `409 Conflict`.

### Enrollments
- A student cannot enroll in the same course twice (enforced in both `EnrollmentService` with `409 Conflict` and the database unique constraint on `(student_id, course_id)`).
- A student cannot enroll in an inactive course (`400 Bad Request`).
- Enrollment cannot exceed `Course.maxCapacity` (`409 Conflict`).
- Creating or deleting an enrollment runs inside a `@Transactional` boundary and updates `Course.enrolledStudents` atomically.

## Evaluation Dataset

`evaluation-dataset.json` contains structured Q&A evaluation cases covering the original architecture, dependencies, configuration, entity schema, repository queries, REST endpoints, and business rules.
