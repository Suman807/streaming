# Project

This is a Spring Boot 3.5 (Java 21, Gradle) video streaming backend. It uses Spring Security with JWT, Spring Data JPA (Supabase Postgres), Cloudinary for video storage, Resilience4j, and springdoc for Swagger.

# Commands
- Dev server: `./gradlew bootRun`
- Run tests: `./gradlew test`
- Single test: `./gradlew test --tests "com.sb.video.streaming.services.UserServiceTest"`
- Build: `./gradlew build`

# Code Style
- Use 4-space indentation in Java
- Controllers implement a `*BaseController` interface that holds the `@RequestMapping` prefix (e.g. `VideoBaseController` → `/api/v1/videos`)
- REST APIs go under `/api/v1/`
- Services are an interface in `services/` plus an implementation in `services/impl/`
- Request bodies go in `dto/`, and error or status responses use the `CustomMessage` builder
- Document every endpoint with Swagger `@Operation` / `@ApiResponses`
- Log with Lombok `@Slf4j`
- Make Cloudinary calls through `CloudinaryServiceImpl`. Its Resilience4j instances (`cloudinaryCB`, `cloudinaryRetry`, `cloudinaryBulkhead`, `cloudinaryRateLimiter`) are configured in `application.yml`
- Leave secrets (DB credentials, Cloudinary keys, `jwt.secret`) blank in `application.yml` and never commit real values
