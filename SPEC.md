# Technical Specification: Tiza.ia Platform (v5)

## 1. Project Overview
- **Name:** Tiza.ia
- **Project Type:** Academic Project / Evolution of an Existing System (Brownfield).
- **Purpose:** SaaS web platform for educational leaders providing AI-assisted legal consultations.
- **Local Development Environment:** Linux (Ubuntu/Debian/Fedora), 16 GB RAM, Intel i7 processor.

---

## 2. Technical Constraints and Architecture
- **Architecture Pattern:** Decoupled modular monolith (single executable `.jar`).
- **Backend:** Java 17 or 21 (LTS) with Spring Boot 3.x and Maven.
- **Frontend:** HTML5, CSS3, and native JavaScript (`fetch`) served directly from `src/main/resources/static/` (no heavy JS frameworks like React or Angular).
- **UI/UX Visual Identity:** "Chalkboard" theme (matte dark green `#1e3a2f` background, chalk-white `#f4f6f4` typography, green accent buttons).
- **Persistence:** 
  - Local environment: In-memory H2 database with web console enabled (`/h2-console`, `jdbc:h2:mem:tizadb`).
  - Production environment: PostgreSQL.
- **Identity & Access Management (IAM):** Spring Security, BCrypt password hashing, and stateless JWT authentication.
- **Generative AI:** Google Gemini API integration via Spring Boot 3's `RestClient` using `GEMINI_API_KEY`.
- **Confidentiality:** At-rest encryption for legal queries and sensitive student/minor data using JPA `AttributeConverter` with AES-256-GCM.

---

## 3. Five Core Modules Breakdown
1. **Module 1 (AI Core):** REST endpoint to process legal prompts against Gemini and maintain contextual conversation memory.
2. **Module 2 (IAM):** Registration, login, JWT token issuance, and role-based access control (RBAC).
3. **Module 3 (UI/UX):** Chalkboard-themed split-view interface with query history sidebar, central chat feed, and prompt input box.
4. **Module 4 (Subscriptions & Billing):** Tiered plan modeling with webhook simulation endpoints (PCI compliance: zero card storage).
5. **Module 5 (Confidentiality):** Automatic AES-256 encryption in the database for query prompts and legal response content.

---

## 4. Assistant Interaction Guidelines
1. **Incremental Development:** Do not generate the entire system in one shot. Proceed milestone by milestone.
2. **Complete Source Files:** Provide the entire code for every file without omitting methods or using placeholder comments.
3. **Explicit File Paths:** Clearly specify the target file path within the project structure (e.g., `src/main/java/com/tiza/security/crypto/AesGcmEncryptor.java`).
4. **Linux CLI Commands:** Provide exact Maven and curl terminal commands to compile and verify.

---

## 5. Implementation Roadmap

- [x] **Milestone 1: Initial Scaffolding and Gemini Client (COMPLETED)**
  - Initial Spring Boot 3 setup with Maven (`pom.xml`).
  - `GEMINI_API_KEY` configuration in `application.yml`.
  - `GeminiClient` with `RestClient` verified via HTTP.

- [x] **Milestone 2: JPA Data Model, H2 Persistence, and Repositories (COMPLETED)**
  - `Usuario` and `Consulta` entities.
  - Spring Data JPA repositories.
  - In-memory H2 database (`jdbc:h2:mem:tizadb`) verified in `/h2-console`.

- [x] **Milestone 3: Spring Security, Authentication, and JWT (COMPLETED)**
  - Stateless `SecurityConfig`, `JwtAuthenticationFilter`, `JwtTokenProvider`.
  - `/api/auth/register` and `/api/auth/login` endpoints validated.

- [x] **Milestone 4: Interactive Chalkboard Static Frontend and History (COMPLETED)**
  - UI assets in `src/main/resources/static/` (`index.html`, `styles.css`, `app.js`) with chalkboard theme (`#1e3a2f`).
  - Auth flow persisting JWT in `localStorage`.
  - Sidebar query history (`GET /api/consultas`), chat feed, and prompt submission (`POST /api/chat`).

- [ ] **Milestone 5: Confidentiality and At-Rest AES-256-GCM Encryption (CURRENT)**
  - **Objective:** Ensure sensitive fields (`prompt` and `respuesta` in `Consulta` entity) are encrypted in the database at rest (RNF-02 / RNF-03) while remaining completely transparent to the Java application and web frontend.
  - **Cryptographic Component (`AesGcmEncryptor`):**
    - Algorithm: `AES/GCM/NoPadding` with a 256-bit key and random 12-byte IV (Nonce) per encryption operation.
    - Master key loaded via configuration property (`app.security.encryption.master-key` or environment variable, with a safe 32-byte default for local dev).
    - Payload format: Base64-encoded string combining `[IV (12 bytes) + Ciphertext + GCM Auth Tag]`.
  - **JPA AttributeConverter (`EncryptedStringConverter`):**
    - Implements `AttributeConverter<String, String>` annotated with `@Converter`.
    - `convertToDatabaseColumn`: Encrypts plain text before writing to the database column. Handles null/empty gracefully.
    - `convertToEntityAttribute`: Decrypts Base64 ciphertext into plain text when entities are retrieved from DB.
  - **Entity Integration:**
    - Annotate `prompt` and `respuesta` in `Consulta.java` with `@Convert(converter = EncryptedStringConverter.class)`.
  - **Technical Verification:**
    - Create a query from the UI or via `POST /api/chat`.
    - Verify plain text appears normally on the frontend and API responses.
    - Open H2 web console (`http://localhost:8080/h2-console`) and execute `SELECT id, prompt, respuesta FROM consultas;` to visually confirm values are stored as encrypted Base64 strings.
