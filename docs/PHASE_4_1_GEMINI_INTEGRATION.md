# CareerIQ — Phase 4.1: Google Gemini AI Integration & Core AI Architecture

## 1. Architecture Overview

Phase 4.1 introduces real Artificial Intelligence capabilities into CareerIQ through native integration with the **Google Gemini API** (`v1beta`). Built on **Java 21 LTS** and **Spring Boot 3.3.5**, the AI core architecture establishes a secure, modular, and resilient foundation for subsequent AI features across CareerIQ (such as automated resume enhancement, ATS matching analysis, and tailored interview preparation).

```
[ Angular 21 Client ]
         │
         │  (JWT Authenticated /api/ai/**)
         ▼
[ Spring Boot 3.3.5 Backend ]
  ├── AiController (REST API Endpoints)
  ├── AiExceptionHandler (RFC 7807 Categorized Error Responses)
  ├── AiProperties (Spring Boot @ConfigurationProperties)
  ├── GeminiConfig (Custom RestClient with JdkClientHttpRequestFactory)
  ├── GeminiService (Gemini REST Client, Retries & Fallbacks)
  └── AiPromptService (Centralized System Personas & Sanitization)
         │
         │  (HTTPS POST + x-goog-api-key Header)
         ▼
[ Google Generative AI API (v1beta) ]
  └── models/gemini-3.5-flash:generateContent
```

---

## 2. Key Architectural Decisions & Components

### 2.1 HTTP Client & Transport Layer
- **Spring Boot `RestClient`**: Leverages Spring Boot 3.3's modern fluent HTTP client. Avoids heavyweight third-party SDKs, keeping the build lean and avoiding dependency conflicts.
- **`JdkClientHttpRequestFactory`**: Configured with explicit connection timeouts (10 seconds) and read timeouts (30 seconds) to prevent thread starvation under network latency.
- **Header-Based Authentication**: Sends `x-goog-api-key: {GEMINI_API_KEY}` in the HTTP request headers instead of query parameters, preventing accidental leakage in access logs, proxies, or traces.

### 2.2 Model Selection & Discovery
- **Default Production Model**: `gemini-3.5-flash`
  - Validated live against Google Generative Language API.
  - Sub-second roundtrip latency for rapid interactive suggestions.
  - High context window and low latency profile.
- **Model Versioning Compatibility**: Fully compatible with `gemini-3.8-flash`. Older/legacy models (`gemini-1.5-flash`, `gemini-2.5-flash`) return HTTP 404 for new Google AI Studio projects.
- **Configurability**: Configurable via `GEMINI_MODEL` environment variable without code recompilation.

### 2.3 Resilient Error Handling & Retry Policies
- Categorized domain errors via `AiErrorCategory`:
  - `AI_NOT_CONFIGURED`: Missing API key. Application boots normally; returns HTTP 503 or 400.
  - `AI_PROVIDER_UNAVAILABLE`: Network failure or Google service disruption (HTTP 502).
  - `AI_RATE_LIMITED` / `AI_QUOTA_EXCEEDED`: API quota reached (HTTP 429).
  - `AI_REQUEST_TIMEOUT`: Gemini call exceeded configured read timeout (HTTP 504).
  - `AI_REQUEST_INVALID`: Empty prompt or invalid parameters (HTTP 400).
  - `AI_RESPONSE_INVALID`: Safety policy blocking or malformed response (HTTP 502).
- **Transient Failure Retries**: Automatic exponential backoff retry for transient 5xx or network transport issues (up to 1 retry for normal requests, 0 for pings). Non-transient errors (401, 403, 429) fail immediately without wasteful retries.

### 2.4 Graceful Degradation (Zero-Crash Guarantee)
If `GEMINI_API_KEY` is absent or blank:
- The Spring Boot application starts normally and binds to port 8080 without exceptions.
- It logs a clear warning: `Gemini API key is not configured. Real AI features will be unavailable.`
- Calling `/api/ai/status` safely returns `configured: false` and `connectionStatus: "NOT_CONFIGURED"`.
- Calling generation endpoints cleanly returns `AI_NOT_CONFIGURED` with HTTP 503 instead of unhandled NullPointerExceptions.

---

## 3. Endpoints Specification

All endpoints are hosted under `/api/ai` and require valid JWT authentication.

### 3.1 Get AI Service Status
- **Method**: `GET /api/ai/status`
- **Description**: Returns provider metadata, configuration state, active model name, masked API key info, and connection status.
- **Response Example**:
```json
{
  "provider": "Google Gemini",
  "configured": true,
  "model": "gemini-3.5-flash",
  "connectionStatus": "CONFIGURED_VERIFIED",
  "lastCheckedAt": "2026-10-31T16:00:00Z",
  "maskedKey": "AQ.Ab...6WQ",
  "message": "Google Gemini API connection verified and operational."
}
```

### 3.2 Validate Gemini Connection
- **Method**: `POST /api/ai/validate-connection`
- **Description**: Executes a minimal fixed test prompt (`Respond with exactly: PONG`) to verify end-to-end network connectivity, API key validity, and model readiness.
- **Response**: Returns updated `AiStatusResponse` with status `CONFIGURED_VERIFIED` or throws categorized `AiException`.

### 3.3 Generate AI Completion
- **Method**: `POST /api/ai/generate`
- **Request Body**:
```json
{
  "prompt": "Optimize this bullet point: Built REST APIs using Spring Boot",
  "taskType": "RESUME_OPTIMIZATION",
  "context": "Target role: Senior Backend Engineer",
  "temperature": 0.7,
  "maxOutputTokens": 1024
}
```
- **Response Body**:
```json
{
  "generatedText": "Architected high-throughput RESTful microservices using Spring Boot 3 and Java 21, reducing response latencies by 35% across critical transactional flows.",
  "provider": "Google Gemini",
  "model": "gemini-3.5-flash",
  "executionTimeMs": 382,
  "promptTokens": 18,
  "completionTokens": 28,
  "totalTokens": 46,
  "finishReason": "STOP",
  "createdAt": "2026-10-31T16:05:00Z"
}
```

---

## 4. Centralized System Personas & Prompt Engineering

`AiPromptService` manages dedicated system instructions tailored to career optimization tasks:

1. **`GENERAL`**: Expert career strategist, technical recruiter, and ATS specialist.
2. **`RESUME_OPTIMIZATION`**: Resume editor focused on quantifiable business impact, strong action verbs, and the Google XYZ / STAR framework.
3. **`JOB_ANALYSIS`**: Senior technical recruiter extracting core technical proficiencies, soft skills, seniority indicators, and hidden prerequisites.
4. **`INTERVIEW_PREP`**: Senior engineering director providing mock interview questions, structured STAR answers, and evaluation criteria.
5. **`ATS_SCORING`**: ATS parsing algorithm analyzing semantic keyword overlap, missing proficiencies, and resume alignment score.

---

## 5. Frontend Diagnostics & Sandbox Panel

Located in `frontend/src/app/pages/settings/settings.component.ts`:
- **Purple-to-Blue Header**: "Google Gemini AI Intelligence" with animated icon and active model tag.
- **Live Status Badges**:
  - `AI Connected` (green `#34d399`)
  - `Checking...` (yellow `#fbbf24`)
  - `Not Configured` (gray `#94a3b8`)
  - `Unavailable` (rose `#fb7185`)
- **Active Diagnostics Specs**: Provider, model name, masked API key, roundtrip latency in ms.
- **One-Click Connection Test**: Sends validation ping and displays roundtrip response time.
- **Preset Test Chips**:
  - *Optimize Resume*: Injects sample bullet point and target role.
  - *Analyze Job*: Injects sample Senior Java Developer JD excerpt.
  - *Interview Prep*: Injects prompt for Senior Backend Engineer behavioral questions.
- **Interactive Sandbox**:
  - Task type selector dropdown.
  - Context input.
  - Prompt textarea.
  - "Generate with Gemini" action button with loading spinner.
- **Rich Response Viewer**:
  - Formatted generated response with scrollable container.
  - Metadata pills: Provider, Model, Execution Time, Total Tokens (Prompt + Completion).
  - One-click "Copy to Clipboard" with toast feedback.
  - Descriptive error alert cards explaining issues if a call fails.

---

## 6. Environment Configuration

Create or update your `.env` or set system environment variables:

```bash
# Required for real AI calls
GEMINI_API_KEY=your_gemini_api_key_here

# Optional overrides (defaults provided)
GEMINI_MODEL=gemini-3.5-flash
GEMINI_BASE_URL=https://generativelanguage.googleapis.com
GEMINI_CONNECT_TIMEOUT_MS=10000
GEMINI_READ_TIMEOUT_MS=30000
```

---

## 7. Verification & Test Suite Summary

### Backend Tests
- `com.careeriq.ai.controller.AiControllerTest`: 5 tests covering status, validate-connection, generate, validation errors, and rate-limiting error mapping.
- `com.careeriq.ai.service.GeminiServiceTest`: 6 tests covering configuration detection, mock REST response parsing, token metadata extraction, 401 handling, and 429 rate limiting.
- **Total Backend Tests**: **59 passed, 0 failures, 0 errors**.

### Frontend Tests & Bundle
- `frontend/src/app/core/services/ai.service.spec.ts`: Unit tests validating `getAiStatus()`, `validateConnection()`, and `generate()`.
- **Angular Production Build**: 0 errors (`Application bundle generation complete`).
