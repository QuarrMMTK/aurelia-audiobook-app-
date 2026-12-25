# AGENTS.md — Audiobook Platform

Repository conventions and build rules for AI coding agents and contributors working in `audiobook-platform/`.

## Stack & Commands

| App | Stack | Verify Command |
| --- | --- | --- |
| `backend/` | Spring Boot `4.2.1`, Java `25`, Spring Security 7, Hibernate 7, Flyway, H2 (`dev`) / PostgreSQL (`prod`), AWS SDK v2 S3 | `cd backend && ./mvnw test` |
| `web-admin/` | Angular `22.3`, TypeScript `6.0`, `@angular/build:application`, Vitest `5` + `jsdom` | `cd web-admin && npm test && npm run build` |
| `mobile-app/` | Flutter (`just_audio`, `audio_service`, `dio`, `flutter_secure_storage`, `provider`) | `cd mobile-app && flutter analyze && flutter test` |

## Backend Rules (`backend/`)

- **Spring Boot 4 starters & packages**: Use `spring-boot-starter-webmvc` (not legacy `-web`) and Jackson 3 conventions if needed. JWT uses `io.jsonwebtoken:jjwt-orgjson` (`0.13.0`) to avoid Jackson 2/3 clashes. Avoid Lombok; use Java 25 records and explicit getters/setters.
- **Response envelope**: Return `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`) for all endpoints and `PageResponse<T>` for paginated lists. Throw `ApiException` with the proper `HttpStatus` so `GlobalExceptionHandler` formats errors consistently (including `413` on oversized uploads and field-error maps on validation failure).
- **Input normalization**: Trim `email` / `displayName` inside request record compact constructors *before* Bean Validation (`@Email`, `@Size`) runs so mobile autofill trailing spaces don't trigger false `400`s.
- **RBAC & live status checks**: Roles are `USER`, `PREMIUM_USER`, `UPLOADER`, `MODERATOR`, `SUPER_ADMIN`. Enforce permissions in both `SecurityConfig` and `@PreAuthorize` (defense in depth). `JwtAuthenticationFilter` loads the live user record from DB on each request so suspensions/bans take effect immediately and expired suspensions lift automatically.
- **Moderation hierarchy**: No self-moderation. Moderators cannot suspend/ban `SUPER_ADMIN` or peer `MODERATOR` accounts, cannot create moderators, and cannot change roles. `SUPER_ADMIN` cannot demote themselves. Self-registration always assigns `USER` regardless of request payload.
- **VIP & revenue**: Access to VIP content checks `role == SUPER_ADMIN || role == MODERATOR || active vipExpiresAt`. Consecutive VIP grants stack onto the existing future `vipExpiresAt`. Revoking a grant downgrades `PREMIUM_USER` → `USER` only if no other active grant remains. Compute effective `EXPIRED` status when `endsAt < now`, and exclude `REVOKED` grants from revenue totals.
- **Audit logging**: Record state-changing admin, moderation, studio, cover upload, series, registration, and VIP actions via `AuditService.record(...)`.
- **Database & Flyway**: Keep `spring.jpa.hibernate.ddl-auto=validate`. Never alter existing migrations (`V1__init.sql`, `V2__add_series.sql`); add new `V3__*.sql` migrations only. Write SQL compatible with **both** PostgreSQL and H2 `MODE=PostgreSQL` (avoid partial unique indexes with `WHERE` clauses — enforce conditional uniqueness in service logic).
- **Storage split**:
  - **Audio chapters** → Cloudflare R2 presigned PUT/GET URLs via `R2StorageService` (`R2_ENABLED=true` in prod; `DEV_MOCK` stub in dev). Validate audio MIME types and generate UUID object keys (never trust raw filenames).
  - **Book covers** → Local disk storage via `LocalCoverStorageService` (`COVERS_DIR`, default `./data/covers`, gitignored; `COVERS_MAX_BYTES` default 5 MB). Validate owner/admin role, size, declared MIME **and magic bytes** (JPEG/PNG/WebP only), store as `{bookId}-{uuid}.{ext}`, delete previous local cover on replace, and serve publicly at `GET /api/v1/covers/{filename}` with `nosniff` and safe regex/path-traversal checks.
- **Books & Series**: Standalone audiobooks keep `series_id = null`. When assigned to a `BookSeries`, verify series ownership (or `SUPER_ADMIN`) and reject duplicate `series_order` with `409 Conflict`. Deleting a series must detach linked books (`series_id = null, series_order = null`) instead of deleting them. Only `PUBLISHED` books (and series with ≥ 1 published book) appear on public endpoints.
- **Validation annotations**: Put `@Valid` on container type arguments (`List<@Valid CreateChapterRequest>`), not on the list field itself.
- **Tests**: Annotate Spring Boot `MockMvc` integration tests with `@ActiveProfiles("dev")` and `@Transactional` so each test rolls back cleanly.

## Web Admin Rules (`web-admin/`)

- Use standalone Angular components, signals (`signal`, `computed`), `@if` / `@for` control flow, functional guards (`authGuard`, `roleGuard`), and functional interceptors (`jwtInterceptor`).
- Keep `strict: true` and `strictTemplates: true` clean across all components and specs.
- **`jwtInterceptor` boundary**: Attach `Authorization: Bearer <token>` **only** to requests containing `/api/`. Never leak JWTs onto external presigned Cloudflare R2 PUT URLs.
- **Roles & layout**: Reject `USER` / `PREMIUM_USER` logins on the web console. Keep sidebar links filtered by role inside `ShellComponent` (sticky `height: 100vh` on desktop).
- **Styling**: Reuse design tokens and utility classes from `src/styles.scss` (`.card`, `.btn-*`, `.badge-*`, `.grid-stats`, `.table-wrap`, `.actions-row`) rather than duplicating ad-hoc colors or grid rules. Keep table row action buttons unwrapped (`flex-wrap: nowrap`).
- **Tests**: Run with `@angular/build:unit-test` (Vitest + `jsdom`, no browser required). Update `ApiService` stubs in specs whenever adding service methods.

## Mobile App Rules (`mobile-app/`)

- Use `Dio` with JWT interceptor in `ApiClient`, storing tokens only in `flutter_secure_storage` (never `SharedPreferences`).
- Pass `API_BASE_URL` via `--dart-define=API_BASE_URL=...` (defaults to `http://10.0.2.2:8080/api/v1` for Android emulator).
- **Media URLs**: Always pass `coverUrl` through `AppConstants.resolveMediaUrl(...)` before `Image.network` or `MediaItem.artUri` so relative local cover paths (`/api/v1/covers/...`) resolve against the API server origin while external `https://` URLs stay intact.
- **Audio & sync**: Keep background playback, `-15s` / `+30s` skip, speed control, sleep timer, and periodic progress syncing inside `AudiobookPlayerHandler` (`just_audio` + `audio_service`).
- **Models & style**: Keep model classes immutable with defensive `fromJson` parsing, use `const` constructors, and satisfy `analysis_options.yaml` (`flutter_lints`, `prefer_const_constructors`, `prefer_final_locals`, `avoid_print`).
- **Series UX**: Show series chip (`Title · Book N`) and sibling books from `GET /api/v1/series/{seriesId}` in `BookDetailScreen`, treating series lookup as non-fatal.

## Secrets & Environment Hygiene

- **Backend only**: `JWT_SECRET`, PostgreSQL credentials, and Cloudflare R2 keys belong **only** in the backend environment (`.env` is fine for local dev / self-hosting if gitignored and `chmod 600 .env`; commit placeholders only in `.env.example`).
- **Never** place secrets or R2 credentials in `web-admin/src/environments/`, Angular bundles, or Flutter `--dart-define` flags — client builds are public/decompilable.
- Never `COPY .env` into Docker images; keep `backend/data/` gitignored and mount a persistent host volume at `COVERS_DIR` when self-hosting.
