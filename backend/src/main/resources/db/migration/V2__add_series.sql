CREATE TABLE series (
    id               UUID PRIMARY KEY,
    title            VARCHAR(200) NOT NULL,
    description      TEXT,
    cover_object_key VARCHAR(500),
    cover_url        VARCHAR(1000),
    uploader_id      UUID NOT NULL REFERENCES users(id),
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_series_uploader ON series(uploader_id);

ALTER TABLE audiobooks ADD COLUMN series_id UUID REFERENCES series(id) ON DELETE SET NULL;
ALTER TABLE audiobooks ADD COLUMN series_order INTEGER;

CREATE INDEX idx_audiobooks_series ON audiobooks(series_id);
