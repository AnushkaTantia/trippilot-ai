# TripPilot AI — Backend Architecture

## 1. Purpose

This document defines the internal architecture, module boundaries, package organization, responsibilities, and dependency rules of the TripPilot AI backend.

It serves as the implementation reference for backend development.

## 2. Architecture Style

The backend follows a modular monolith architecture.

The application is deployed as one Spring Boot application while internally organized into domain-oriented modules.

Each module owns a specific business capability and should expose a clear interface to other modules.

The architecture aims to:

- Maintain separation of concerns.
- Keep business logic independent of controllers and external providers.
- Minimize coupling between modules.
- Enable independent testing of domain capabilities.
- Support future evolution and possible service extraction.

## 3. Root Package

The root package is:

`com.trippilot`

The Spring Boot application class resides at the root package to ensure component scanning covers all application modules.

## 4. Module Organization

The backend is organized into the following modules.

### 4.1 Common

Package:

`com.trippilot.common`

Responsibilities:

- Shared application configuration.
- Common exception handling.
- Standard API response structures where needed.
- Shared security infrastructure.
- Shared utilities only when genuinely cross-domain.
- Application-wide constants and conventions.

Common must not become a dumping ground for unrelated business logic.

### 4.2 Auth

Package:

`com.trippilot.auth`

Responsibilities:

- Registration.
- Login.
- Logout.
- Authentication token/session management.
- Password handling.
- Authentication-related workflows.
- Authentication DTOs and validation.

### 4.3 User

Package:

`com.trippilot.user`

Responsibilities:

- User account management.
- User profiles.
- Travel preferences.
- Profile updates.
- Account-related data management.
- User-specific preference management.

### 4.4 Trip

Package:

`com.trippilot.trip`

Responsibilities:

- Trip creation.
- Trip retrieval.
- Trip updates.
- Trip deletion.
- Trip ownership.
- Trip status and lifecycle.
- Trip-level metadata.
- Trip management workflows.

### 4.5 Destination

Package:

`com.trippilot.destination`

Responsibilities:

- Destination discovery.
- Destination information.
- Destination metadata.
- Destination recommendations.
- Destination selection workflows.

Live destination information must be obtained through appropriate providers when required.

### 4.6 Places

Package:

`com.trippilot.places`

Responsibilities:

- Place and attraction discovery.
- Place search.
- Place details.
- Place categorization.
- Place-related provider integration.
- Place information normalization.

### 4.7 Route

Package:

`com.trippilot.route`

Responsibilities:

- Route planning.
- Distance calculation through supported providers.
- Travel-time retrieval.
- Route-aware planning.
- Multi-stop route coordination.
- Transportation-mode handling.

### 4.8 Weather

Package:

`com.trippilot.weather`

Responsibilities:

- Weather-provider integration.
- Forecast retrieval.
- Weather information normalization.
- Weather-aware planning support.

### 4.9 Itinerary

Package:

`com.trippilot.itinerary`

Responsibilities:

- Itinerary generation workflow.
- Day-wise planning.
- Activity sequencing.
- Itinerary persistence.
- Itinerary editing.
- Itinerary revision.
- Itinerary validation.
- Itinerary versioning where required.

### 4.10 Budget

Package:

`com.trippilot.budget`

Responsibilities:

- Budget estimation.
- Cost categorization.
- Budget calculations.
- Budget summaries.
- Budget constraints.
- Budget-aware itinerary planning.

Budget estimates must clearly distinguish estimated values from confirmed prices.

### 4.11 AI

Package:

`com.trippilot.ai`

Responsibilities:

- AI orchestration.
- LLM integration.
- Prompt management.
- Structured AI outputs.
- Tool definitions and tool coordination.
- Model configuration.
- AI response validation.
- AI workflow management.
- AI failure handling.

The AI module coordinates approved capabilities but does not bypass domain rules, authorization, or validation.

### 4.12 Conversation

Package:

`com.trippilot.conversation`

Responsibilities:

- Conversation persistence.
- Conversation lifecycle.
- Message storage.
- Conversation history.
- Context construction.
- Conversational travel-planning workflows.

### 4.13 Recommendation

Package:

`com.trippilot.recommendation`

Responsibilities:

- Personalized recommendations.
- Preference-based ranking.
- Recommendation scoring.
- Recommendation workflows.
- Alternative suggestions.

### 4.14 Knowledge

Package:

`com.trippilot.knowledge`

Responsibilities:

- Knowledge ingestion workflows.
- Content processing.
- Chunking.
- Metadata management.
- Embedding generation coordination.
- Semantic retrieval.
- Retrieval evaluation.

Pinecone is used as the planned vector-search infrastructure.

Transactional application data remains in MySQL.

### 4.15 Document

Package:

`com.trippilot.document`

Responsibilities:

- Travel-document management workflows.
- Document metadata.
- Document assistance.
- Supported document-processing functionality.
- Document-related validation and storage coordination.

### 4.16 Booking

Package:

`com.trippilot.booking`

Responsibilities:

- Booking workflows supported by integrated providers.
- Booking records.
- Confirmation management.
- Booking status tracking.
- Cancellation and refund information workflows where supported.
- Provider booking integration coordination.

Booking or payment actions must require appropriate authorization and explicit user confirmation.

The system must not claim a booking is confirmed unless confirmation is obtained from the appropriate provider.

### 4.17 Expense

Package:

`com.trippilot.expense`

Responsibilities:

- Travel expense recording.
- Expense categorization.
- Trip expense tracking.
- Expense summaries.
- Budget-versus-actual analysis.

### 4.18 Notification

Package:

`com.trippilot.notification`

Responsibilities:

- Notification generation.
- Notification persistence.
- Notification delivery coordination.
- Reminders.
- Relevant travel updates.
- User notification preferences.

## 5. Internal Module Structure

Modules may use the following structure as appropriate:

- `controller` — REST endpoints and request handling.
- `service` — application workflows and business logic.
- `repository` — persistence access.
- `entity` — database entities.
- `dto` — request and response models.
- `mapper` — conversion between models.
- `config` — module-specific configuration.
- `client` — external-provider clients.
- `integration` — provider adapters and integration workflows.

Not every module must contain every package.

Packages should be introduced when actual functionality requires them rather than creating large numbers of empty packages.

## 6. Layer Responsibilities

### Controller Layer

Responsibilities:

- HTTP request handling.
- Request validation.
- Authentication-context access.
- Calling application services.
- Returning HTTP responses.

Controllers should not contain complex business logic.

### Service Layer

Responsibilities:

- Business workflows.
- Business-rule enforcement.
- Transaction coordination.
- Calling repositories.
- Coordinating other modules through defined interfaces.

### Repository Layer

Responsibilities:

- Database persistence.
- Query execution.
- Data retrieval and modification.

Repositories should not contain application orchestration logic.

### Entity Layer

Responsibilities:

- Persistence representation.
- Relationships.
- Database-level domain state.

Entities should not be directly exposed as API responses.

### DTO Layer

Responsibilities:

- API request models.
- API response models.
- Validation.
- Structured data transfer.

DTOs should be designed based on API needs rather than directly mirroring database entities.

## 7. Module Dependency Rules

### Rule 1 — Domain modules own their business logic

A module must not allow another module to directly manipulate its internal entities or repositories.

### Rule 2 — Prefer interfaces for cross-module communication

When one module needs functionality from another, communication should use clearly defined services or interfaces.

### Rule 3 — Avoid circular dependencies

Module A should not depend on Module B while Module B directly depends on Module A in an uncontrolled manner.

### Rule 4 — External integrations are isolated

External API calls should be isolated behind provider clients or adapters.

Business logic should not depend directly on provider-specific response formats.

### Rule 5 — Controllers are not cross-module integration points

Modules should communicate through application-level interfaces, not by calling another module's controller.

### Rule 6 — AI does not directly manipulate persistence

The AI orchestration layer invokes controlled application capabilities. Persistence and business operations remain under backend service control.

### Rule 7 — Security applies to every protected operation

Authentication alone is insufficient. Resource ownership and authorization must be checked for operations involving user-owned data.

## 8. External Integration Architecture

External integrations should be isolated through provider adapters.

The application should normalize provider-specific responses into internal models.

The integration layer should support:

- Connection timeouts.
- Read timeouts.
- Error handling.
- Retry policies where safe.
- Rate-limit handling.
- Provider-response validation.
- Logging and monitoring.
- API-key management.
- Caching where appropriate.

Provider integrations must not expose provider secrets to the frontend.

## 9. AI Tool Architecture

The AI layer may use controlled tools to access application capabilities.

Examples include:

- Search destinations.
- Search places.
- Retrieve weather.
- Calculate routes.
- Estimate budgets.
- Create itinerary proposals.
- Update itinerary proposals.
- Retrieve saved trips.

Tools must:

- Have typed inputs.
- Validate inputs.
- Respect user authorization.
- Have bounded execution.
- Return structured outputs.
- Handle failures explicitly.
- Avoid uncontrolled recursive tool execution.

The backend remains responsible for executing consequential operations.

## 10. Security Architecture

Security is implemented across the application.

Requirements include:

- Secure authentication.
- Password hashing.
- Token/session security.
- Authorization.
- User-resource ownership checks.
- Input validation.
- Rate limiting.
- Secure secret storage.
- Protection against unsafe AI tool execution.
- External-provider timeout and failure controls.
- Data minimization.
- Safe logging.
- Appropriate data retention.

Consequential actions such as booking, payment, or irreversible modifications require explicit confirmation and authorization.

## 11. Database Architecture

MySQL is the primary transactional database.

Database schema changes are managed using Flyway migrations.

Principles:

- Schema changes are version controlled.
- Migrations are forward-oriented and reviewed.
- Hibernate must not automatically modify production schemas.
- Entity relationships must be intentional.
- Appropriate indexes and constraints are required.
- User-owned data must have appropriate ownership relationships.
- Transactions should be applied to workflows requiring atomicity.

## 12. API Architecture

The backend exposes REST APIs.

API design principles:

- Consistent resource naming.
- Appropriate HTTP methods.
- Standard status codes.
- Validation.
- Structured error responses.
- Pagination where appropriate.
- Versioning strategy when required.
- OpenAPI documentation.
- Authentication and authorization enforcement.

## 13. Testing Strategy

Testing includes:

### Unit Tests

Test individual business components and calculations.

### Integration Tests

Test module interactions, database access, provider adapters, and persistence workflows.

### API Tests

Test request validation, response behavior, HTTP status codes, authentication, and authorization.

### AI Evaluation

Evaluate structured-output correctness, grounding, tool-selection behavior, failure handling, and quality of generated travel plans.

### End-to-End Tests

Test important complete user workflows from frontend through backend.

## 14. Observability

The backend will progressively incorporate:

- Structured logging.
- Health checks.
- Metrics.
- Tracing.
- Error monitoring.
- Provider latency monitoring.
- AI latency and cost monitoring.
- Application performance monitoring.

Sensitive data and secrets must not be written to logs.

## 15. Implementation Strategy

The backend will be implemented incrementally in dependency order.

Initial implementation priorities:

1. Project and architecture foundation.
2. Common configuration and API infrastructure.
3. Authentication.
4. User/profile management.
5. Trip management.
6. Place and destination integrations.
7. Route and weather integrations.
8. Itinerary management and generation.
9. Budget functionality.
10. AI orchestration and conversational planning.
11. Knowledge retrieval.
12. Additional product capabilities.
13. Production hardening.

This sequence defines implementation order, not feature reduction.

The complete TripPilot AI product scope remains the target.