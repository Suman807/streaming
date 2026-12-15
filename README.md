# Video Streaming Backend

A Spring Boot REST API for user accounts and video uploads. Users can register, sign in, upload videos to Cloudinary, and manage their own videos. Administrators can list users and videos and remove user content. Video metadata and refresh tokens are stored with Spring Data JPA.

## Tech stack

- Java 21, Spring Boot 3.5, Gradle
- Spring Security with JWT access tokens and rotating refresh tokens
- PostgreSQL (default profile) or in-memory H2 (`dev` profile)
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
   ```

   The last two settings allow the refresh cookie to work with local HTTP on `localhost`. Keep real Cloudinary credentials out of Git. The `dev` profile uses in-memory H2 and a development-only JWT secret. It seeds a `USER` account (`testuser@example.com` / `Test@1234`), or you can register your own.

2. Start the application from the repository root:

   ```powershell
   .\gradlew.bat bootRun --args='--spring.profiles.active=dev'
   ```

   On macOS or Linux, use `./gradlew` in place of `.\gradlew.bat`.

3. Open [Swagger UI](http://localhost:8081/swagger-ui/index.html) or check [health](http://localhost:8081/health). The application listens on port `8081`. The current OpenAPI server definition advertises `8080`; use `8081` when making local requests.

The default profile connects to the PostgreSQL endpoint in `application.yml`. It requires `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (at least 32 bytes for HS256), and the three `CLOUDINARY_*` values. Set these through the environment or the ignored `.env` file. Do not use the development JWT secret outside the `dev` profile.

## Authentication and API

All routes below use `http://localhost:8081`. Protected routes require `Authorization: Bearer <accessToken>`. Login returns an access token in its JSON response and sets an HTTP-only refresh-token cookie. Refresh uses that cookie and rotates it; logging out revokes it. A request body containing a refresh token is not sufficient for `/refresh`.

| Method | Route | Purpose | Access |
| --- | --- | --- | --- |
| `POST` | `/register` | Create a user account | Public |
| `POST` | `/login` | Sign in | Public |
| `POST` | `/refresh` | Rotate refresh token and get a new access token | Refresh cookie |
| `POST` | `/logout` | Revoke refresh token and clear cookie | Bearer token |
| `GET` | `/api/v1/videos` | List your videos | Signed-in user |
| `POST` | `/api/v1/videos` | Upload a video with `file`, `title`, and `description` form fields | Signed-in user |
| `DELETE` | `/api/v1/videos/{id}` | Delete your video | Owner |
| `DELETE` | `/user` | Delete your account after password verification | `USER` role |
| `DELETE` | `/user/videos/{videoId}` | Delete your video | `USER` role |
| `PATCH` | `/user/password` | Change your password | `USER` role |
| `PATCH` | `/user/username` | Change your username | `USER` role |
| `GET` | `/admin` | List all videos | `ADMIN` role |
| `GET` | `/admin/users` | List all users | `ADMIN` role |
| `GET` | `/admin/users/videos` | List videos for a user | `ADMIN` role |
| `DELETE` | `/admin/delete/videos` | Delete all videos for a user | `ADMIN` role |
| `DELETE` | `/admin/delete/user` | Delete a user | `ADMIN` role |

The admin routes that target a user (`/admin/users/videos`, `/admin/delete/videos`, and `/admin/delete/user`) currently expect the user's UUID as a raw string request body. Video uploads use `multipart/form-data`; the configured maximum file and request size is 100 MB. The API returns Cloudinary URLs in video metadata rather than serving video files itself. For full request and response schemas, see Swagger UI.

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
```

Registration and login require an email address and a password of at least nine characters containing a special character.

## Tests and checks

Run these with `./gradlew` on macOS/Linux or `.\gradlew.bat` on Windows:

| Task | What it runs |
| --- | --- |
| `test` | Unit tests |
| `integrationTest` | Integration tests, after unit tests |
| `check` | Tests, JaCoCo coverage checks, and SpotBugs |

Integration tests use an in-memory H2 database. Gradle writes reports under `build/reports/`.
