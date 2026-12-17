# Video Streaming Backend

A Spring Boot REST API for user accounts and video uploads. Users can register, sign in, upload videos to Cloudinary, and manage their own videos. Administrators can list users and videos and remove user content. Video metadata and refresh tokens are stored with Spring Data JPA.

## Tech stack

- Java 21, Spring Boot 3.5, Gradle
- Spring Security with JWT access tokens and rotating refresh tokens
- PostgreSQL with HikariCP (`prod` profile) or in-memory H2 (`dev` and `test` profiles)
- Cloudinary for video storage, with Resilience4j protection around uploads
- Springdoc OpenAPI / Swagger UI, JUnit, JaCoCo, and SpotBugs

## Run locally

You need JDK 21 and a Cloudinary account. The Gradle wrapper is included, so a separate Gradle installation is unnecessary.

1. Create a `.env` file in the repository root. Spring imports it as a properties file, and Git ignores it. For the `dev` profile, use:

   ```properties
   DEV_DB_USERNAME=sa
   CLOUDINARY_CLOUD_NAME=your_cloud_name
   CLOUDINARY_API_KEY=your_api_key
   CLOUDINARY_API_SECRET=your_api_secret
   JWT_COOKIE_SECURE=false
   JWT_COOKIE_DOMAIN=
   jwt.AccessTokenExpiration=30000
   jwt.RefreshTokenExpiration=3600000
   ```

   The cookie settings allow the refresh cookie to work with local HTTP on `localhost`. The token expiration values are in milliseconds. Keep real Cloudinary credentials out of Git. The `dev` profile uses in-memory H2 and a development-only JWT secret. It seeds a `USER` account (`testuser@example.com` / `Test@1234`), or you can register your own.

2. Start the application from the repository root:

   ```powershell
   .\gradlew.bat bootRun --args='--spring.profiles.active=dev'
   ```

   On macOS or Linux, use `./gradlew` in place of `.\gradlew.bat`.

3. Open [Swagger UI](http://localhost:8081/swagger-ui/index.html) or check [health](http://localhost:8081/health). The application listens on port `8081` with the `dev` profile.

## Production profile

Set `SPRING_PROFILES_ACTIVE=prod` in the deployment environment to load `application-prod.yml`. The `prod` profile listens on port `8081` and connects to the configured PostgreSQL endpoint. Supply `DB_USERNAME`, `DB_PASSWORD`, a production `JWT_SECRET` of at least 32 bytes for HS256, and `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and `CLOUDINARY_API_SECRET`.

HikariCP maintains a fixed pool of 10 connections per application instance. The connection acquisition timeout is 10 seconds, the maximum connection lifetime is 25 minutes, and idle connections are eligible for a keepalive check every 5 minutes. The 10-minute `idle-timeout` applies only if the minimum idle count is lower than the maximum pool size. Hikari logs a possible leak when a connection stays checked out for 2 seconds.

## Authentication and API

The local base URL is `http://localhost:8081`. Send the access token as `Authorization: Bearer <accessToken>` on routes that require authentication. Path IDs are UUIDs.

### Registration and sessions

| Method | Route | Access | Request and success response |
| --- | --- | --- | --- |
| `POST` | `/register` | Public | JSON `username`, `password`. Returns `201` with a plain-text confirmation. |
| `POST` | `/login` | Public | JSON `username`, `password`. Returns `200` with the access token, user data, and a role-specific `redirectTo`. Sets the HTTP-only refresh cookie. |
| `POST` | `/refresh` | Valid refresh cookie | Returns `200` with a new access token and rotates the refresh cookie. |
| `DELETE` | `/refresh` | Valid refresh cookie | Returns `200` with a plain-text confirmation and starts asynchronous cleanup of the caller’s expired or revoked refresh tokens. |
| `POST` | `/logout` | Bearer token | Revokes the refresh token if its cookie is supplied, clears the cookie, and returns `204`. |

Both refresh routes read the token from the configured cookie, named `refreshToken` by default. Registration and login require an email address as `username` and a password of at least nine characters containing a special character. The same password rule applies to `newPassword`.

### Videos and account

| Method | Route | Access | Request and success response |
| --- | --- | --- | --- |
| `GET` | `/api/v1/videos` | Bearer token | Returns `200` with the caller’s video metadata. Supports pagination. |
| `POST` | `/api/v1/videos` | Bearer token | Multipart `file`, `title`, and `description`. Returns `200` with the saved video metadata. |
| `DELETE` | `/api/v1/videos/{id}` | Bearer token and video ownership | Deletes the video and returns `204`. |
| `DELETE` | `/user` | `USER` role | JSON `currentPassword`. Deletes the account, clears the refresh cookie, and returns `204`. |
| `DELETE` | `/user/videos/{videoId}` | `USER` role and video ownership | Deletes the video and returns `204`. |
| `PATCH` | `/user/password` | `USER` role | JSON `currentPassword`, `newPassword`. Updates the password, revokes refresh tokens, clears the refresh cookie, and returns `204`. |
| `PATCH` | `/user/username` | `USER` role | JSON `username` containing an email address. Returns `204` and clears the refresh cookie. A changed username also revokes refresh tokens. |

The configured upload limit is 100 MB for both the file and the multipart request. Video metadata includes a Cloudinary URL for playback. Uploads return `429` when the local rate limit is reached or `502` when the Cloudinary upload fails.

### Administration

All admin routes require a bearer token with the `ADMIN` role. For routes that take a UUID in the request body, send the UUID as raw text with `Content-Type: text/plain`.

| Method | Route | Request and success response |
| --- | --- | --- |
| `GET` | `/admin` | Returns `200` with all video metadata. Supports pagination. |
| `GET` | `/admin/users` | Returns `200` with registered users excluding the caller. Supports pagination. |
| `GET` | `/admin/users/{userId}/videos` | Returns `200` with video metadata for the specified user. Supports pagination. |
| `GET` | `/admin/users/videos` | Takes a user UUID in the body. Returns `200` with the user’s video metadata. |
| `DELETE` | `/admin/videos/{videoId}` | Deletes one video and returns `204`. |
| `DELETE` | `/admin/users/{userId}/videos` | Deletes the user’s videos and returns `200` with a plain-text confirmation. |
| `DELETE` | `/admin/users/{userId}` | Deletes the user, their videos, and their refresh tokens. Returns `200` with a plain-text confirmation. |
| `DELETE` | `/admin/delete/videos` | Takes a user UUID in the body. Deletes the user’s videos and returns `200` with a plain-text confirmation. |
| `DELETE` | `/admin/delete/user` | Takes a user UUID in the body. Deletes the user, their videos, and their refresh tokens. Returns `200` with a plain-text confirmation. |

### Pagination

The list routes marked above return a JSON array when both pagination parameters are omitted. Supply `pageSize` (1–100) or `pageToken` to receive an object with `items` and `nextPageToken`. The page size defaults to 20 when only a token is supplied. Pass `nextPageToken` back as `pageToken` on the same list with the same caller and, where applicable, the same target user. A `null` token marks the last page. Invalid pagination inputs return `400`.

### Example requests

These examples use `curl`. Replace the sample password and token before use.

```bash
curl -X POST http://localhost:8081/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"viewer@example.com","password":"Example@123"}'

curl -c build/cookies.txt -X POST http://localhost:8081/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"viewer@example.com","password":"Example@123"}'

curl -X POST http://localhost:8081/api/v1/videos \
  -H 'Authorization: Bearer YOUR_ACCESS_TOKEN' \
  -F 'file=@sample.mp4' \
  -F 'title=Sample video' \
  -F 'description=My first upload'

curl -b build/cookies.txt -c build/cookies.txt -X POST http://localhost:8081/refresh

curl -H 'Authorization: Bearer YOUR_ACCESS_TOKEN' \
  'http://localhost:8081/api/v1/videos?pageSize=20'
```

### Health and API documentation

| Method | Route | Access | Purpose |
| --- | --- | --- | --- |
| `GET` | `/health` | Public | Application health and component status. |
| `GET` | `/health/db` | Public | Database health. |
| `GET` | `/info` | Public | Application information from Actuator. |
| `GET` | `/swagger-ui/index.html` | Public | Interactive API reference. `/swagger-ui.html` redirects here. |
| `GET` | `/v3/api-docs` | Public | OpenAPI specification in JSON. |
| `GET` | `/v3/api-docs/swagger-config` | Public | Swagger UI configuration. |
| `GET` | `/v3/api-docs.yaml` | Bearer token | OpenAPI specification in YAML. |
| `GET` | `/h2-console/` | Bearer token, `dev` profile only | H2 database console entry point. |

## Tests and checks

Run these with `./gradlew` on macOS/Linux or `.\gradlew.bat` on Windows:

| Task | What it runs |
| --- | --- |
| `test` | Unit tests |
| `integrationTest` | Integration tests, after unit tests |
| `check` | Tests, JaCoCo coverage checks, and SpotBugs |

The `test` profile uses in-memory H2. Supply the following test-only properties in the ignored `.env` file before running the full build. Use dummy credentials for the application startup test.

```properties
jwt.secret=test-only-secret-key-change-me-0123456789abcdef
jwt.issuer=api.stream.test
jwt.AccessTokenExpiration=30000
jwt.RefreshTokenExpiration=3600000
jwt.RefreshTokenCookieName=refreshToken
jwt.CookieSecure=true
jwt.CookieHttpOnly=true
jwt.CookieSameSite=lax
jwt.CookieDomain=.stream.test
cloudinary.cloud_name=test
cloudinary.api_key=test
cloudinary.api_secret=test
```

Gradle writes reports under `build/reports/`.
