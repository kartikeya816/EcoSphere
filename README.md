# EcoSphere – AI-Assisted Waste Management Platform

EcoSphere is a waste management platform designed to simplify waste reporting, administrative coordination, and cleanup verification using AI-assisted image classification.

## Features

- **Waste Reporting:** Citizens can submit waste reports with images and location details.
- **AI-Assisted Classification:** Google Gemini helps identify waste categories from uploaded images.
- **Manual Classification:** Supports manual classification when AI is unavailable.
- **Duplicate Detection:** SHA-256-based image duplicate detection.
- **Report Tracking:** Track submitted reports using their tracking information.
- **Admin Dashboard:** Administrators can manage reports and assign cleanup work.
- **Worker Assignments:** Workers can view assigned tasks and submit completion evidence.
- **Proof Verification:** Before-and-after images support administrative verification.

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java, Spring Boot |
| Database | MySQL |
| ORM | Spring Data JPA, Hibernate |
| API | REST APIs |
| AI Integration | Google Gemini |
| Frontend | HTML, CSS, JavaScript |
| Build Tool | Maven |
| Version Control | Git, GitHub |

## Project Structure

```text
EcoSphere/
├── Frontend/
├── src/
│   └── main/
│       ├── java/
│       │   └── com/ecosphere/ecosphere/
│       └── resources/
├── pom.xml
└── README.md
```

## Getting Started

### Prerequisites

- Java 21
- Maven
- MySQL Server
- IntelliJ IDEA (recommended)

### Setup

1. Clone the repository:

```bash
git clone https://github.com/kartikeya816/EcoSphere.git
```

2. Open the project in IntelliJ IDEA.

3. Create a MySQL database for EcoSphere.

4. Configure your database credentials and Gemini API key using local configuration or environment variables.

5. Build and run the Spring Boot application:

```bash
mvn spring-boot:run
```

6. Open the frontend using the appropriate local setup for the project.

## Project Workflow

1. A citizen submits a waste report.
2. The backend processes the uploaded image.
3. AI-assisted classification identifies the waste category when available.
4. The report becomes available for administrative management.
5. An administrator assigns cleanup work.
6. A worker completes the task and uploads proof.
7. The administrator verifies the submitted evidence.

## Future Improvements

- Stronger authentication and role-based authorization.
- Improved file storage and upload security.
- Automated testing and API documentation.
- Deployment and CI/CD integration.
- Improved monitoring and error handling.

## Project Status

Actively developing as a learning project focused on backend engineering, REST API development, database integration, and AI-assisted workflows.

## Author

**Kartikeya Shukla**

GitHub: https://github.com/kartikeya816
