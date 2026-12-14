# TripPilot AI — System Architecture

## 1. Overview

TripPilot AI is an AI-powered travel planning platform that helps users plan, organize, personalize, and manage trips through natural-language interaction and structured travel planning workflows.

The system combines a web frontend, backend business services, AI orchestration, external travel-data providers, and persistent storage.

The AI layer assists users in understanding travel requirements and generating recommendations. The backend remains responsible for business rules, validation, authorization, persistence, and execution of approved operations.

## 2. Architecture Style

TripPilot AI follows a **modular monolith architecture**.

The backend is deployed as a single application while internally separating functionality into domain-oriented modules with clear responsibilities and boundaries.

This architecture is selected to:

- Keep initial development and deployment manageable.
- Avoid premature distributed-system complexity.
- Maintain separation of concerns between domains.
- Support independent development of modules.
- Allow future extraction of modules into separate services if justified by scale or operational requirements.

## 3. High-Level System Components

### 3.1 Frontend

The frontend provides the user interface for:

- User registration and authentication.
- Travel requirement submission.
- Destination discovery.
- Trip creation and management.
- Itinerary viewing and editing.
- Budget visualization.
- Maps and route visualization.
- Conversational travel planning.
- Future travel-management features.

**Technology stack:**

- React
- TypeScript
- Vite
- Tailwind CSS

### 3.2 Backend API

The backend exposes REST APIs and coordinates application functionality.

Responsibilities include:

- Authentication and authorization.
- User and profile management.
- Trip management.
- Travel-planning workflows.
- Itinerary management.
- Budget calculations.
- External provider integrations.
- AI orchestration.
- Data validation and persistence.

**Technology stack:**

- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- MySQL
- Flyway

### 3.3 AI Orchestration Layer

The AI layer interprets natural-language travel requests and coordinates supported tools and workflows.

Responsibilities include:

- Understanding travel intent.
- Extracting structured travel requirements.
- Asking clarification questions when required.
- Selecting appropriate tools.
- Generating structured itinerary proposals.
- Refining existing plans.
- Explaining recommendations.

The AI layer does not directly bypass backend business rules or authorization controls.

### 3.4 External Provider Integrations

External providers supply information that requires current or location-specific data.

Potential integration categories include:

- Places and attractions.
- Maps and geocoding.
- Routes and travel times.
- Weather.
- Flight information.
- Hotel information.
- Booking-related providers.

Provider integrations will be isolated behind backend adapters to reduce coupling and simplify testing.

### 3.5 Persistence Layer

MySQL stores transactional application data, including:

- Users.
- Profiles and preferences.
- Trips.
- Itineraries.
- Saved destinations and planning data.
- Conversations and messages.
- Expenses.
- Notifications.
- Booking-related records when supported.

Flyway manages database schema changes through version-controlled migrations.

### 3.6 Vector Search and Knowledge Retrieval

Pinecone is planned for semantic retrieval over curated travel knowledge and relevant informational content.

Vector search will complement—not replace—transactional MySQL storage and live external-provider data.

## 4. High-Level Data Flow

1. A user interacts with the frontend.
2. The frontend sends a request to the backend API.
3. The backend authenticates the user and validates the request.
4. The relevant domain module processes the request.
5. If AI assistance is required, the AI orchestration layer interprets the intent and proposes or coordinates supported actions.
6. The backend executes approved tools and integrations.
7. Business rules and data validation are applied.
8. Data is persisted where appropriate.
9. The backend returns a structured response.
10. The frontend presents the result to the user.

## 5. Architectural Principles

### Backend authority

The backend is authoritative for business rules, data integrity, authorization, and consequential operations.

### AI-assisted, not AI-controlled

AI can interpret requests and propose actions, but controlled backend workflows execute operations.

### Structured outputs

AI-generated plans and requirements should use structured schemas wherever practical rather than relying on unstructured text.

### Grounded travel information

Current travel facts, provider availability, locations, routes, prices, and similar information must be obtained from appropriate sources rather than invented by the AI.

### Security by design

Authentication, authorization, ownership checks, validation, rate limiting, secret management, and safe integration boundaries are architectural requirements.

### Incremental implementation

The complete product scope will be implemented in phases based on dependency order without removing planned features simply to simplify development.

## 6. Deployment Strategy

The initial development environment uses:

- Local frontend development server.
- Spring Boot backend.
- MySQL running in Docker.
- Environment-based configuration.
- Docker-based infrastructure.

Production deployment will be designed with containerization, automated builds, testing, observability, security, and reliable database migration practices.

## 7. Evolution

The modular monolith is the initial architecture.

Future architectural changes will be based on measurable requirements such as:

- Scaling bottlenecks.
- Independent deployment needs.
- Operational isolation.
- Module ownership.
- Reliability requirements.
- Traffic patterns.

Microservices will not be introduced solely for architectural fashion.