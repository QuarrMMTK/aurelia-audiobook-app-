CREATE TABLE users (
    id              UUID PRIMARY KEY,
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    display_name    VARCHAR(120) NOT NULL,
    role            VARCHAR(32) NOT NULL,
    status          VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    vip_expires_at  TIMESTAMP WITH TIME ZONE,
    suspended_until TIMESTAMP WITH TIME ZONE,
    moderation_note VARCHAR(500),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE vip_packages (
    id              UUID PRIMARY KEY,
    code            VARCHAR(50) NOT NULL UNIQUE,
    name            VARCHAR(120) NOT NULL,
    description     VARCHAR(500),
    duration_days   INTEGER NOT NULL,
    price_cents     BIGINT NOT NULL,
    currency        VARCHAR(8) NOT NULL DEFAULT 'USD',
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE vip_grants (
    id              UUID PRIMARY KEY,
    user_id         UUID NOT NULL REFERENCES users(id),
    package_id      UUID REFERENCES vip_packages(id),
    granted_by_id   UUID REFERENCES users(id),
    starts_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    amount_cents    BIGINT NOT NULL DEFAULT 0,
    currency        VARCHAR(8) NOT NULL DEFAULT 'USD',
    source          VARCHAR(32) NOT NULL,
    status          VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    note            VARCHAR(500),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_vip_grants_user ON vip_grants(user_id);
CREATE INDEX idx_vip_grants_status ON vip_grants(status);

CREATE TABLE audiobooks (
    id                  UUID PRIMARY KEY,
    title               VARCHAR(200) NOT NULL,
    author              VARCHAR(150) NOT NULL,
    narrator            VARCHAR(150),
    description         TEXT,
    category            VARCHAR(80) NOT NULL,
    language            VARCHAR(16) NOT NULL DEFAULT 'en',
    cover_object_key    VARCHAR(500),
    cover_url           VARCHAR(1000),
    status              VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    vip_only            BOOLEAN NOT NULL DEFAULT FALSE,
    uploader_id         UUID NOT NULL REFERENCES users(id),
    reviewer_id         UUID REFERENCES users(id),
    review_note         VARCHAR(1000),
    total_duration_sec  INTEGER NOT NULL DEFAULT 0,
    published_at        TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_audiobooks_status ON audiobooks(status);
CREATE INDEX idx_audiobooks_uploader ON audiobooks(uploader_id);
CREATE INDEX idx_audiobooks_category ON audiobooks(category);

CREATE TABLE chapters (
    id                  UUID PRIMARY KEY,
    book_id             UUID NOT NULL REFERENCES audiobooks(id) ON DELETE CASCADE,
    chapter_number      INTEGER NOT NULL,
    title               VARCHAR(200) NOT NULL,
    audio_object_key    VARCHAR(500) NOT NULL,
    content_type        VARCHAR(80) NOT NULL DEFAULT 'audio/mpeg',
    duration_seconds    INTEGER NOT NULL DEFAULT 0,
    file_size_bytes     BIGINT NOT NULL DEFAULT 0,
    vip_only            BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_chapters_book_num UNIQUE (book_id, chapter_number)
);

CREATE INDEX idx_chapters_book ON chapters(book_id);

CREATE TABLE playback_progress (
    id                  UUID PRIMARY KEY,
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id             UUID NOT NULL REFERENCES audiobooks(id) ON DELETE CASCADE,
    chapter_id          UUID NOT NULL REFERENCES chapters(id) ON DELETE CASCADE,
    position_seconds    INTEGER NOT NULL DEFAULT 0,
    duration_seconds    INTEGER NOT NULL DEFAULT 0,
    completed           BOOLEAN NOT NULL DEFAULT FALSE,
    last_played_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_playback_user_book UNIQUE (user_id, book_id)
);

CREATE INDEX idx_playback_user_last ON playback_progress(user_id, last_played_at DESC);

CREATE TABLE user_favorites (
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    book_id     UUID NOT NULL REFERENCES audiobooks(id) ON DELETE CASCADE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (user_id, book_id)
);

CREATE TABLE content_reports (
    id              UUID PRIMARY KEY,
    book_id         UUID NOT NULL REFERENCES audiobooks(id) ON DELETE CASCADE,
    chapter_id      UUID REFERENCES chapters(id) ON DELETE SET NULL,
    reporter_id     UUID NOT NULL REFERENCES users(id),
    reason          VARCHAR(120) NOT NULL,
    details         TEXT,
    status          VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    resolved_by_id  UUID REFERENCES users(id),
    resolution_note VARCHAR(1000),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    resolved_at     TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_reports_status ON content_reports(status);

CREATE TABLE audit_logs (
    id          UUID PRIMARY KEY,
    actor_id    UUID REFERENCES users(id),
    actor_email VARCHAR(255) NOT NULL,
    actor_role  VARCHAR(32) NOT NULL,
    action      VARCHAR(100) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id   VARCHAR(100),
    details     TEXT,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_audit_created_at ON audit_logs(created_at DESC);
CREATE INDEX idx_audit_action ON audit_logs(action);
