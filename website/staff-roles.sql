CREATE TABLE IF NOT EXISTS staff_roles (
 email TEXT PRIMARY KEY COLLATE NOCASE,
 role TEXT NOT NULL CHECK (role IN ('admin','moderator','developer'))
);