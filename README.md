# Student Course Management

A Spring Boot REST API for managing academic courses and tracking student enrollments. It uses a layered architecture backed by Spring Data JPA, Hibernate, Jakarta Bean Validation, and an in-memory H2 database.

## Architecture

Requests flow through four layers inside the `com.example.course` package:

```text
HTTP Client
    │
    ▼
CourseController   (REST API endpoints, request routing, HTTP responses)
    │
    ▼
CourseService      (Business logic, normalization, validation, transactions)
    │
    ▼
CourseRepository   (Spring Data JPA CRUD and derived queries)
    │
    ▼
Course / H2 DB     (JPA entity mapped to the `courses` table)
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
    └── main/
        ├── java/com/example/course/
        │   ├── CourseApplication.java
        │   ├── CourseController.java
        │   ├── CourseService.java
        │   ├── Course.java
        │   └── CourseRepository.java
        │
        └── resources/
            └── application.properties
```

## Prerequisites

- **Java:** JDK 17 or newer (`<java.version>17</java.version>` in `pom.xml`)
- **Maven:** Apache Maven 3.8+
- **Framework:** Spring Boot `3.3.5`

## Setup and Running

1. Navigate to the project directory:
   ```bash
   cd student-course-management
   ```
2. Build the project:
   ```bash
   mvn clean package
   ```
3. Run the application:
   ```bash
   mvn spring-boot:run
   ```
4. The API will listen on `http://localhost:8080`.
5. The H2 web console is available at `http://localhost:8080/h2-console` using:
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
| `spring.jpa.hibernate.ddl-auto` | `update` | Automatically creates/updates the `courses` table schema |
| `spring.jpa.show-sql` | `true` | Logs generated SQL statements |
| `spring.jpa.open-in-view` | `false` | Disables Open Session in View for predictable DB transactions |

## Data Model (`Course`)

Mapped to the `courses` table:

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

## REST API Endpoints

Base path: `/api/courses`

| Method | Endpoint | Description | Success Status | Common Error Statuses |
| --- | --- | --- | --- | --- |
| `GET` | `/api/courses` | List courses with optional `active`, `instructor`, or `search` query params (evaluated in precedence order: `instructor`, then `search`, then `active=true`) | `200 OK` | — |
| `GET` | `/api/courses/{id}` | Retrieve a course by numeric ID | `200 OK` | `404 Not Found` |
| `GET` | `/api/courses/code/{code}` | Retrieve a course by code (case-insensitive) | `200 OK` | `404 Not Found` |
| `POST` | `/api/courses` | Create a new course (`Location` header set to the created resource) | `201 Created` | `400 Bad Request`, `409 Conflict` |
| `PUT` | `/api/courses/{id}` | Update an existing course | `200 OK` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `POST` | `/api/courses/{id}/enroll` | Increment `enrolledStudents` by 1 | `200 OK` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `POST` | `/api/courses/{id}/drop` | Decrement `enrolledStudents` by 1 | `200 OK` | `400 Bad Request`, `404 Not Found` |
| `DELETE` | `/api/courses/{id}` | Delete a course with zero enrolled students | `204 No Content` | `404 Not Found`, `409 Conflict` |

### Sample Requests

Create a course:

```bash
curl -X POST http://localhost:8080/api/courses \
  -H "Content-Type: application/json" \
  -d '{
    "code": "cs101",
    "title": "Introduction to Computer Science",
    "description": "Foundations of algorithms, data structures, and programming.",
    "instructor": "Dr. Ada Lovelace",
    "credits": 4,
    "maxCapacity": 30
  }'
```

Enroll a student:

```bash
curl -X POST http://localhost:8080/api/courses/1/enroll
```

Drop a student:

```bash
curl -X POST http://localhost:8080/api/courses/1/drop
```

Filter courses by instructor:

```bash
curl "http://localhost:8080/api/courses?instructor=lovelace"
```

## Business Rules

- Course codes are trimmed and normalized to uppercase before lookup, creation, or update.
- Duplicate course codes (case-insensitive) are rejected with `409 Conflict`.
- Credits must be between `1` and `10`; `maxCapacity` must be between `1` and `500`.
- `enrolledStudents` cannot be negative and cannot exceed `maxCapacity`.
- Enrolling in an inactive course is rejected with `400 Bad Request`.
- Enrolling in a full course (`enrolledStudents >= maxCapacity`) is rejected with `409 Conflict`.
- Dropping a student when `enrolledStudents <= 0` is rejected with `400 Bad Request`.
- Deleting a course while `enrolledStudents > 0` is rejected with `409 Conflict`.

## Evaluation Dataset

`evaluation-dataset.json` contains structured Q&A evaluation cases covering architecture, dependencies, configuration, entity schema, repository queries, REST endpoints, and business rules. Each entry includes:

- `id`: Unique identifier for the test case
- `category`: Functional area being evaluated
- `difficulty`: `easy`, `medium`, or `hard`
- `question`: Natural-language question about the repository
- `expected_answer`: Authoritative reference answer
- `ground_truth_evidence`: Source file paths, symbols, and concrete code facts supporting the answer
