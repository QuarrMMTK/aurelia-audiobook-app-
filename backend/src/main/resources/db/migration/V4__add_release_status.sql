ALTER TABLE audiobooks ADD COLUMN release_status VARCHAR(32) NOT NULL DEFAULT 'ONGOING';
CREATE INDEX idx_audiobooks_release_status ON audiobooks(release_status);
