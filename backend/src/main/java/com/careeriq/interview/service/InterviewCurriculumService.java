package com.careeriq.interview.service;

import com.careeriq.interview.dto.LearningContentDto;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class InterviewCurriculumService {

    public record SubsectionDef(String id, String title, String category, String difficulty, int orderIndex) {
        public SubsectionDef(String id, String title, String category, int orderIndex) {
            this(id, title, category, "Mid", orderIndex);
        }
    }

    public record CuratedQuestion(
            String questionText,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correctOption,
            String explanation
    ) {}

    private final Map<String, Map<String, List<SubsectionDef>>> categoryDifficultySubsections = new LinkedHashMap<>();
    private final Map<String, List<SubsectionDef>> categorySubsections = new LinkedHashMap<>();
    private final Map<String, SubsectionDef> subsectionsById = new HashMap<>();

    public InterviewCurriculumService() {
        initCurriculum();
    }

    private void initCurriculum() {
        // =========================================================================
        // 1. ANGULAR (Entry: 10, Mid: 12, Senior: 11 -> Total: 33)
        // =========================================================================
        registerCategoryDifficulty("Angular", "Entry", List.of(
                "Angular Fundamentals",
                "Components and Templates",
                "Data Binding",
                "Directives",
                "Pipes",
                "Dependency Injection",
                "Services",
                "Routing Basics",
                "Forms Fundamentals",
                "Introduction to HTTP Client"
        ));
        registerCategoryDifficulty("Angular", "Mid", List.of(
                "Advanced Components",
                "Lifecycle Hooks",
                "RxJS Observables and Subjects",
                "Reactive Forms and Validation",
                "Route Guards and Resolvers",
                "HTTP Interceptors",
                "Lazy Loading",
                "Change Detection",
                "Angular Signals",
                "Component Communication",
                "Error Handling",
                "Unit Testing"
        ));
        registerCategoryDifficulty("Angular", "Senior", List.of(
                "Angular Application Architecture",
                "Advanced Change Detection Optimization",
                "Advanced RxJS Patterns",
                "State Management Architecture",
                "Micro-Frontend Architecture",
                "Server-Side Rendering and Hydration",
                "Performance Profiling",
                "Scalable Component Design",
                "Advanced Security Practices",
                "Large-Scale Angular Application Testing",
                "Architecture and Design Decisions"
        ));

        // =========================================================================
        // 2. DATA STRUCTURES AND ALGORITHMS (Entry: 10, Mid: 12, Senior: 10 -> Total: 32)
        // =========================================================================
        registerCategoryDifficulty("Data Structures and Algorithms", "Entry", List.of(
                "Time and Space Complexity (Big-O Notation)",
                "Arrays and Memory Contiguity",
                "String Manipulation and Two Pointers",
                "Singly and Doubly Linked Lists",
                "Stacks and LIFO Operations",
                "Queues, Deques, and FIFO Operations",
                "Hash Maps and Hash Sets Fundamentals",
                "Linear and Binary Search",
                "Elementary Sorting (Bubble, Insertion, Selection)",
                "Basic Recursion Fundamentals"
        ));
        registerCategoryDifficulty("Data Structures and Algorithms", "Mid", List.of(
                "Divide and Conquer (Merge Sort and Quick Sort)",
                "Binary Trees and Tree Traversals (Inorder, Preorder, Postorder)",
                "Binary Search Trees and Balancing",
                "Heaps, Priority Queues, and Top-K Elements",
                "Breadth-First Search (BFS) and Level Order Traversal",
                "Depth-First Search (DFS) and Backtracking",
                "Sliding Window Technique",
                "Two Pointer Optimal Traversals",
                "Fast and Slow Pointers (Cycle Detection)",
                "Greedy Algorithms and Interval Scheduling",
                "Dynamic Programming: 1D Memoization and Tabulation",
                "Bit Manipulation and Bitmasking"
        ));
        registerCategoryDifficulty("Data Structures and Algorithms", "Senior", List.of(
                "Advanced Dynamic Programming (2D, Knapsack, and Bitmask DP)",
                "Graph Shortest Path Algorithms (Dijkstra, Bellman-Ford, Floyd-Warshall)",
                "Topological Sorting and Dependency Resolution",
                "Disjoint Set Union (Union-Find) with Path Compression and Rank",
                "Monotonic Stacks and Queues Optimization",
                "Tries, Prefix Trees, and Auto-Complete Engines",
                "Segment Trees, Fenwick Trees, and Range Query Optimization",
                "String Matching Algorithms (KMP and Rabin-Karp)",
                "Strongly Connected Components (Tarjan and Kosaraju)",
                "Space-Time Tradeoffs, Cache Locality, and Hard Algorithmic Puzzles"
        ));

        // =========================================================================
        // 3. JAVA 21 (Entry: 10, Mid: 12, Senior: 10 -> Total: 32)
        // =========================================================================
        registerCategoryDifficulty("Java 21", "Entry", List.of(
                "Java Fundamentals, Data Types and Control Flow",
                "Object-Oriented Principles (Encapsulation and Abstraction)",
                "Classes, Objects and Constructors",
                "Inheritance, Polymorphism and Method Overriding",
                "Interfaces, Default Methods and Abstract Classes",
                "Checked and Unchecked Exception Handling",
                "Java Collections: List, Set, and Map Basics",
                "Generics and Type Safety",
                "String, StringBuilder and Memory Pool",
                "Package Structure, Access Modifiers, and JAR Packaging"
        ));
        registerCategoryDifficulty("Java 21", "Mid", List.of(
                "Java 8+ Streams API and Collectors",
                "Lambda Expressions and Method References",
                "Functional Interfaces (Predicate, Function, Consumer, Supplier)",
                "Java 21 Records, Immutability, and Compact Constructors",
                "Sealed Classes, Interfaces, and Exhaustive Type Hierarchies",
                "Java 21 Sequenced Collections (SequencedCollection, SequencedMap)",
                "Modern Switch Expressions and Pattern Matching",
                "Multithreading, Thread Lifecycle, and Runnable/Callable",
                "ExecutorService and Thread Pools",
                "CompletableFuture and Asynchronous Pipelines",
                "Modern Java File I/O (NIO.2) and Resource Management",
                "JVM Memory Model (Stack vs Heap and String Interning)"
        ));
        registerCategoryDifficulty("Java 21", "Senior", List.of(
                "Java 21 Virtual Threads Internals and Continuation Queues",
                "Structured Concurrency and Scoped Values (JEP 453, JEP 446)",
                "Low-Latency Garbage Collectors (ZGC, Shenandoah, and G1 Tuning)",
                "Advanced Memory Profiling, Heap Dumps, and Leak Detection",
                "Java Memory Model, volatile, happens-before, and CAS Primitives",
                "Lock-Free Data Structures and StampedLock vs ReentrantLock",
                "Foreign Function and Memory API (Project Panama)",
                "JVM JIT Compilation, Tiered Compilation, and Bytecode Inlining",
                "ClassLoader Internals, Dynamic Bytecode, and Java Agents",
                "High-Throughput Concurrency and Zero-Allocation Systems"
        ));

        // =========================================================================
        // 4. POSTGRESQL (Entry: 10, Mid: 12, Senior: 10 -> Total: 32)
        // =========================================================================
        registerCategoryDifficulty("PostgreSQL", "Entry", List.of(
                "Relational Database Concepts and ACID Properties",
                "PostgreSQL Data Types and Schema Definition (DDL)",
                "Basic SELECT, WHERE, ORDER BY, and LIMIT Queries",
                "Aggregate Functions (COUNT, SUM, AVG, MIN, MAX) and GROUP BY",
                "Filtering Aggregates with HAVING",
                "INNER JOIN and LEFT/RIGHT OUTER JOIN",
                "Primary Keys, Foreign Keys, and Unique Constraints",
                "INSERT, UPDATE, and DELETE (DML Operations)",
                "Basic Indexing Concepts (Single-Column B-Trees)",
                "Database Views and Simple Aliases"
        ));
        registerCategoryDifficulty("PostgreSQL", "Mid", List.of(
                "Multi-Table Complex Joins and Self Joins",
                "Correlated and Non-Correlated Subqueries",
                "Common Table Expressions (CTEs)",
                "Analytical Window Functions (ROW_NUMBER, RANK, DENSE_RANK, LEAD, LAG)",
                "Composite Indexes and Covering Indexes (INCLUDE Clause)",
                "Partial Indexes and Expression-Based Indexes",
                "Transaction Management (COMMIT, ROLLBACK, SAVEPOINT)",
                "Transaction Isolation Levels (Read Committed, Repeatable Read, Serializable)",
                "Database Functions and Stored Procedures (PL/pgSQL)",
                "Triggers and Event-Driven Logic",
                "EXPLAIN Query Execution Analysis",
                "JSONB Storage, Operators, and Indexing"
        ));
        registerCategoryDifficulty("PostgreSQL", "Senior", List.of(
                "EXPLAIN ANALYZE and Buffer Statistics Deep Dive",
                "High-Performance Index Architectures (GIN, GiST, BRIN, and Bloom)",
                "Full-Text Search and Vector Embeddings (pgvector)",
                "Table Partitioning Strategies (Range, List, and Hash Partitioning)",
                "Distributed Sharding and Foreign Data Wrappers (postgres_fdw)",
                "Deadlock Detection, Lock Contention, and Row-Level Locking (FOR UPDATE NOWAIT)",
                "Write-Ahead Logging (WAL), Checkpoints, and Vacuum/Autovacuum Tuning",
                "Connection Pooling Architecture and PgBouncer Tuning",
                "Streaming Replication, Logical Replication, and High-Availability Clustering",
                "Zero-Downtime Schema Migrations, Blue-Green Rollouts, and Point-In-Time Recovery"
        ));

        // =========================================================================
        // 5. SPRING BOOT (Entry: 10, Mid: 12, Senior: 10 -> Total: 32)
        // =========================================================================
        registerCategoryDifficulty("Spring Boot", "Entry", List.of(
                "Spring Framework Core Concepts and Inversion of Control (IoC)",
                "Dependency Injection with @Component, @Service, and @Autowired",
                "Spring Boot Starters and Opinionated Auto-Configuration",
                "Creating REST Controllers with @RestController and @GetMapping",
                "Handling Request Parameters, Path Variables, and Request Bodies",
                "Spring Boot Application Properties and YAML Configuration",
                "Basic Spring Data JPA Repositories (CrudRepository, JpaRepository)",
                "Entity Definition with @Entity, @Id, and @Table",
                "Basic DTO Mapping and Data Transfer",
                "Packaging and Running Spring Boot Applications (mvn spring-boot:run)"
        ));
        registerCategoryDifficulty("Spring Boot", "Mid", List.of(
                "Advanced Request Validation with Hibernate Validator (@Valid, Custom Constraints)",
                "Global Exception Handling with @RestControllerAdvice and ProblemDetail (RFC 7807)",
                "Spring Data JPA Query Methods and Derived Queries",
                "Entity Relationships (@OneToMany, @ManyToOne, @ManyToMany, Cascading)",
                "Resolving the N+1 Query Problem with EntityGraphs and JOIN FETCH",
                "Declarative Transactions with @Transactional (Propagation and Rollback Rules)",
                "Pagination, Sorting, and Dynamic Filtering with Pageable",
                "Profiles and Multi-Environment Configurations (@Profile)",
                "Logging Architecture with SLF4J, Logback, and Structured JSON",
                "Testing Spring Boot Services with @SpringBootTest and @MockBean",
                "Testing Web Layer with MockMvc and @WebMvcTest",
                "Flyway Database Migrations and Schema Versioning"
        ));
        registerCategoryDifficulty("Spring Boot", "Senior", List.of(
                "Production Health, Readiness, and Liveness with Spring Boot Actuator",
                "Observability, Metrics, and Distributed Tracing with Micrometer and OpenTelemetry",
                "High-Performance Spring Data JPA Specifications and Criteria API",
                "Authoring Custom Spring Boot Starters and Auto-Configurations (@Conditional)",
                "Event-Driven Architectures with Spring Application Events and Kafka/RabbitMQ",
                "Non-Blocking Reactive Programming with Spring WebFlux and Project Reactor",
                "Caching Architectures with Spring Cache, Redis, and Distributed Eviction",
                "Microservice Decomposition, Service Discovery, and API Gateways (Spring Cloud)",
                "Resilience Patterns with Resilience4j (Circuit Breakers, Rate Limiters, Bulkheads)",
                "Cloud-Native Packaging, GraalVM Native Images, and Kubernetes Deployment"
        ));

        // =========================================================================
        // 6. SPRING SECURITY (Entry: 10, Mid: 12, Senior: 10 -> Total: 32)
        // =========================================================================
        registerCategoryDifficulty("Spring Security", "Entry", List.of(
                "Security Fundamentals: Authentication vs Authorization",
                "Default Security Filter Chain Behavior and Form Login",
                "Password Hashing Principles and Salt Generation",
                "BCryptPasswordEncoder Configuration",
                "In-Memory UserDetailsService Configuration",
                "Basic SecurityFilterChain Configuration (SecurityConfig)",
                "URL-Based Authorization Patterns (permitAll vs authenticated)",
                "Basic Roles and Authorities (hasRole vs hasAuthority)",
                "Cross-Origin Resource Sharing (CORS) Basics",
                "Cross-Site Request Forgery (CSRF) Fundamentals"
        ));
        registerCategoryDifficulty("Spring Security", "Mid", List.of(
                "Database-Backed Authentication with Custom UserDetailsService",
                "JWT Token Generation, Claims Encoding, and HMAC-SHA256 Signing",
                "Stateless Session Management (SessionCreationPolicy.STATELESS)",
                "OncePerRequestFilter for JWT Verification and Header Parsing",
                "SecurityContext, SecurityContextHolder, and Authentication Object",
                "Role-Based Access Control (RBAC) and Hierarchical Roles",
                "Method-Level Security with @PreAuthorize, @PostAuthorize, and SpEL",
                "Custom AuthenticationEntryPoint and AccessDeniedHandler",
                "Refresh Token Rotation and Blacklisting Mechanisms",
                "CORS Configuration for Single-Page Applications (Angular Integration)",
                "Securing REST APIs against Common OWASP Top 10 Vulnerabilities",
                "Integration Testing with Spring Security Test (@WithMockUser, @WithUserDetails)"
        ));
        registerCategoryDifficulty("Spring Security", "Senior", List.of(
                "OAuth2 Resource Server with JWT Validation and JWKS Endpoint",
                "Identity Provider Integration (Keycloak, Okta, and Google Identity)",
                "Single Sign-On (SSO) with OpenID Connect (OIDC) Protocols",
                "Multi-Factor Authentication (MFA / 2FA) and TOTP Generation",
                "Distributed Rate Limiting and Brute Force Defense with Redis Token Bucket",
                "Fine-Grained Attribute-Based Access Control (ABAC) and Domain Permissions",
                "Mutual TLS (mTLS) and Zero-Trust Microservice Inter-Service Communication",
                "Security Filter Chain Ordering, DelegatingFilterProxy, and Filter Optimization",
                "Asymmetric Cryptography (RSA/ECDSA Keypairs) and Key Rotation Architectures",
                "Threat Modeling, Pen-Testing Defense, and Automated Vulnerability Auditing"
        ));

        // =========================================================================
        // 7. SYSTEM DESIGN (Entry: 10, Mid: 12, Senior: 10 -> Total: 32)
        // =========================================================================
        registerCategoryDifficulty("System Design", "Entry", List.of(
                "Client-Server Architecture and HTTP/HTTPS Fundamentals",
                "Stateless vs Stateful Applications",
                "Vertical Scaling (Scale Up) vs Horizontal Scaling (Scale Out)",
                "Functional vs Non-Functional Requirements",
                "High Availability, Fault Tolerance, and Single Points of Failure (SPOF)",
                "Load Balancing Fundamentals (Round Robin, Least Connections, IP Hash)",
                "Caching Fundamentals (Browser, CDN, and Application-Level Caching)",
                "Relational vs Non-Relational (NoSQL) Databases",
                "Latency vs Throughput (Measuring Performance)",
                "Basic System Metrics (QPS, TPS, Concurrent Users)"
        ));
        registerCategoryDifficulty("System Design", "Mid", List.of(
                "Load Balancer Architectures (L4 Transport vs L7 Application Layer)",
                "Cache-Aside, Read-Through, Write-Through, and Write-Behind Caching",
                "Cache Eviction Policies (LRU, LFU, FIFO) and Cache Stampede / Penetration",
                "Database Replication (Primary-Replica, Read Replicas, Replication Lag)",
                "Database Sharding and Horizontal Partitioning Strategies",
                "Asynchronous Messaging with Message Queues (RabbitMQ, SQS)",
                "Event-Driven Architecture and Pub/Sub Messaging",
                "Microservices vs Monoliths: Tradeoffs and Decomposition",
                "API Gateway Patterns (Routing, Rate Limiting, SSL Termination)",
                "The CAP Theorem (Consistency, Availability, Partition Tolerance)",
                "Consistency Models (Strong Consistency vs Eventual Consistency)",
                "Centralized Logging, Metrics, and Distributed Tracing (ELK, Prometheus, Grafana)"
        ));
        registerCategoryDifficulty("System Design", "Senior", List.of(
                "Distributed Caching at Scale with Redis Cluster and Consistent Hashing",
                "High-Throughput Event Streaming with Apache Kafka (Partitioning, Consumer Groups)",
                "Distributed Transactions and Saga Pattern (Orchestration vs Choreography)",
                "Distributed Locking with Redlock, Zookeeper, and Lease Mechanisms",
                "Two-Phase Commit (2PC), Paxos, and Raft Consensus Protocols",
                "Rate Limiting Algorithms (Token Bucket, Leaky Bucket, Sliding Window Log)",
                "High Availability Architecture: Multi-Region Active-Active and Disaster Recovery",
                "Resilient Service Mesh (Envoy, Istio, Circuit Breaking, Backpressure)",
                "Designing High-Scale Systems: URL Shortener, Chat Platform, Payment Gateway",
                "Global Data Partitioning, Geo-DNS, Anycast Routing, and Chaos Engineering"
        ));
    }

    private void registerCategoryDifficulty(String categoryName, String difficulty, List<String> titles) {
        categoryDifficultySubsections
                .computeIfAbsent(categoryName, k -> new LinkedHashMap<>())
                .computeIfAbsent(difficulty, k -> new ArrayList<>());

        List<SubsectionDef> diffList = categoryDifficultySubsections.get(categoryName).get(difficulty);
        List<SubsectionDef> allCatList = categorySubsections.computeIfAbsent(categoryName, k -> new ArrayList<>());

        for (int i = 0; i < titles.size(); i++) {
            String title = titles.get(i);
            String id = slugify(categoryName + "-" + difficulty + "-" + title);
            SubsectionDef def = new SubsectionDef(id, title, categoryName, difficulty, i + 1);
            diffList.add(def);
            allCatList.add(def);
            subsectionsById.put(id, def);
            // Backward-compatible index aliases
            subsectionsById.put(slugify(categoryName + "-" + title), def);
            subsectionsById.put(slugify(title), def);
        }
    }

    public static String slugify(String input) {
        if (input == null) return "";
        return input.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    public List<String> getCategories() {
        return new ArrayList<>(categoryDifficultySubsections.keySet());
    }

    public List<SubsectionDef> getSubsectionsForCategoryAndDifficulty(String category, String difficulty) {
        String diff = normalizeDifficulty(difficulty);
        Map<String, List<SubsectionDef>> diffMap = categoryDifficultySubsections.get(category);
        if (diffMap != null && diffMap.containsKey(diff)) {
            return diffMap.get(diff);
        }
        // Fallback to Mid or first available list
        if (diffMap != null && diffMap.containsKey("Mid")) {
            return diffMap.get("Mid");
        }
        return categorySubsections.getOrDefault(category, Collections.emptyList());
    }

    public List<SubsectionDef> getSubsectionsForCategory(String category) {
        return getSubsectionsForCategoryAndDifficulty(category, "Mid");
    }

    public List<SubsectionDef> getAllSubsectionsForCategory(String category) {
        return categorySubsections.getOrDefault(category, Collections.emptyList());
    }

    public SubsectionDef getSubsection(String subsectionIdOrTitle) {
        if (subsectionIdOrTitle == null) return null;
        SubsectionDef def = subsectionsById.get(subsectionIdOrTitle);
        if (def != null) return def;
        String slug = slugify(subsectionIdOrTitle);
        return subsectionsById.get(slug);
    }

    public int getTotalSubsectionsCount() {
        return categorySubsections.values().stream().mapToInt(List::size).sum();
    }

    public int getTotalSubsectionsCount(String difficulty) {
        String diff = normalizeDifficulty(difficulty);
        int total = 0;
        for (Map<String, List<SubsectionDef>> diffMap : categoryDifficultySubsections.values()) {
            if (diffMap.containsKey(diff)) {
                total += diffMap.get(diff).size();
            }
        }
        return total;
    }

    public int getCategorySubsectionsCount(String category, String difficulty) {
        return getSubsectionsForCategoryAndDifficulty(category, difficulty).size();
    }

    private String normalizeDifficulty(String diff) {
        if (diff == null || diff.isBlank()) return "Mid";
        String lower = diff.trim().toLowerCase();
        if (lower.startsWith("ent")) return "Entry";
        if (lower.startsWith("sen")) return "Senior";
        return "Mid";
    }

    public LearningContentDto buildLearningContent(SubsectionDef def, String difficulty, boolean learningCompleted, boolean quizCompleted, int bestQuizScore, int attemptsCount, int remainingAttempts) {
        String title = def.title();
        String cat = def.category();
        String diff = def.difficulty() != null ? def.difficulty() : normalizeDifficulty(difficulty);

        String intro;
        String explanation;
        List<String> keyConcepts;
        String practicalExamples;
        List<String> realWorldUseCases;
        List<String> commonInterviewQuestions;
        List<String> importantMistakes;
        List<String> keyTakeaways;

        if ("Entry".equalsIgnoreCase(diff)) {
            intro = String.format("Foundational guide to %s in %s (Entry Level). This module covers fundamental definitions, core syntax rules, mental models, and introductory interview questions.", title, cat);
            explanation = String.format("""
                    Mastering %s establishes the essential foundation for software engineering within %s ecosystems.
                    At the Entry level, the objective is to understand core declarations, terminology, and standard execution flow, building confidence with fundamental design patterns.

                    Core Fundamentals:
                    - Basic syntax, semantics, and standard conventions for %s.
                    - Deterministic component lifecycle, state flow, and input/output parameters.
                    - Avoiding standard beginner pitfalls such as mutable state leaks and unhandled null values.
                    - Writing readable, cleanly scoped code that adheres to standard community guidelines.
                    """, title, cat, title);
            keyConcepts = List.of(
                    String.format("Core Primitives and Syntax of %s", title),
                    String.format("Fundamental execution lifecycle in %s", cat),
                    "Input validation, basic error handling, and parameter typing",
                    "Writing simple, testable methods and predictable data models"
            );
            practicalExamples = String.format("""
                    In day-to-day development, %s is used to structure localized components and endpoints.
                    For example, beginners implement %s to handle user inputs, process straightforward requests, and maintain reliable localized state within single services or view components.
                    """, title, title);
            realWorldUseCases = List.of(
                    String.format("Building core user interfaces or service endpoints using %s", title),
                    "Transforming raw input parameters into structured, type-safe representations",
                    "Standard CRUD operations and clean service layer abstractions"
            );
            commonInterviewQuestions = List.of(
                    String.format("What is %s and why is it used in %s?", title, cat),
                    String.format("Can you explain the basic syntax and lifecycle of %s?", title),
                    String.format("What is the difference between %s and related fundamental patterns?", title)
            );
            importantMistakes = List.of(
                    "Neglecting null-safety checks and throwing unhandled NullPointerExceptions or runtime crashes.",
                    "Hardcoding configuration values directly in business logic instead of using properties or parameters.",
                    "Failing to understand the difference between primitive values and object references."
            );
            keyTakeaways = List.of(
                    String.format("Mastering %s establishes the groundwork for advanced %s patterns.", title, cat),
                    "Focus on simplicity, explicit naming conventions, and clean unit testing.",
                    "Always verify expected inputs and handle edge cases gracefully."
            );
        } else if ("Senior".equalsIgnoreCase(diff)) {
            intro = String.format("Senior architectural deep-dive into %s in %s. This module examines low-level runtime internals, high-throughput scaling, concurrency models, zero-downtime operations, and failure recovery trade-offs.", title, cat);
            explanation = String.format("""
                    At the Senior / Staff level, %s requires evaluating trade-offs across distributed boundaries, memory overhead, thread safety, and execution throughput.
                    You must demonstrate an understanding of framework internals, kernel-level optimizations, resource pooling, and incident mitigation strategies under extreme load.

                    Architectural Deep-Dive:
                    - Mechanical Sympathy: CPU cache-line alignment, allocation rates, non-blocking lockless concurrency, and Garbage Collection pauses.
                    - Distributed Consistency: State synchronization, eventual consistency models, idempotent retries, and network partition resiliency.
                    - Observability & Telemetry: Distributed tracing, custom Micrometer metrics, saturation alerts, and production memory heap dump analysis.
                    - High Availability: Multi-region active-active deployments, backpressure propagation, and graceful failover strategies.
                    """, title, cat);
            keyConcepts = List.of(
                    String.format("Low-level runtime internals and memory footprint of %s", title),
                    "Lock-free synchronization, atomic primitives, and thread safety guarantees",
                    "Backpressure propagation, queue saturation mitigation, and circuit breaking",
                    "Telemetry instrumentation: p99 latency profiling, heap flamegraphs, and distributed traces"
            );
            practicalExamples = String.format("""
                    In multi-tenant, mission-critical financial or high-volume streaming platforms, %s is tuned to sustain tens of thousands of requests per second.
                    Architects configure custom thread pool executors, optimize connection pools, implement circuit breakers, and enforce zero-allocation patterns to prevent JVM GC pauses and container thrashing.
                    """, title);
            realWorldUseCases = List.of(
                    String.format("Global scale distributed processing pipelines leveraging %s", title),
                    "High-frequency financial settlement systems demanding deterministic sub-millisecond p99 latencies",
                    "Resilient microservice mesh architectures with auto-healing and automated canary traffic routing"
            );
            commonInterviewQuestions = List.of(
                    String.format("How does %s perform under heavy thread contention and memory pressure? What tools would you use to profile it?", title),
                    String.format("What architectural compromises arise when scaling %s across distributed nodes, and how do you guarantee data consistency?", title),
                    String.format("Describe a production incident where %s degraded system availability, and detail your post-mortem remediation.", title)
            );
            importantMistakes = List.of(
                    "Introducing hidden thread synchronization bottlenecks that serialize concurrent requests.",
                    "Assuming network calls or distributed locks are instant, leading to cascading thread pool starvation.",
                    "Failing to establish p99 latency SLOs, timeouts, and circuit breakers against third-party dependencies."
            );
            keyTakeaways = List.of(
                    String.format("Senior-level mastery of %s means designing for failure, observable latency, and horizontal scalability.", title),
                    "Optimize based on empirical profiling and flamegraphs rather than premature intuition.",
                    "Ensure every critical path has fallback resilience, circuit breakers, and idempotency guarantees."
            );
        } else {
            // Mid Level (Default)
            intro = String.format("Enterprise engineering guide to %s in %s (Mid Level). This guide covers essential enterprise concepts, clean architecture patterns, production trade-offs, and practical interview scenarios.", title, cat);
            explanation = String.format("""
                    Understanding %s is vital for production-grade software engineering in %s ecosystems.
                    At the Mid level, interviewers evaluate your ability to apply idiomatic patterns, manage state and lifecycle transitions cleanly, write robust tests, and diagnose common performance issues.

                    Core Architecture:
                    - Separation of concerns between domain logic, data persistence, and interface layers.
                    - Deterministic state management, transactional boundaries, and lifecycle control.
                    - Robust error handling, comprehensive unit/integration testing, and maintainable abstractions.
                    """, title, cat);
            keyConcepts = List.of(
                    String.format("Core Primitives & Enterprise Semantics of %s", title),
                    String.format("%s lifecycle and execution pipeline in %s", title, cat),
                    "Thread safety considerations, transaction boundaries, and state isolation",
                    "Best practices for unit testing, mocking, and clean interface boundaries"
            );
            practicalExamples = String.format("""
                    In enterprise applications, %s is routinely applied in high-throughput services.
                    For example, when architecting a distributed processing pipeline, engineers rely on %s to ensure deterministic throughput, idempotent retries, and transactional integrity across boundaries.
                    """, title, title);
            realWorldUseCases = List.of(
                    String.format("Enterprise service implementation utilizing %s", title),
                    "State management and reactive communication across distributed or decoupled components",
                    "Optimizing execution latency and reducing database round-trips in cloud deployments"
            );
            commonInterviewQuestions = List.of(
                    String.format("How does %s operate in a multi-layered enterprise architecture?", title),
                    String.format("What are the key trade-offs between %s and alternative paradigms?", title),
                    String.format("Explain a scenario where improper use of %s caused performance degradation or unexpected side effects.", title)
            );
            importantMistakes = List.of(
                    "Assuming default framework configurations are optimal for high-throughput production environments.",
                    "Neglecting proper resource disposal, unsubscriptions, or connection pool exhaustion.",
                    "Failing to account for thread boundaries and non-blocking asynchronous execution models."
            );
            keyTakeaways = List.of(
                    String.format("%s forms the foundation for resilient %s systems.", title, cat),
                    "Always benchmark under production-like loads before committing architectural decisions.",
                    "Enforce strict boundary validation, observability logging, and automated unit/integration testing."
            );
        }

        String codeSnippet = generateCodeSnippet(cat, title, diff);

        return new LearningContentDto(
                def.id(),
                def.title(),
                def.category(),
                diff,
                intro,
                explanation,
                keyConcepts,
                practicalExamples,
                codeSnippet,
                realWorldUseCases,
                commonInterviewQuestions,
                importantMistakes,
                keyTakeaways,
                learningCompleted,
                quizCompleted,
                bestQuizScore,
                attemptsCount,
                remainingAttempts
        );
    }

    private String generateCodeSnippet(String category, String title, String difficulty) {
        String t = title != null ? title.toLowerCase() : "";
        String cat = category != null ? category.toLowerCase() : "";

        if (cat.contains("angular")) {
            if (t.contains("form")) {
                return """
                        @Component({
                          selector: 'app-user-form',
                          standalone: true,
                          imports: [ReactiveFormsModule, CommonModule],
                          template: `
                            <form [formGroup]="form" (ngSubmit)="onSubmit()">
                              <input formControlName="email" placeholder="Email" />
                              <button type="submit" [disabled]="form.invalid">Submit</button>
                            </form>
                          `
                        })
                        export class UserFormComponent {
                          private readonly fb = inject(NonNullableFormBuilder);
                          readonly form = this.fb.group({
                            email: ['', [Validators.required, Validators.email]]
                          });

                          onSubmit(): void {
                            if (this.form.valid) {
                              console.log('Form Value:', this.form.getRawValue());
                            }
                          }
                        }
                        """;
            } else if (t.contains("rx") || t.contains("observable")) {
                return """
                        @Injectable({ providedIn: 'root' })
                        export class JobSearchStreamService {
                          private final http = inject(HttpClient);
                          private final searchTerms$ = new Subject<string>();

                          readonly results$ = this.searchTerms$.pipe(
                            debounceTime(300),
                            distinctUntilChanged(),
                            switchMap(term => this.http.get<JobListing[]>(`/api/jobs?q=${term}`).pipe(
                              catchError(err => {
                                console.error('Search error:', err);
                                return of([]);
                              })
                            )),
                            shareReplay({ bufferSize: 1, refCount: true })
                          );

                          search(term: string): void {
                            this.searchTerms$.next(term);
                          }
                        }
                        """;
            } else if (t.contains("guard") || t.contains("route")) {
                return """
                        export const authGuard: CanActivateFn = (route, state) => {
                          const authService = inject(AuthService);
                          const router = inject(Router);

                          if (authService.isAuthenticated()) {
                            return true;
                          }
                          return router.createUrlTree(['/login'], {
                            queryParams: { returnUrl: state.url }
                          });
                        };
                        """;
            } else {
                return """
                        @Component({
                          selector: 'app-feature',
                          standalone: true,
                          changeDetection: ChangeDetectionStrategy.OnPush,
                          template: `
                            <div class="card">
                              <h3>{{ title() }}</h3>
                              <p>Count: {{ count() }} (Double: {{ doubleCount() }})</p>
                              <button (click)="increment()">Increment</button>
                            </div>
                          `
                        })
                        export class FeatureComponent {
                          readonly title = signal('Production Reactive Signal');
                          readonly count = signal(0);
                          readonly doubleCount = computed(() => this.count() * 2);

                          increment(): void {
                            this.count.update(c => c + 1);
                          }
                        }
                        """;
            }
        } else if (cat.contains("java")) {
            if (t.contains("virtual") || t.contains("thread") || t.contains("concurrency")) {
                return """
                        // Java 21 Structured Concurrency with Virtual Threads
                        Response handleRequest() throws ExecutionException, InterruptedException {
                            try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
                                Supplier<User> userTask = scope.fork(() -> fetchUser());
                                Supplier<List<Order>> ordersTask = scope.fork(() -> fetchOrders());

                                scope.join();           // Join both virtual threads
                                scope.throwIfFailed();  // Propagate if any failed

                                return new Response(userTask.get(), ordersTask.get());
                            }
                        }
                        """;
            } else if (t.contains("pattern") || t.contains("record") || t.contains("switch")) {
                return """
                        // Java 21 Record Patterns and Pattern Matching for switch
                        public sealed interface Shape permits Circle, Rectangle {}
                        public record Circle(double radius) implements Shape {}
                        public record Rectangle(double width, double height) implements Shape {}

                        public static double calculateArea(Shape shape) {
                            return switch (shape) {
                                case Circle(double r) when r > 0 -> Math.PI * r * r;
                                case Rectangle(double w, double h) when w > 0 && h > 0 -> w * h;
                                case null -> throw new IllegalArgumentException("Shape cannot be null");
                                default -> throw new IllegalArgumentException("Invalid dimensions");
                            };
                        }
                        """;
            } else if (t.contains("sequenced") || t.contains("collection")) {
                return """
                        // Java 21 Sequenced Collections
                        SequencedCollection<String> list = new ArrayList<>();
                        list.addFirst("Alpha");
                        list.addLast("Omega");

                        String first = list.getFirst(); // "Alpha"
                        String last = list.getLast();   // "Omega"

                        // Uniform reversed view without copying elements
                        SequencedCollection<String> reversed = list.reversed();
                        """;
            } else {
                return """
                        public record OrderEvent(String orderId, BigDecimal amount, Instant timestamp) {
                            public OrderEvent {
                                Objects.requireNonNull(orderId, "orderId must not be null");
                                if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                                    throw new IllegalArgumentException("Amount must be positive");
                                }
                            }
                        }

                        // Java 21 High-Throughput Processing with Virtual Threads
                        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                            IntStream.range(0, 10_000).forEach(i -> executor.submit(() -> {
                                OrderEvent event = new OrderEvent("ORD-" + i, BigDecimal.valueOf(99.99), Instant.now());
                                processEvent(event);
                            }));
                        }
                        """;
            }
        } else if (cat.contains("postgresql")) {
            if (t.contains("cte") || t.contains("recursive")) {
                return """
                        -- Recursive CTE: Traversing an Organizational Hierarchy
                        WITH RECURSIVE OrgHierarchy AS (
                            SELECT employee_id, manager_id, full_name, 1 AS depth
                            FROM employees
                            WHERE manager_id IS NULL
                            UNION ALL
                            SELECT e.employee_id, e.manager_id, e.full_name, oh.depth + 1
                            FROM employees e
                            INNER JOIN OrgHierarchy oh ON e.manager_id = oh.employee_id
                        )
                        SELECT * FROM OrgHierarchy ORDER BY depth, full_name;
                        """;
            } else if (t.contains("window")) {
                return """
                        -- Analytical Window Function: Top 3 Earners per Department
                        SELECT department_id, employee_id, salary,
                               DENSE_RANK() OVER (PARTITION BY department_id ORDER BY salary DESC) as rank
                        FROM salaries
                        QUALIFY rank <= 3;
                        """;
            } else {
                return """
                        -- Optimal B-Tree Composite Index with Partial Filter
                        CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_orders_customer_status
                        ON orders (customer_id, created_at DESC)
                        WHERE status IN ('PENDING', 'PROCESSING');

                        -- High Performance Query using Index Only Scan
                        EXPLAIN (ANALYZE, BUFFERS)
                        SELECT customer_id, count(*), sum(total_amount)
                        FROM orders
                        WHERE customer_id = 42 AND status = 'PENDING'
                        GROUP BY customer_id;
                        """;
            }
        } else if (cat.contains("spring security")) {
            if (t.contains("jwt") || t.contains("filter")) {
                return """
                        @Component
                        public class JwtAuthenticationFilter extends OncePerRequestFilter {
                            private final JwtTokenService jwtTokenService;
                            private final UserDetailsService userDetailsService;

                            @Override
                            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                                            FilterChain filterChain) throws ServletException, IOException {
                                String authHeader = request.getHeader("Authorization");
                                if (authHeader != null && authHeader.startsWith("Bearer ")) {
                                    String jwt = authHeader.substring(7);
                                    if (jwtTokenService.isTokenValid(jwt)) {
                                        String username = jwtTokenService.extractUsername(jwt);
                                        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                                        var authToken = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                                        SecurityContextHolder.getContext().setAuthentication(authToken);
                                    }
                                }
                                filterChain.doFilter(request, response);
                            }
                        }
                        """;
            } else {
                return """
                        @Configuration
                        @EnableWebSecurity
                        @EnableMethodSecurity
                        public class SecurityConfig {
                            @Bean
                            public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                                return http
                                    .csrf(AbstractHttpConfigurer::disable)
                                    .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                    .authorizeHttpRequests(auth -> auth
                                        .requestMatchers("/api/auth/**", "/actuator/health").permitAll()
                                        .anyRequest().authenticated()
                                    )
                                    .build();
                            }
                        }
                        """;
            }
        } else if (cat.contains("spring boot")) {
            if (t.contains("actuator") || t.contains("metric")) {
                return """
                        @Component
                        public class DatabaseHealthIndicator implements HealthIndicator {
                            private final DataSource dataSource;

                            public DatabaseHealthIndicator(DataSource dataSource) {
                                this.dataSource = dataSource;
                            }

                            @Override
                            public Health health() {
                                try (Connection conn = dataSource.getConnection()) {
                                    return Health.up().withDetail("database", "PostgreSQL 16 Connected").build();
                                } catch (SQLException ex) {
                                    return Health.down(ex).withDetail("error", "Database connection failed").build();
                                }
                            }
                        }
                        """;
            } else {
                return """
                        @RestController
                        @RequestMapping("/api/v1/orders")
                        @Validated
                        public class OrderController {
                            private final OrderService orderService;

                            public OrderController(OrderService orderService) {
                                this.orderService = orderService;
                            }

                            @PostMapping
                            @PreAuthorize("hasRole('ADMIN') or hasAuthority('SCOPE_order:write')")
                            public ResponseEntity<OrderDto> createOrder(@Valid @RequestBody OrderCreateRequest request) {
                                OrderDto created = orderService.processOrder(request);
                                return ResponseEntity.status(HttpStatus.CREATED).body(created);
                            }
                        }
                        """;
            }
        } else if (cat.contains("data structures")) {
            if (t.contains("trie") || t.contains("prefix")) {
                return """
                        public class Trie {
                            static class TrieNode {
                                final TrieNode[] children = new TrieNode[26];
                                boolean isEndOfWord = false;
                            }
                            private final TrieNode root = new TrieNode();

                            public void insert(String word) {
                                TrieNode curr = root;
                                for (char c : word.toCharArray()) {
                                    int idx = c - 'a';
                                    if (curr.children[idx] == null) curr.children[idx] = new TrieNode();
                                    curr = curr.children[idx];
                                }
                                curr.isEndOfWord = true;
                            }

                            public boolean startsWith(String prefix) {
                                TrieNode curr = root;
                                for (char c : prefix.toCharArray()) {
                                    int idx = c - 'a';
                                    if (curr.children[idx] == null) return false;
                                    curr = curr.children[idx];
                                }
                                return true;
                            }
                        }
                        """;
            } else if (t.contains("graph") || t.contains("dijkstra")) {
                return """
                        // Dijkstra's Shortest Path Algorithm (O((V + E) log V))
                        public int[] dijkstra(int n, List<List<int[]>> adj, int src) {
                            int[] dist = new int[n];
                            Arrays.fill(dist, Integer.MAX_VALUE);
                            dist[src] = 0;

                            PriorityQueue<int[]> pq = new PriorityQueue<>(Comparator.comparingInt(a -> a[1]));
                            pq.offer(new int[]{src, 0});

                            while (!pq.isEmpty()) {
                                int[] curr = pq.poll();
                                int u = curr[0], d = curr[1];
                                if (d > dist[u]) continue;

                                for (int[] edge : adj.get(u)) {
                                    int v = edge[0], weight = edge[1];
                                    if (dist[u] + weight < dist[v]) {
                                        dist[v] = dist[u] + weight;
                                        pq.offer(new int[]{v, dist[v]});
                                    }
                                }
                            }
                            return dist;
                        }
                        """;
            } else {
                return """
                        // Sliding Window Technique: Longest Substring Without Repeating Characters (O(N) time, O(min(N, M)) space)
                        public int lengthOfLongestSubstring(String s) {
                            int maxLength = 0;
                            Map<Character, Integer> lastSeen = new HashMap<>();
                            for (int right = 0, left = 0; right < s.length(); right++) {
                                char c = s.charAt(right);
                                if (lastSeen.containsKey(c)) {
                                    left = Math.max(left, lastSeen.get(c) + 1);
                                }
                                lastSeen.put(c, right);
                                maxLength = Math.max(maxLength, right - left + 1);
                            }
                            return maxLength;
                        }
                        """;
            }
        } else {
            // System Design
            if (t.contains("saga") || t.contains("transaction")) {
                return """
                        // Saga Orchestrator Pattern with Compensating Transactions
                        public class OrderSagaOrchestrator {
                            public void executeOrderSaga(Order order) {
                                try {
                                    paymentService.authorize(order);
                                    inventoryService.reserve(order);
                                    shippingService.schedule(order);
                                } catch (PaymentException ex) {
                                    // Step 1 failed, nothing to compensate
                                    orderService.markFailed(order);
                                } catch (InventoryException ex) {
                                    // Compensate step 1
                                    paymentService.refund(order);
                                    orderService.markFailed(order);
                                } catch (Exception ex) {
                                    // Compensate step 2 and 1
                                    inventoryService.release(order);
                                    paymentService.refund(order);
                                    orderService.markFailed(order);
                                }
                            }
                        }
                        """;
            } else {
                return """
                        // Distributed Cache-Aside (Lazy Loading) Pattern with Distributed Locking
                        public Order getOrder(String orderId) {
                            String cacheKey = "order:" + orderId;
                            Order order = cache.get(cacheKey);
                            if (order != null) return order;

                            try (AutoCloseable lock = distributedLock.acquire("lock:" + cacheKey, Duration.ofSeconds(5))) {
                                order = cache.get(cacheKey); // Double-check after lock
                                if (order != null) return order;

                                order = database.findOrder(orderId);
                                if (order != null) {
                                    cache.set(cacheKey, order, Duration.ofMinutes(15));
                                }
                            }
                            return order;
                        }
                        """;
            }
        }
    }

    public List<CuratedQuestion> getCuratedQuizQuestions(SubsectionDef def, String difficulty) {
        String title = def.title();
        String cat = def.category();
        String diff = def.difficulty() != null ? def.difficulty() : normalizeDifficulty(difficulty);

        List<CuratedQuestion> questions = new ArrayList<>();

        if ("Entry".equalsIgnoreCase(diff)) {
            // 10 Entry Level Questions (Syntax, fundamentals, basic conventions, beginner pitfalls)
            questions.add(new CuratedQuestion(
                    String.format("In introductory %s, what is the primary purpose of %s?", cat, title),
                    String.format("It provides the standard syntax and core functionality for %s.", title),
                    "It bypasses type safety and memory boundaries at runtime.",
                    "It automatically compiles bytecode directly into bare metal drivers.",
                    "It forces synchronous blocking on all network threads.",
                    "A",
                    String.format("%s establishes the fundamental primitives and standard declarations in %s.", title, cat)
            ));
            questions.add(new CuratedQuestion(
                    String.format("Which of the following is considered a standard beginner best practice when working with %s?", title),
                    "Writing clear, well-named variables and performing basic input validation.",
                    "Hardcoding database connection strings directly in presentation templates.",
                    "Suppressing all compiler warnings with unchecked suppressions.",
                    "Using global mutable static state across all files.",
                    "A",
                    "Input validation and clean naming conventions prevent common beginner bugs."
            ));
            questions.add(new CuratedQuestion(
                    String.format("When first learning %s, what is the expected default behavior upon initialization?", title),
                    "It initializes cleanly with standard scoped defaults or empty states.",
                    "It causes an immediate unrecoverable kernel panic.",
                    "It starts an unbounded background thread running forever.",
                    "It deletes previous log output on disk.",
                    "A",
                    String.format("Standard components in %s initialize predictably with well-defined default state.", cat)
            ));
            questions.add(new CuratedQuestion(
                    String.format("Which common beginner error occurs most frequently with %s?", title),
                    "NullPointerExceptions or undefined reference access due to missing initialization.",
                    "Overclocking the GPU shaders during text rendering.",
                    "Violating hardware memory cache-line alignment.",
                    "Exceeding maximum physical optical storage sector capacity.",
                    "A",
                    "Unchecked null references and uninitialized variables are the most frequent beginner pitfalls."
            ));
            questions.add(new CuratedQuestion(
                    String.format("What is the fundamental difference between %s and related basic primitives in %s?", title, cat),
                    String.format("%s is explicitly designed for its specific domain responsibility rather than generic storage.", title),
                    "There is no difference; they are exact bitwise synonyms.",
                    "One only runs on 32-bit hardware and the other on 64-bit.",
                    "One is deprecated while the other is proprietary.",
                    "A",
                    "Each primitive has distinct domain semantics and standard usage patterns."
            ));
            questions.add(new CuratedQuestion(
                    String.format("How should input validation be applied in basic %s implementations?", title),
                    "Validate required parameters before executing business logic, returning clear messages.",
                    "Ignore all inputs and assume client data is always safe.",
                    "Terminate the entire application server on invalid input.",
                    "Encode invalid inputs into raw hex strings.",
                    "A",
                    "Early validation of inputs prevents cascading errors down the call stack."
            ));
            questions.add(new CuratedQuestion(
                    String.format("Which testing approach is most appropriate for verifying basic %s functionality?", title),
                    "Writing straightforward unit tests checking expected outputs for given inputs.",
                    "Never testing code until customers report issues in production.",
                    "Manual testing only by printing variables to console.",
                    "Testing only once a year during maintenance windows.",
                    "A",
                    "Automated unit tests covering happy and edge paths are essential."
            ));
            questions.add(new CuratedQuestion(
                    String.format("In standard %s project layouts, where is %s typically declared or configured?", cat, title),
                    "In dedicated, modular files organized by feature or layer.",
                    "All concatenated into a single monolithic script on the desktop.",
                    "Inside binary DLL files compiled with C++.",
                    "Directly in system environment PATH variables.",
                    "A",
                    "Clean directory structure and separation of files makes code discoverable and maintainable."
            ));
            questions.add(new CuratedQuestion(
                    String.format("What is the advantage of using strong typing with %s?", title),
                    "Compile-time type checking detects errors before runtime execution.",
                    "It makes the compiled binary larger and slower.",
                    "It prevents other developers from reading your code.",
                    "It guarantees that network calls never fail.",
                    "A",
                    "Strong typing catches mismatched arguments, typos, and invalid states at compile time."
            ));
            questions.add(new CuratedQuestion(
                    String.format("What should an engineer do when encountering an error or warning in %s?", title),
                    "Read the stack trace or diagnostic message carefully to isolate the root cause.",
                    "Ignore the error and comment out the failing lines.",
                    "Reboot the development machine repeatedly.",
                    "Delete the git repository and start from scratch.",
                    "A",
                    "Reading error messages and diagnosing stack traces is a vital fundamental engineering skill."
            ));
        } else if ("Senior".equalsIgnoreCase(diff)) {
            // 10 Senior Level Questions (Internals, concurrency, latency profiling, distributed systems, incident triage)
            questions.add(new CuratedQuestion(
                    String.format("At a Senior/Staff level, what mechanical sympathy and memory allocation trade-offs govern %s under heavy load?", title),
                    "Cache-line padding to avoid false sharing, escape analysis to reduce heap allocations, and zero-copy buffers.",
                    "Disabling operating system virtual memory to force swap thrashing.",
                    "Rewriting all routines into single-threaded busy-wait polling loops.",
                    "Allocating large temporary objects inside the hottest loops to trigger GC more often.",
                    "A",
                    "Mechanical sympathy, allocation minimization, and CPU cache friendliness dictate high-throughput performance."
            ));
            questions.add(new CuratedQuestion(
                    String.format("How does %s maintain thread safety without introducing global lock contention or CPU starvation?", title),
                    "By leveraging lock-free atomic CAS operations, fine-grained striped locks, or immutable snapshot state.",
                    "By executing all requests sequentially on a single synchronized thread.",
                    "By spawning unbounded OS threads for every incoming byte.",
                    "By disabling interrupt flags at the kernel hypervisor level.",
                    "A",
                    "Lock-free algorithms and fine-grained striped locks prevent thread serialization and lock convoying."
            ));
            questions.add(new CuratedQuestion(
                    String.format("In a multi-region distributed system, how does %s address network partitions and eventual consistency?", title),
                    "By using conflict-free replicated data types (CRDTs), vector clocks, and idempotent replay pipelines.",
                    "By assuming network latency between remote cloud regions is zero milliseconds.",
                    "By throwing fatal runtime assertions and aborting all nodes simultaneously.",
                    "By converting all distributed calls into synchronous blocking RPCs with no timeout.",
                    "A",
                    "CRDTs, vector clocks, and idempotent reconciliations enable safe convergence across network partitions."
            ));
            questions.add(new CuratedQuestion(
                    String.format("What telemetry metrics and profiling flamegraphs are most diagnostic when profiling p99 latency spikes in %s?", title),
                    "Async-profiler CPU/allocation flamegraphs, GC pause histograms, thread pool queue depth, and lock hold times.",
                    "Average disk temperature and network adapter MAC address logs.",
                    "Counting total lines of code in the source repository.",
                    "Measuring the size of the application favicon in pixels.",
                    "A",
                    "Flamegraphs, GC pauses, lock contention, and queue saturation isolate p99 tail latency outliers."
            ));
            questions.add(new CuratedQuestion(
                    String.format("When designing for high availability, how should backpressure and circuit breaking be integrated with %s?", title),
                    "Fast-failure shed-load policies, reactive backpressure propagation, and graceful degraded fallbacks.",
                    "Unbounded in-memory queues that buffer requests until OutOfMemoryError occurs.",
                    "Infinite retry loops with zero delay against failing downstream services.",
                    "Silently dropping 90% of requests without logging or alerting.",
                    "A",
                    "Bounded queues, load shedding, and circuit breakers prevent cascading catastrophic system failures."
            ));
            questions.add(new CuratedQuestion(
                    String.format("How do low-level runtime internals (e.g. JVM memory barriers, bytecode JIT inlining, or V8 engine ticks) impact %s?", title),
                    "Volatile writes establish happens-before relationships via memory fences, and method inlining reduces call overhead.",
                    "The runtime interpreter interprets every instruction from disk without compilation.",
                    "All variables are automatically placed on CPU registers regardless of scope.",
                    "Hardware instruction pipelining is disabled to guarantee deterministic execution order.",
                    "A",
                    "Memory barriers and JIT inlining are fundamental runtime mechanisms governing concurrency and execution speed."
            ));
            questions.add(new CuratedQuestion(
                    String.format("How do you implement zero-downtime schema evolution and rollback safety when modifying %s?", title),
                    "Expand-and-contract (parallel run) pattern with backward-compatible migrations and feature flags.",
                    "Directly dropping production database columns during peak daytime traffic.",
                    "Taking the entire cluster offline for 8 hours every deployment.",
                    "Disabling all database constraints and primary keys in production.",
                    "A",
                    "Expand-contract migrations allow old and new application versions to run concurrently during rolling updates."
            ));
            questions.add(new CuratedQuestion(
                    String.format("In distributed event-driven systems, what idempotency mechanisms protect %s from duplicate processing?", title),
                    "Unique idempotency keys stored in an atomic store with deduplication windows and transactional outbox pattern.",
                    "Relying on network TCP packet headers to guarantee exactly-once business logic execution.",
                    "Assuming message brokers never redeliver messages upon consumer timeout.",
                    "Randomly ignoring every second message delivered by the consumer group.",
                    "A",
                    "The Transactional Outbox pattern paired with idempotency keys guarantees at-least-once transport with exactly-once effects."
            ));
            questions.add(new CuratedQuestion(
                    String.format("What are the severe anti-patterns of distributed state synchronization when scaling %s across clusters?", title),
                    "Distributed two-phase locks holding resources across network boundaries, causing cascading deadlock convoys.",
                    "Designing services to be completely stateless with decoupled data stores.",
                    "Using consistent hashing to partition cache traffic evenly across nodes.",
                    "Partitioning tables by tenant ID to prevent large query table scans.",
                    "A",
                    "Holding distributed locks across network boundaries kills horizontal scaling and creates severe deadlock vulnerabilities."
            ));
            questions.add(new CuratedQuestion(
                    String.format("How does a senior engineer conduct a post-mortem root cause analysis for an incident involving cascading failure in %s?", title),
                    "Correlate distributed trace spans, analyze timeline telemetry, identify the trigger and contributing factors, and establish blameless corrective actions.",
                    "Blame the junior engineer on call and revoke their production access.",
                    "Delete the incident logs to prevent management from auditing the failure.",
                    "Conclude that the cloud provider was at fault without investigating system metrics.",
                    "A",
                    "Rigorous post-mortems analyze distributed traces, metrics, and systemic contributing factors to prevent recurrence."
            ));
        } else {
            // 10 Mid Level Questions (Enterprise patterns, error handling, component interaction, testing, idiomatic design)
            questions.add(new CuratedQuestion(
                    String.format("In an enterprise architecture, what is the primary role and responsibility of %s in %s?", title, cat),
                    String.format("It encapsulates domain logic and provides clean declarative separation for %s.", title),
                    "It bypasses standard runtime constraints to execute privileged operating system calls directly.",
                    "It eliminates the requirement for compilation and type safety guarantees.",
                    "It automatically synchronizes state across disparate remote cloud regions without network overhead.",
                    "A",
                    String.format("%s is designed to provide structured, maintainable architecture and deterministic lifecycle management within %s.", title, cat)
            ));
            questions.add(new CuratedQuestion(
                    String.format("When implementing %s in a production service, which practice represents an anti-pattern?", title),
                    "Failing to release underlying resources, unregister observers, or handle timeout conditions.",
                    "Writing deterministic unit tests with mocked external boundaries.",
                    "Configuring explicit thread pool ceilings and connection timeouts.",
                    "Using immutable data structures to prevent shared mutable state bugs.",
                    "A",
                    "Neglecting resource cleanup, timeouts, and unsubscriptions is a classic anti-pattern leading to connection leaks and memory exhaustion."
            ));
            questions.add(new CuratedQuestion(
                    String.format("How does %s behave when accessed concurrently by multiple worker threads in %s?", title, cat),
                    "Thread safety depends on immutability and whether state is encapsulated or shared across thread boundaries.",
                    "Every invocation is automatically serialized via hardware-level spinlocks regardless of scope.",
                    "It will immediately throw a ConcurrentModificationException during class initialization.",
                    "It can only ever be invoked from the main UI or single dispatcher thread.",
                    "A",
                    "In enterprise frameworks, thread safety is governed by state encapsulation, scope (singleton vs prototype), and immutability."
            ));
            questions.add(new CuratedQuestion(
                    String.format("At a Mid level, what is the most effective technique to diagnose performance degradation related to %s?", title),
                    "Inspecting execution plans, allocation flamegraphs, and profiling CPU/memory bottlenecks under representative load.",
                    "Repeatedly restarting the application container until latency normalizes.",
                    "Disabling all logging and application security checks in production.",
                    "Converting all synchronous calls to static global singleton instances.",
                    "A",
                    "Profiling with allocation flamegraphs, APM metrics, and execution analysis provides objective root cause isolation."
            ));
            questions.add(new CuratedQuestion(
                    String.format("Scenario: A production incident occurs where %s fails during an upstream outage. What resilience pattern should be applied?", title),
                    "Circuit breaker with graceful degradation, bounded fallback, and exponential backoff retry.",
                    "Infinite loop retry without delay to ensure immediate recovery.",
                    "Silently swallowing all exceptions and returning an empty byte buffer.",
                    "Crashing the entire JVM process to trigger a Kubernetes node reboot.",
                    "A",
                    "Circuit breakers paired with graceful fallbacks prevent cascading failures during upstream outages."
            ));
            questions.add(new CuratedQuestion(
                    String.format("How does %s integrate with modern %s architectural standards?", title, cat),
                    "Through standard dependency injection, declarative annotations, and composable interfaces.",
                    "By writing low-level C assembly drivers into the framework kernel.",
                    "By relying on mutable global variables shared across packages.",
                    "By deprecating all functional programming and reactive stream abstractions.",
                    "A",
                    String.format("%s seamlessly integrates via standard DI containers, composable interfaces, and idiomatic %s conventions.", title, cat)
            ));
            questions.add(new CuratedQuestion(
                    String.format("Which of the following edge cases must be explicitly guarded against when working with %s?", title),
                    "Handling null or missing input payloads, unexpected network disconnections, and race conditions.",
                    "Running on a 64-bit multi-core operating system.",
                    "Having more than one user authenticated simultaneously.",
                    "Using UTF-8 string encoding in HTTP request headers.",
                    "A",
                    "Edge conditions including null inputs, network drops, and concurrent race conditions must always be guarded."
            ));
            questions.add(new CuratedQuestion(
                    String.format("What is the impact on horizontal scalability when deploying %s across containerized clusters?", title),
                    "Stateless design enables linear horizontal scaling; shared mutable in-memory state hinders scaling.",
                    "Stateless services cannot be scaled horizontally across multiple containers.",
                    "Horizontal scaling is strictly prohibited by the framework runtime specification.",
                    "All instances must share a single physical CPU core.",
                    "A",
                    "Stateless components scale horizontally with ease, whereas un-synchronized in-memory state introduces bottlenecks."
            ));
            questions.add(new CuratedQuestion(
                    String.format("What security consideration is paramount when exposing functionality governed by %s?", title),
                    "Enforcing least-privilege role-based access control, cryptographic verification, and strict input sanitization.",
                    "Hardcoding administrative API keys directly into public client JavaScript bundles.",
                    "Allowing unauthenticated wildcards in Cross-Origin Resource Sharing (CORS) headers.",
                    "Disabling HTTPS encryption to minimize transport-layer CPU serialization overhead.",
                    "A",
                    "Enforcing least privilege, token verification, and strict input validation is mandatory for application security."
            ));
            questions.add(new CuratedQuestion(
                    String.format("According to enterprise best practices, what makes an implementation of %s robust and maintainable?", title),
                    "Clean modular design, comprehensive automated test coverage, and clear separation of business logic from infrastructure.",
                    "Writing dense monolithic routines exceeding 2,000 lines without documentation.",
                    "Coupling presentation templates directly to internal SQL database schema models.",
                    "Ignoring compiler warnings and static analysis vulnerability reports.",
                    "A",
                    "Modular architecture, clean abstractions, and high test coverage guarantee long-term system maintainability."
            ));
        }

        return questions;
    }
}
