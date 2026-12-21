CREATE TABLE IF NOT EXISTS account_usernames (
 email TEXT PRIMARY KEY REFERENCES website_accounts(email),
 username TEXT NOT NULL COLLATE NOCASE UNIQUE
);