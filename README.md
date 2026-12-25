<p align="center">
  <img src="mobile-app/assets/images/aurelia_logo.png" alt="Aurelia Logo" width="128" />
</p>

# Aurelia — Audiobook Platform

*Golden Stories, Anytime.*

Full-stack audiobook streaming, publishing, and moderation platform featuring a **Liquid Glass** Flutter mobile app, an Angular admin console, and a Spring Boot REST API.

- **`backend/`** — Spring Boot `4.2.1` (Java `25`), Spring Security 7 (stateless JWT), Spring Data JPA (Hibernate 7), Flyway (`V1`–`V4`), H2 (`dev`) / PostgreSQL (`prod`), local cover & avatar storage, and AWS SDK v2 S3 presigner for Cloudflare R2 audio streaming.
- **`web-admin/`** — Angular `22.3` (standalone components, signals, functional guards/interceptor, role-filtered sidebar shell) for `UPLOADER`, `MODERATOR`, and `SUPER_ADMIN`.
- **`mobile-app/`** — Flutter listener app (`just_audio`, `audio_service`, `dio`, `flutter_secure_storage`, `provider`, `image_picker`) for `USER` and `PREMIUM_USER`.

---

## Key Features (Step-by-Step Overview)

### 1. Aurelia Branding & Liquid Glass UI (`mobile-app/`)
- **Aurelia Identity:** Golden Halo Crescent logo across the app header, Sign In screen, splash screen, web favicon/PWA manifest, Android `mipmap-*` launcher icons, and iOS `AppIcon` set.
- **Liquid Glass Design System:** Translucent frosted `BackdropFilter` surfaces, specular `1px` white borders, luminous lavender/periwinkle/violet/magenta ambient mesh backdrops, glowing pills, and circular artwork glow cards.
- **4-Tab Floating Bottom Dock & Mini-Player:** `Home` (greeting, *Today's Pick* hero carousel, glowing category orbs, *Recently Played*, *Currently Releasing*, *New Releases*, *VIP Picks*), `Explore` (debounced live search + category/status/VIP filters), `Library` (`Favorites`, `History`, `Series`, `VIP`), and `VIP` (membership status, plans, and VIP exclusives).
- **Now Playing Screen:** Glowing `#F24998` scrubber thumb, `-15s` / `+30s` skip controls, playback speed selector, sleep timer, live favorite toggle, and 3-action bottom utility dock.

### 2. VIP User Settings & Verified Blue Star Mark (`backend/` + `mobile-app/`)
- **Database Migration (`V3__add_user_avatar.sql`):** Adds `avatar_object_key` and `avatar_url` to `users` (PostgreSQL & H2 compatible).
- **Profile & Password APIs:**
  - `PATCH /api/v1/users/me` — update and trim display name (`2–120` chars), audit-logged.
  - `PUT /api/v1/users/me/password` — verifies current password, rejects password reuse, enforces `8+` chars, audit-logged.
- **Secure Avatar Storage:**
  - `POST /api/v1/users/me/avatar` — JPEG/PNG/WebP up to 5 MB, declared MIME + magic-byte validation, deletes previous local file on replace, stores under `./data/avatars`.
  - `DELETE /api/v1/users/me/avatar` — removes local file and resets avatar.
  - `GET /api/v1/avatars/{filename}` — served publicly with `nosniff`, safe regex check, and path-traversal protection.
- **Mobile UX:** `UserSettingsScreen` for photo upload/removal, display name editing, and password updates, plus a scalloped blue verified **VIP Star Mark** (`LiquidVipStarMark`) displayed beside VIP users' names and avatars.

### 3. Release Status & Released Episode Tags (`backend/` + `web-admin/` + `mobile-app/`)
- **Database Migration (`V4__add_release_status.sql`):** Adds indexed `release_status` (`ONGOING`, `COMPLETED`, `HIATUS`) to `audiobooks`.
- **Catalog Filtering & Studio Controls:**
  - `GET /api/v1/books?releaseStatus=ONGOING|COMPLETED|HIATUS`
  - `PATCH /api/v1/studio/books/{bookId}/release-status` (owner or `SUPER_ADMIN`, works even after publish, audit-logged).
  - Angular **Uploader Studio** includes a Release Status selector on drafts, an inline release dropdown in *My Audiobooks*, and an **Episodes** count column.
- **Mobile UX:** **Currently Releasing** section on Home, **All Status / Releasing / Finished / Hiatus** filter pills in Explore, and matching frosted **`Releasing` / `Finished` / `Hiatus`** + full **`N Episodes` / `N Episodes Released`** pill tags on cards and book details.

---

## Architecture

```text
audiobook-platform/
├── backend/src/main/java/com/yourapp/audiobook/
│   ├── common/         ApiResponse, PageResponse, ApiException, GlobalExceptionHandler, SlugUtils
│   ├── config/         AppProperties, SecurityConfig, CorsConfig, R2StorageConfig, DevDataSeeder
│   ├── auth/           Login, Register, /me, JwtService, JwtAuthenticationFilter, UserPrincipal
│   ├── user/           User, UserRole, UserStatus, profile, password, favorites, moderation
│   ├── subscription/   VipPackage, VipGrant, revenue report queries
│   ├── book/           Audiobook, ReleaseStatus, BookSeries, Chapter, catalog & Studio endpoints
│   ├── storage/        Cloudflare R2 presigned URLs + local cover & avatar storage services
│   ├── playback/       Progress syncing (auto-resume), continue listening & history
│   ├── moderation/     Review queue, approve/reject, content reports
│   └── audit/          Immutable AuditLog entity, service & owner query endpoint
├── web-admin/src/app/
│   ├── core/           auth.guard, role.guard, jwt.interceptor, auth.service, api.service, models
│   ├── layout/         Role-filtered sidebar shell
│   └── features/       auth, studio, moderation, owner
└── mobile-app/lib/
    ├── core/           constants, theme, glass_widgets, models, api_client (Dio + JWT), auth_state
    ├── services/       AudiobookPlayerHandler (just_audio + audio_service)
    ├── features/       auth, home, explore, library, vip, settings, book_detail, player
    └── main.dart
```

---

## Quick Start (Local Development)

### 1. Backend (`http://localhost:8080`)

Uses the `dev` profile by default (in-memory H2 in PostgreSQL mode + Flyway `V1`–`V4` + seeded demo data):

```bash
cd backend
./mvnw test
./mvnw spring-boot:run
```

H2 Console (dev only): `http://localhost:8080/h2-console` (`jdbc:h2:mem:audiobook`, user `sa`, empty password).

### 2. Web Admin (`http://localhost:4200`)

Proxies `/api` requests to `http://localhost:8080` via `proxy.conf.json`:

```bash
cd web-admin
npm install
npm test && npm run build
npm start
```

### 3. Mobile App & Web Preview (Flutter)

```bash
cd mobile-app
flutter pub get
flutter analyze --no-fatal-infos && flutter test

# Android emulator (default 10.0.2.2:8080):
flutter run

# Desktop / Web preview:
flutter run --dart-define=API_BASE_URL=http://localhost:8080/api/v1
# or build static web bundle:
flutter build web --dart-define=API_BASE_URL=http://localhost:8080/api/v1
```

> When running Flutter web on `http://localhost:5000`, start the backend with `CORS_ALLOWED_ORIGINS` including `http://localhost:5000,http://127.0.0.1:5000`.

## Seeded Dev Accounts

| Role | Email | Password | Surface |
| --- | --- | --- | --- |
| `SUPER_ADMIN` | `admin@audiobook.local` | `Admin123!` | Web Admin (all sections) |
| `MODERATOR` | `mod@audiobook.local` | `Mod123!` | Web Admin (Moderation Desk) |
| `UPLOADER` | `studio@audiobook.local` | `Studio123!` | Web Admin (Uploader Studio) |
| `PREMIUM_USER` | `vip@audiobook.local` | `Vip123!` | Mobile App (VIP unlocked + blue star mark) |
| `USER` | `user@audiobook.local` | `User123!` | Mobile App (free tier) |

## PostgreSQL & Cloudflare R2 (Production)

1. Start PostgreSQL:
   ```bash
   docker compose up -d
   ```
2. Copy `.env.example` to `.env` and set `SPRING_DATASOURCE_*`, a strong `JWT_SECRET` (≥ 32 bytes), and `R2_*` credentials with `R2_ENABLED=true`.
3. Run the backend with `SPRING_PROFILES_ACTIVE=prod` and mount persistent host volumes for `COVERS_DIR` and sibling `./data/avatars`.
