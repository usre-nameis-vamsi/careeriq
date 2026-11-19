-- CareerIQ Database Phase 3 Schema
-- Migration: V3__phase3_core_schema.sql
-- Target Database: careeriq_db (PostgreSQL)

-- 1. Extend Users table for Authentication
ALTER TABLE users ADD COLUMN IF NOT EXISTS password VARCHAR(255);

-- 2. Extend Resumes table with optional User association
ALTER TABLE resumes ADD COLUMN IF NOT EXISTS user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_resumes_user_id ON resumes(user_id);

-- 3. Jobs Management Table
CREATE TABLE IF NOT EXISTS jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    title VARCHAR(255) NOT NULL,
    company VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    required_skills TEXT,
    preferred_skills TEXT,
    location VARCHAR(255),
    employment_type VARCHAR(100) DEFAULT 'Full-time',
    experience_level VARCHAR(100) DEFAULT 'Mid-Senior',
    salary_range VARCHAR(100),
    application_url VARCHAR(500),
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    match_score INT DEFAULT 85,
    posted_date TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_jobs_company ON jobs(company);
CREATE INDEX IF NOT EXISTS idx_jobs_status ON jobs(status);
CREATE INDEX IF NOT EXISTS idx_jobs_employment_type ON jobs(employment_type);
CREATE INDEX IF NOT EXISTS idx_jobs_created_at ON jobs(created_at DESC);

-- 4. Saved / Bookmarked Jobs
CREATE TABLE IF NOT EXISTS saved_jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    saved_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saved_jobs_user_job UNIQUE (user_id, job_id)
);

CREATE INDEX IF NOT EXISTS idx_saved_jobs_user ON saved_jobs(user_id);

-- 5. ATS Match Analyses Table
CREATE TABLE IF NOT EXISTS match_analyses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    resume_id BIGINT REFERENCES resumes(id) ON DELETE SET NULL,
    job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    job_title VARCHAR(255) NOT NULL,
    company_name VARCHAR(255),
    job_description TEXT NOT NULL,
    resume_content TEXT NOT NULL,
    overall_score INT NOT NULL,
    technical_score INT NOT NULL,
    keyword_score INT NOT NULL,
    experience_score INT NOT NULL,
    matched_skills TEXT,
    missing_skills TEXT,
    missing_keywords TEXT,
    strengths TEXT,
    weaknesses TEXT,
    recommendations TEXT,
    suggested_bullets TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_match_analyses_user ON match_analyses(user_id);
CREATE INDEX IF NOT EXISTS idx_match_analyses_created_at ON match_analyses(created_at DESC);

-- 6. Application Pipeline Management Table
CREATE TABLE IF NOT EXISTS applications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    resume_id BIGINT REFERENCES resumes(id) ON DELETE SET NULL,
    company_name VARCHAR(255) NOT NULL,
    job_title VARCHAR(255) NOT NULL,
    job_url VARCHAR(500),
    current_stage VARCHAR(50) NOT NULL DEFAULT 'APPLIED',
    application_date TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expected_salary VARCHAR(100),
    recruiter_contact VARCHAR(255),
    notes TEXT,
    next_follow_up_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_applications_user ON applications(user_id);
CREATE INDEX IF NOT EXISTS idx_applications_stage ON applications(current_stage);
CREATE INDEX IF NOT EXISTS idx_applications_created_at ON applications(created_at DESC);

-- 7. Application Stage Transition History
CREATE TABLE IF NOT EXISTS application_history (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
    from_stage VARCHAR(50),
    to_stage VARCHAR(50) NOT NULL,
    note TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_history_application ON application_history(application_id);

-- 8. Technical Interview Questions Bank
CREATE TABLE IF NOT EXISTS interview_questions (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(100) NOT NULL,
    difficulty VARCHAR(50) NOT NULL,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    explanation TEXT,
    code_snippet TEXT,
    key_points TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_interview_category ON interview_questions(category);
CREATE INDEX IF NOT EXISTS idx_interview_difficulty ON interview_questions(difficulty);

-- 9. User Bookmarked Questions
CREATE TABLE IF NOT EXISTS bookmarked_questions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    question_id BIGINT NOT NULL REFERENCES interview_questions(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_bookmarked_user_question UNIQUE (user_id, question_id)
);

CREATE INDEX IF NOT EXISTS idx_bookmarked_questions_user ON bookmarked_questions(user_id);

-- 10. User Interview Learning Progress
CREATE TABLE IF NOT EXISTS user_interview_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    question_id BIGINT NOT NULL REFERENCES interview_questions(id) ON DELETE CASCADE,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    last_reviewed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_interview_progress UNIQUE (user_id, question_id)
);

CREATE INDEX IF NOT EXISTS idx_interview_progress_user ON user_interview_progress(user_id);

-- 11. Initial Curated Interview Questions
INSERT INTO interview_questions (category, difficulty, question, answer, explanation, key_points, code_snippet)
VALUES
(
  'Java 21',
  'Intermediate',
  'What are Virtual Threads (Project Loom) in Java 21, and how do they differ from Platform Threads?',
  'Virtual threads are lightweight implementations of java.lang.Thread managed by the JVM rather than the OS kernel. Millions of virtual threads can run concurrently on a handful of OS carrier threads, eliminating thread-per-request blocking bottlenecks.',
  'Traditional platform threads wrap OS threads and consume ~1MB of stack memory each, limiting a standard JVM to a few thousand threads. Virtual threads carry minimal overhead (~several hundred bytes) and unmount from their carrier thread when performing blocking I/O (e.g. database query, socket read), enabling high-throughput server architecture.',
  'Managed by JVM, not OS kernel; Cheap creation and disposal; Unmount during blocking I/O; Replaces reactive complexity with clean synchronous code',
  'try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {\n    IntStream.range(0, 10_000).forEach(i -> executor.submit(() -> {\n        Thread.sleep(Duration.ofSeconds(1));\n        return i;\n    }));\n}'
),
(
  'Java 21',
  'Advanced',
  'Explain Record Patterns and Pattern Matching for switch introduced in Java 21.',
  'Record patterns deconstruct record instances directly in pattern-matching expressions, allowing type testing and component extraction in a single, concise, and null-safe step.',
  'Pattern matching for switch supports exhaustive type discrimination without manual casting or chains of instanceof checks. If a sealed hierarchy is evaluated, the compiler verifies all subtypes are handled.',
  'Exhaustiveness checking on sealed hierarchies; Direct component deconstruction; Null handling in switch cases; Type-safe elimination of boilerplate casts',
  'public String formatMessage(Object obj) {\n    return switch (obj) {\n        case UserProfile(var user, var role, var exp, _) -> "User " + user.getEmail() + " (" + role + ", " + exp + " yrs)";\n        case String s -> "Raw string: " + s;\n        case null -> "Empty payload";\n        default -> "Unknown object: " + obj;\n    };\n}'
),
(
  'Spring Boot',
  'Intermediate',
  'How does Spring Boot 3 manage transactional boundaries and rollback behavior in @Transactional?',
  'Spring creates a runtime AOP proxy around @Transactional methods. When a method executes, Spring intercepts the call, starts or joins a transaction via PlatformTransactionManager, and commits upon successful return. By default, it rolls back only on unchecked exceptions (RuntimeException and Error).',
  'To roll back on checked exceptions, use rollbackFor = Exception.class. Transactions called internally within the same class (self-invocation) bypass the AOP proxy and will not be transactional unless AspectJ bytecode weaving or self-injection is used.',
  'Proxy-based AOP interceptor; Default rollback on RuntimeException & Error; propagation = Propagation.REQUIRED is default; Internal calls bypass transactional proxies',
  '@Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)\npublic void updateApplicationStage(Long id, String stage) {\n    Application app = appRepo.findById(id).orElseThrow();\n    app.setCurrentStage(stage);\n    historyRepo.save(new ApplicationHistory(app, stage));\n}'
),
(
  'Spring Boot',
  'Advanced',
  'What are the performance implications of Spring Data JPA N+1 query problem, and how do you resolve it?',
  'The N+1 problem occurs when fetching an entity with lazy relationships triggers 1 query for the parent entity plus N additional queries for each child relationship during iteration.',
  'Resolutions include: 1) Using @EntityGraph or JOIN FETCH in JPQL to eager-fetch needed relations in 1 query; 2) Using DTO projections to query only required columns; 3) Setting default_batch_fetch_size to batch child loading into IN (?, ?, ...) clauses.',
  'Root cause: lazy loading inside loops; Solution 1: JOIN FETCH in custom JPQL; Solution 2: @EntityGraph(attributePaths = {...}); Solution 3: Spring Data Projections',
  '@Query("SELECT a FROM Application a LEFT JOIN FETCH a.history WHERE a.user.id = :userId")\nList<Application> findAllWithHistory(@Param("userId") Long userId);'
),
(
  'PostgreSQL',
  'Intermediate',
  'How do B-Tree and GIN indexes differ in PostgreSQL, and when should you use GIN for text/JSON search?',
  'B-Tree is the default index for scalar values (numbers, dates, strings) supporting equality and range scans (<, <=, =, >=, >). GIN (Generalized Inverted Index) is designed for composite items like text search documents, arrays, and JSONB keys/values.',
  'In CareerIQ, candidate skills (e.g. TEXT or arrays) and resume extracted text benefit greatly from GIN indexes with pg_trgm (trigram) or to_tsvector for fast substring and full-text keyword searches.',
  'B-Tree: 1-to-1 mapping for scalar equality/range; GIN: 1-to-many inverted index for elements inside items; GIN excels in JSONB @> and full-text @@ queries; GIN write cost is higher due to inverted index updating',
  'CREATE EXTENSION IF NOT EXISTS pg_trgm;\nCREATE INDEX idx_resumes_skills_gin ON resumes USING gin (skills gin_trgm_ops);\n-- Enables lightning fast ILIKE searches:\nSELECT * FROM resumes WHERE skills ILIKE ''%Spring Boot%'';'
),
(
  'PostgreSQL',
  'Advanced',
  'What is MVCC (Multi-Version Concurrency Control) in PostgreSQL, and how does VACUUM work?',
  'PostgreSQL implements MVCC by retaining previous versions of modified or deleted rows (tuples) using xmin and xmax transaction IDs. This ensures readers never block writers and writers never block readers.',
  'When a row is updated, a new row version is inserted and the old row is marked as dead. Dead tuples consume disk space until the VACUUM process reclaims them for future use. Autovacuum automatically triggers based on dead tuple percentage thresholds.',
  'Readers and writers do not block each other; Dead tuples created on UPDATE and DELETE; VACUUM reclaims dead tuple slots; Autovacuum prevents table bloat and updates query planner statistics',
  '-- Check table dead tuples and bloat:\nSELECT relname, n_dead_tup, n_live_tup, last_vacuum, last_autovacuum\nFROM pg_stat_user_tables\nWHERE relname = ''resumes'';'
),
(
  'Spring Security',
  'Intermediate',
  'Explain the stateless JWT authentication workflow in Spring Security 6 / Spring Boot 3.',
  'In stateless JWT authentication, the client submits credentials to /api/auth/login. Upon successful validation by AuthenticationManager, the backend issues a signed JSON Web Token containing claims and an expiration time.',
  'On subsequent requests, the client attaches Authorization: Bearer <token>. A custom OncePerRequestFilter (JwtAuthenticationFilter) intercepts the request, verifies the HMAC-SHA256 signature, parses user details, and populates SecurityContextHolder.getContext().setAuthentication(...).',
  'No HTTP sessions stored on server; Client sends Authorization header; Custom OncePerRequestFilter validates token; Populates SecurityContextHolder with UsernamePasswordAuthenticationToken',
  'var auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());\nauth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));\nSecurityContextHolder.getContext().setAuthentication(auth);'
),
(
  'System Design',
  'Advanced',
  'How would you design a distributed ATS resume scoring pipeline handling 100,000 uploads daily?',
  '1) Ingestion: Spring Boot REST API receives multipart PDF/DOCX and streams directly to object storage (S3/MinIO), generating a UUID and storing metadata in PostgreSQL with status PENDING.\n2) Asynchronous Queue: A message (resume_id, storage_uri) is published to Kafka/RabbitMQ.\n3) Worker Pool: Worker pods consume messages, extract text using PDFBox, compute semantic embeddings or rule-based match scores, and update PostgreSQL status to COMPLETED.\n4) Caching & Search: Frequently searched skills and candidate records are indexed in PostgreSQL GIN / OpenSearch.',
  'Decoupling ingestion from heavy text extraction prevents HTTP request timeouts, isolates PDFBox CPU spikes from client-facing services, and allows workers to scale horizontally based on queue depth.',
  'Decoupled upload from extraction via message broker; S3 for durable blob storage; PostgreSQL for relational state & tracking; Horizontal worker autoscaling based on queue lag',
  '// Producer:\nkafkaTemplate.send("resume-extraction-topic", new ResumeProcessEvent(resume.getId(), fileStorageName));'
),
(
  'Angular',
  'Intermediate',
  'What are the advantages of Angular standalone components and Zoneless change detection in Angular 21?',
  'Standalone components eliminate NgModule boilerplate, simplifying module boundaries, tree-shaking, and lazy loading. Zoneless change detection replaces Zone.js with reactive primitives (Signals, RxJS) and explicit markForCheck, significantly improving runtime performance and reducing bundle sizes.',
  'CareerIQ uses standalone components throughout its architecture. Components declare their own imports (CommonModule, ReactiveFormsModule, RouterLink) directly in the @Component decorator.',
  'No NgModule declarations needed; Fine-grained reactivity and direct lazy loading; Reduced bundle size without zone.js overhead; Clean dependency injection with inject() function',
  '@Component({\n  selector: "app-jobs",\n  standalone: true,\n  imports: [CommonModule, ReactiveFormsModule, RouterLink],\n  templateUrl: "./jobs.component.html"\n})\nexport class JobsComponent {\n  private jobService = inject(JobService);\n}'
),
(
  'Data Structures and Algorithms',
  'Intermediate',
  'How does an LRU (Least Recently Used) cache work, and how can it be implemented in Java in O(1) time?',
  'An LRU cache evicts the item that has not been accessed for the longest time when capacity is reached. To achieve O(1) time for both get() and put(), we combine a HashMap with a Doubly Linked List.',
  'The HashMap maps keys to Doubly Linked List nodes for O(1) lookup. The Doubly Linked List maintains access order: whenever an item is read or added, its node is moved to the head. When capacity is exceeded, the node at the tail is evicted.',
  'HashMap gives O(1) lookup; Doubly Linked List gives O(1) node removal and re-insertion at head; Java provides LinkedHashMap(capacity, loadFactor, true) with removeEldestEntry()',
  'class LRUCache<K, V> extends LinkedHashMap<K, V> {\n    private final int capacity;\n    public LRUCache(int capacity) {\n        super(capacity, 0.75f, true); // true = access-order\n        this.capacity = capacity;\n    }\n    @Override\n    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {\n        return size() > capacity;\n    }\n}'
);

-- 12. Seed Real Target Jobs
INSERT INTO jobs (title, company, description, required_skills, preferred_skills, location, employment_type, experience_level, salary_range, application_url, status, match_score)
VALUES
(
  'Senior Java Backend Engineer',
  'Stripe',
  'Build mission-critical payment processing APIs, settlement engines, and microservices supporting global financial transactions. Collaborate with platform teams to maintain high throughput and zero-downtime PostgreSQL persistence.',
  'Java 21, Spring Boot 3, PostgreSQL, Distributed Systems, REST APIs, Maven',
  'Kafka, Docker, Kubernetes, Flyway, Redis',
  'Bengaluru / Remote',
  'Remote',
  'Senior',
  '₹35L - ₹50L',
  'https://stripe.com/jobs',
  'ACTIVE',
  94
),
(
  'Full Stack Staff Architect',
  'Atlassian',
  'Architect end-to-end cloud applications powering enterprise collaboration tools. Drive architectural governance across Java backend microservices and high-performance Angular client applications.',
  'Java, Spring Data JPA, Hibernate, Angular, TypeScript, PostgreSQL',
  'System Design, Microservices, CI/CD, Flyway Migrations',
  'Hyderabad / Hybrid',
  'Hybrid',
  'Staff',
  '₹55L - ₹75L',
  'https://atlassian.com/careers',
  'ACTIVE',
  88
),
(
  'Cloud Infrastructure Systems Engineer',
  'Datadog',
  'Design high-throughput observability pipelines, distributed telemetry collectors, and resilient data storage engines handling billions of daily events.',
  'Java 21, High Throughput, PostgreSQL, REST APIs, Linux',
  'Go, Kafka, Docker, Kubernetes, AWS',
  'Remote',
  'Remote',
  'Senior',
  '$160k - $210k',
  'https://datadoghq.com/careers',
  'ACTIVE',
  91
),
(
  'Lead Software Engineer — Core Banking',
  'JPMorgan Chase',
  'Lead engineering initiatives developing resilient transactional banking services, distributed ledger reconciliation, and secure Spring Boot REST platforms.',
  'Java 21, Spring Boot, Spring Security, Hibernate, PostgreSQL, SQL Optimization',
  'OAuth2, Microservices, Event-Driven Architecture, JUnit 5',
  'Mumbai / Hybrid',
  'Hybrid',
  'Lead',
  '₹42L - ₹60L',
  'https://jpmorganchase.com/careers',
  'ACTIVE',
  92
);
