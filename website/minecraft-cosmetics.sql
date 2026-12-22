CREATE TABLE IF NOT EXISTS minecraft_cosmetics (
 email TEXT PRIMARY KEY,
 minecraft_name TEXT NOT NULL COLLATE NOCASE UNIQUE,
 skin TEXT NOT NULL DEFAULT '',
 cape TEXT NOT NULL DEFAULT '',
 model TEXT NOT NULL DEFAULT 'wide' CHECK(model IN ('wide','slim'))
);
