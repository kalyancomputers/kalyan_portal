-- expires_at is the idle limit and moves on every refresh.
-- login_expires_at is fixed at login, so a login cannot be extended for ever.
ALTER TABLE refresh_tokens
    ADD COLUMN login_expires_at DATETIME(6) NOT NULL AFTER expires_at;
