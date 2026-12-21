CREATE TABLE IF NOT EXISTS tickets (
 id TEXT PRIMARY KEY, created TEXT NOT NULL, status TEXT NOT NULL,
 report TEXT NOT NULL, attachments TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS tickets_created ON tickets(created DESC);