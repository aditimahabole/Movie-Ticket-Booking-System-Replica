# Learning Log - BookMyEvent (Distributed Ticket Booking Platform)

## Project Idea
A scalable event/movie ticket booking platform (like BookMyShow) that handles flash-sale traffic without double-booking seats.

## Why it impresses interviewers (SDE-2)
- Real concurrency problem (2 users, 1 seat) -> distributed locking
- Microservices + event-driven architecture
- Caching, rate limiting, idempotency, retries, observability
- Fully containerized with Docker

## Tech Stack
Java 17, Spring Boot 3, Spring Data JPA, PostgreSQL, Redis, Kafka, Docker Compose, Spring Security + JWT, Swagger, JUnit + Testcontainers

## Roadmap
1. Spring Boot basics - User Service (REST, DI, layered architecture)
2. Database + JPA (entities, PostgreSQL, validation, exception handling)
3. Security (Spring Security, JWT, roles)
4. Event and Show Service (microservices, DTOs, pagination)
5. Docker (Dockerfile, docker-compose)
6. Redis (caching, distributed seat lock with TTL, rate limiting)
7. Booking Service (transactions, optimistic/pessimistic locking, idempotency)
8. Kafka (producers, consumers, topics, partitions)
9. Payment + Notification (Saga pattern, retries, dead-letter topics)
10. API Gateway (Spring Cloud Gateway)
11. Observability and Testing (Actuator, Testcontainers)
12. System Design doc (HLD, scaling, trade-offs)

## Architecture
Client -> API Gateway -> User / Event / Booking services -> PostgreSQL
Booking -> Redis (seat locks, cache) -> Kafka -> Payment -> Kafka -> Notification

---
## Progress Log

### Saturday, 31 October 2026, 09:50 AM
- Chose project: BookMyEvent
- Defined tech stack, 12-step roadmap, architecture
- Created this learning log
- Next: Step 1 - install JDK 17, Maven, Docker Desktop; create User Service

### Saturday, 31 October 2026 (Session 2)
- Verified tools: JDK 17.0.11, Maven 3.9.8 (Docker CLI not on PATH yet - needed at Step 5)
- Learning mode agreed: mix of YOU-WRITE (I give spec/hints) and AI-WRITES (with explanation)
- Generated user-service via Spring Initializr (web, data-jpa, validation, h2); compiles OK
- Concepts: Maven pom.xml, starters, parent POM, @SpringBootApplication, package structure
- Next: Step 1 - User entity, repository, service, controller (layered architecture)

### Saturday, 31 October 2026 (Session 3)
- Wrote User entity (@Entity, @Table, @Id, @GeneratedValue, @Column) and UserRepository (JpaRepository, derived query findByEmail)
- Lesson: annotations need imports (jakarta.persistence.*); Ctrl+Shift+O in Eclipse organizes imports
- Pending fixes in User: getters/setters, nullable=false on name/password, @PrePersist for createdAt
- Next: UserService + DTOs (request/response), password never returned in API

### Saturday, 31 October 2026 (Session 4)
- Added @PrePersist, nullable=false to User; created UserRequest and UserResponse records (DTO pattern)
- Lessons: validation annotations belong on REQUEST DTOs only; @NotBlank is for Strings (use @NotNull for others); @Size allows null so pair with @NotBlank; keep proper types (LocalDateTime not String)
- Pending: User constructors + getters/setters
- Next: UserService (constructor injection, duplicate email check, custom exception, entity<->DTO mapping)

### Saturday, 31 October 2026 (Session 5)
- Added User getters/setters, fixed DTOs, created DuplicateEmailException + UserNotFoundException
- Wrote UserService: constructor injection, fail-fast duplicate check, DTO<->Entity mapping, Optional.orElseThrow with lambda
- Interview point: check-then-insert has a race condition; DB unique constraint is the real guard
- Next: UserController (@RestController, @Valid, ResponseEntity, 201 Created) + GlobalExceptionHandler (@RestControllerAdvice)

### Saturday, 31 October 2026 (Session 6)
- UserController: @RestController vs @Controller, @RequestMapping(/api/v1/users) API versioning, @PostMapping/@GetMapping, @RequestBody, @PathVariable, @Valid, ResponseEntity (201/200)
- GlobalExceptionHandler (user-defined, uses Spring @RestControllerAdvice + @ExceptionHandler): 404 not found, 409 duplicate, 400 validation map, 500 safety net
- Concepts: consistent error contract, correct HTTP status codes, never leak stack traces
- Tested with curl: 201, 409, 400, 200, 404 all working
- STEP 1 COMPLETE. Next: Step 2 - PostgreSQL + Spring Security/JWT + BCrypt password hashing

### Saturday, 31 October 2026 (Session 6)
- UserController: @RestController vs @Controller, @RequestMapping(/api/v1/users) API versioning, @PostMapping/@GetMapping, @RequestBody, @PathVariable, @Valid, ResponseEntity (201/200)
- GlobalExceptionHandler (user-defined, uses Spring @RestControllerAdvice + @ExceptionHandler): 404 not found, 409 duplicate, 400 validation map, 500 safety net
- Concepts: consistent error contract, correct HTTP status codes, never leak stack traces
- Tested with curl: 201, 409, 400, 200, 404 all working
- STEP 1 COMPLETE. Next: Step 2 - PostgreSQL + Spring Security/JWT + BCrypt password hashing

### Saturday, 31 October 2026 (Session 7) - STEP 2 started
- Spring Profiles: application-dev.properties (H2) and application-postgres.properties (PostgreSQL); switch via SPRING_PROFILES_ACTIVE
- Secrets via env variables (DB_PASSWORD) - 12-Factor App config
- HikariCP connection pooling; spring.jpa.open-in-view=false
- BCrypt password hashing: SecurityConfig @Configuration + @Bean PasswordEncoder (program to interface / Dependency Inversion)
- @Transactional on register, @Transactional(readOnly=true) on reads
- Lesson: if Eclipse shows old code, Refresh (F5) and do NOT save stale editor copies
- Pending: create userdb in local PostgreSQL 17 and run with postgres profile
- Next: login endpoint + JWT (stateless authentication)

### Saturday, 31 October 2026 (Session 7) - STEP 2 started
- Spring Profiles: application-dev.properties (H2) and application-postgres.properties (PostgreSQL); switch via SPRING_PROFILES_ACTIVE
- Secrets via env variables (DB_PASSWORD) - 12-Factor App config
- HikariCP connection pooling; spring.jpa.open-in-view=false
- BCrypt password hashing: SecurityConfig @Configuration + @Bean PasswordEncoder (program to interface / Dependency Inversion)
- @Transactional on register, @Transactional(readOnly=true) on reads
- Lesson: if Eclipse shows old code, Refresh (F5) and do NOT save stale editor copies
- Pending: create userdb in local PostgreSQL 17 and run with postgres profile
- Next: login endpoint + JWT (stateless authentication)

### Saturday, 31 October 2026 (Session 8) - JWT Authentication
- Connected to local PostgreSQL 17 (postgres profile + env vars in STS Run Configuration)
- Added spring-boot-starter-security + JJWT 0.12.6
- security/JwtService: generate token (sub=email, userId claim, iat, exp=15 min, HMAC-SHA256), validate signature + expiry
- security/JwtAuthFilter (OncePerRequestFilter): reads Authorization: Bearer header, validates, sets SecurityContext
- config/SecurityConfig: SecurityFilterChain, CSRF off, STATELESS sessions, public = register + /auth/**, rest needs token, 401 entry point
- AuthService + AuthController: POST /api/v1/auth/login; BCrypt matches(); same error for bad email/password (prevents user enumeration)
- JWT secret from env var JWT_SECRET (12-Factor)
- Tested: register 201, wrong pwd 401, no token 401, login 200 + token, with token 200, tampered token 401
- Concepts: stateless auth -> horizontal scaling; JWT = header.payload.signature (signed, NOT encrypted)
- Next: Step 4 - Event Service (2nd microservice) that trusts the same JWT

### Saturday, 31 October 2026 (Session 8) - JWT Authentication
- Connected to local PostgreSQL 17 (postgres profile + env vars in STS Run Configuration)
- Added spring-boot-starter-security + JJWT 0.12.6
- security/JwtService: generate token (sub=email, userId claim, iat, exp=15 min, HMAC-SHA256), validate signature + expiry
- security/JwtAuthFilter (OncePerRequestFilter): reads Authorization: Bearer header, validates, sets SecurityContext
- config/SecurityConfig: SecurityFilterChain, CSRF off, STATELESS sessions, public = register + /auth/**, rest needs token, 401 entry point
- AuthService + AuthController: POST /api/v1/auth/login; BCrypt matches(); same error for bad email/password (prevents user enumeration)
- JWT secret from env var JWT_SECRET (12-Factor)
- Tested: register 201, wrong pwd 401, no token 401, login 200 + token, with token 200, tampered token 401
- Concepts: stateless auth -> horizontal scaling; JWT = header.payload.signature (signed, NOT encrypted)
- Next: Step 4 - Event Service (2nd microservice) that trusts the same JWT

### Saturday, 31 October 2026 (Session 9) - STEP 4 started: Event Service
- Generated event-service (port 8082) - 2nd microservice
- Database-per-service: eventdb (event-service) vs userdb (user-service)
- Reused JWT validation: same JWT_SECRET, no network call to user-service (services stay independent)
- Security rules: GET /api/v1/events/** public, everything else needs token
- YOUR TASK: Event entity, Venue embeddable, EventCategory enum, repository with pagination, DTOs, service, controller
- Next: pagination + filtering, then Show/Seat model for booking

### Saturday, 31 October 2026 (Session 10) - STEP 4 COMPLETE: Event Service
- Event entity: @Enumerated(STRING), @Embedded Venue (value object), DB indexes on city/category
- EventRepository: derived queries with nested property (Venue_City), IgnoreCase, Pageable -> Page<Event>
- PageResponse<T> generic record: stable paged JSON contract
- EventService: CRUD, optional filters, Page.map, JPA dirty checking on update (no save call), DRY helpers
- EventController: @RequestParam(required=false), @PageableDefault, PUT/DELETE (204)
- GlobalExceptionHandler: 404, 400 validation, 400 bad enum/JSON
- Cross-service auth verified: token from user-service accepted by event-service
- Tested: 401 no token, 201 create, 400 validation, 200 paged search, 400 bad enum, 404
- Next: Show + Seat model (booking foundation) then Redis

### Saturday, 31 October 2026 (Session 10) - STEP 4 COMPLETE: Event Service
- Event entity: @Enumerated(STRING), @Embedded Venue (value object), DB indexes on city/category
- EventRepository: derived queries with nested property (Venue_City), IgnoreCase, Pageable -> Page<Event>
- PageResponse<T> generic record: stable paged JSON contract
- EventService: CRUD, optional filters, Page.map, JPA dirty checking on update (no save call), DRY helpers
- EventController: @RequestParam(required=false), @PageableDefault, PUT/DELETE (204)
- GlobalExceptionHandler: 404, 400 validation, 400 bad enum/JSON
- Cross-service auth verified: token from user-service accepted by event-service
- Tested: 401 no token, 201 create, 400 validation, 200 paged search, 400 bad enum, 404
- Next: Show + Seat model (booking foundation) then Redis

### Saturday, 31 October 2026 (Session 10) - STEP 4 COMPLETE: Event Service
- Event entity: @Enumerated(STRING), @Embedded Venue (value object), DB indexes on city/category
- EventRepository: derived queries with nested property (Venue_City), IgnoreCase, Pageable -> Page<Event>
- PageResponse<T> generic record: stable paged JSON contract
- EventService: CRUD, optional filters, Page.map, JPA dirty checking on update (no save call), DRY helpers
- EventController: @RequestParam(required=false), @PageableDefault, PUT/DELETE (204)
- GlobalExceptionHandler: 404, 400 validation, 400 bad enum/JSON
- Cross-service auth verified: token from user-service accepted by event-service
- Tested: 401 no token, 201 create, 400 validation, 200 paged search, 400 bad enum, 404
- Next: Show + Seat model (booking foundation) then Redis

### Saturday, 31 October 2026 (Session 10) - STEP 4 COMPLETE: Event Service
- Event entity: @Enumerated(STRING), @Embedded Venue (value object), DB indexes on city/category
- EventRepository: derived queries with nested property (Venue_City), IgnoreCase, Pageable -> Page<Event>
- PageResponse<T> generic record: stable paged JSON contract
- EventService: CRUD, optional filters, Page.map, JPA dirty checking on update (no save call), DRY helpers
- EventController: @RequestParam(required=false), @PageableDefault, PUT/DELETE (204)
- GlobalExceptionHandler: 404, 400 validation, 400 bad enum/JSON
- Cross-service auth verified: token from user-service accepted by event-service
- Tested: 401 no token, 201 create, 400 validation, 200 paged search, 400 bad enum, 404
- Next: Show + Seat model (booking foundation) then Redis

### Saturday, 31 October 2026 (Session 11) - Shows, Seats and seat holding
- Show entity (@ManyToOne LAZY to Event, BigDecimal prices); Seat entity (unique show+seatNumber, index show_id+status)
- Seat state machine: AVAILABLE -> HELD (5 min TTL) -> BOOKED; expired HELD counts as available
- Optimistic locking with @Version on Seat; ObjectOptimisticLockingFailureException -> 409
- All-or-nothing hold inside @Transactional + flush() to surface conflicts early
- userId taken from the SIGNED JWT via @AuthenticationPrincipal AuthUser (never from request body)
- Can only release your own holds; max 10 seats per request
- HoldExpiryJob (@Scheduled + @EnableScheduling) uses one bulk @Modifying UPDATE
- Auto-generated seat map (rows A-Z x seatsPerRow, SILVER/GOLD/PLATINUM bands), saveAll
- Natural seat sort (A2 before A10) via Comparator
- RACE TEST: 20 concurrent users -> same seat: 1 winner, 19 x 409. No double booking.
- Test script: event-service/test-seats.ps1
- Next: Redis (distributed lock + caching) - Docker needed

### Saturday, 31 October 2026 (Session 12) - STEP 6: Redis + Docker basics
- Docker: docker-compose.yml with redis:7-alpine, port mapping, named volume, healthcheck, restart: unless-stopped
- Commands: docker compose up -d / down, docker exec bme-redis redis-cli ...
- CACHE: @EnableCaching, RedisCacheManager (TTL 10 min events, no null caching), cache-aside @Cacheable, @CachePut on update, @CacheEvict on delete
- Cache is optional: CacheErrorHandler logs and falls back to DB when Redis is down
- DISTRIBUTED LOCK: SET NX PX per seat, UUID owner, sorted lock order, Lua script for safe release, TTL prevents deadlock
- SeatHoldCoordinator: rate limit -> Redis lock -> DB transaction (commit) -> release lock in finally (lock outlives commit)
- Defense in depth: Redis lock (fast fail) + @Version (correctness). Redis down -> graceful degradation to DB-only
- RATE LIMITING: fixed window INCR + EXPIRE, 429 + Retry-After header, fail-open
- Results: cache hit 667ms -> 23ms; PUT refreshed cache; DELETE evicted; 5 x 201 then 429; race still 1 winner / 19 x 409; no leftover locks
- Bug found and fixed: Redis container stopped -> cache threw 500; fixed with CacheErrorHandler + restart policy
- Test scripts: test-seats.ps1, test-redis.ps1
- Next: Booking Service + Kafka (event-driven: booking -> payment -> notification)

### Saturday, 31 October 2026 (Session 12) - STEP 6: Redis + Docker basics
- Docker: docker-compose.yml with redis:7-alpine, port mapping, named volume, healthcheck, restart: unless-stopped
- Commands: docker compose up -d / down, docker exec bme-redis redis-cli ...
- CACHE: @EnableCaching, RedisCacheManager (TTL 10 min events, no null caching), cache-aside @Cacheable, @CachePut on update, @CacheEvict on delete
- Cache is optional: CacheErrorHandler logs and falls back to DB when Redis is down
- DISTRIBUTED LOCK: SET NX PX per seat, UUID owner, sorted lock order, Lua script for safe release, TTL prevents deadlock
- SeatHoldCoordinator: rate limit -> Redis lock -> DB transaction (commit) -> release lock in finally (lock outlives commit)
- Defense in depth: Redis lock (fast fail) + @Version (correctness). Redis down -> graceful degradation to DB-only
- RATE LIMITING: fixed window INCR + EXPIRE, 429 + Retry-After header, fail-open
- Results: cache hit 667ms -> 23ms; PUT refreshed cache; DELETE evicted; 5 x 201 then 429; race still 1 winner / 19 x 409; no leftover locks
- Bug found and fixed: Redis container stopped -> cache threw 500; fixed with CacheErrorHandler + restart policy
- Test scripts: test-seats.ps1, test-redis.ps1
- Next: Booking Service + Kafka (event-driven: booking -> payment -> notification)

### Saturday, 31 October 2026 (Session 12) - STEP 6: Redis + Docker basics
- Docker: docker-compose.yml with redis:7-alpine, port mapping, named volume, healthcheck, restart: unless-stopped
- Commands: docker compose up -d / down, docker exec bme-redis redis-cli ...
- CACHE: @EnableCaching, RedisCacheManager (TTL 10 min events, no null caching), cache-aside @Cacheable, @CachePut on update, @CacheEvict on delete
- Cache is optional: CacheErrorHandler logs and falls back to DB when Redis is down
- DISTRIBUTED LOCK: SET NX PX per seat, UUID owner, sorted lock order, Lua script for safe release, TTL prevents deadlock
- SeatHoldCoordinator: rate limit -> Redis lock -> DB transaction (commit) -> release lock in finally (lock outlives commit)
- Defense in depth: Redis lock (fast fail) + @Version (correctness). Redis down -> graceful degradation to DB-only
- RATE LIMITING: fixed window INCR + EXPIRE, 429 + Retry-After header, fail-open
- Results: cache hit 667ms -> 23ms; PUT refreshed cache; DELETE evicted; 5 x 201 then 429; race still 1 winner / 19 x 409; no leftover locks
- Bug found and fixed: Redis container stopped -> cache threw 500; fixed with CacheErrorHandler + restart policy
- Test scripts: test-seats.ps1, test-redis.ps1
- Next: Booking Service + Kafka (event-driven: booking -> payment -> notification)

### Saturday, 31 October 2026 (Session 12) - STEP 6: Redis + Docker basics
- Docker: docker-compose.yml with redis:7-alpine, port mapping, named volume, healthcheck, restart: unless-stopped
- Commands: docker compose up -d / down, docker exec bme-redis redis-cli ...
- CACHE: @EnableCaching, RedisCacheManager (TTL 10 min events, no null caching), cache-aside @Cacheable, @CachePut on update, @CacheEvict on delete
- Cache is optional: CacheErrorHandler logs and falls back to DB when Redis is down
- DISTRIBUTED LOCK: SET NX PX per seat, UUID owner, sorted lock order, Lua script for safe release, TTL prevents deadlock
- SeatHoldCoordinator: rate limit -> Redis lock -> DB transaction (commit) -> release lock in finally (lock outlives commit)
- Defense in depth: Redis lock (fast fail) + @Version (correctness). Redis down -> graceful degradation to DB-only
- RATE LIMITING: fixed window INCR + EXPIRE, 429 + Retry-After header, fail-open
- Results: cache hit 667ms -> 23ms; PUT refreshed cache; DELETE evicted; 5 x 201 then 429; race still 1 winner / 19 x 409; no leftover locks
- Bug found and fixed: Redis container stopped -> cache threw 500; fixed with CacheErrorHandler + restart policy
- Test scripts: test-seats.ps1, test-redis.ps1
- Next: Booking Service + Kafka (event-driven: booking -> payment -> notification)
