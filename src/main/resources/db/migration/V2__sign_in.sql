-- Signing in: one-time codes, a record of failed tries, and tighter rules on the two
-- tables the app must read before it knows which business it is serving.

CREATE TABLE sign_in_code (              -- the second factor, sent by email
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id     uuid NOT NULL REFERENCES app_user,
  code_hash   text NOT NULL,             -- hashed like a password, never the code itself
  created_at  timestamptz NOT NULL DEFAULT now(),
  expires_at  timestamptz NOT NULL,
  attempts    integer NOT NULL DEFAULT 0,
  used_at     timestamptz
);
CREATE INDEX sign_in_code_newest ON sign_in_code (user_id, created_at DESC);

CREATE TABLE sign_in_attempt (           -- removed on success, wiped after a day
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  email_hash  bytea NOT NULL,            -- people type passwords into the email box by mistake
  ip          text NOT NULL,
  at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX sign_in_attempt_ip ON sign_in_attempt (ip, at);

GRANT SELECT, INSERT, UPDATE, DELETE ON sign_in_code TO booking_app;
GRANT SELECT, INSERT, DELETE ON sign_in_attempt TO booking_app;
GRANT USAGE ON SEQUENCE sign_in_attempt_id_seq TO booking_app;

-- Anyone may look up a business by its web address. Only that business may change itself.
ALTER TABLE business ENABLE ROW LEVEL SECURITY;
ALTER TABLE business FORCE ROW LEVEL SECURITY;
CREATE POLICY read_any ON business FOR SELECT USING (true);
CREATE POLICY create_own ON business FOR INSERT
  WITH CHECK (id = nullif(current_setting('app.business_id', true), '')::uuid);
CREATE POLICY change_own ON business FOR UPDATE
  USING (id = nullif(current_setting('app.business_id', true), '')::uuid);

-- Sign-in looks people up by email. Only the person signed in may change their own row.
ALTER TABLE app_user ENABLE ROW LEVEL SECURITY;
ALTER TABLE app_user FORCE ROW LEVEL SECURITY;
CREATE POLICY read_any ON app_user FOR SELECT USING (true);
CREATE POLICY create_any ON app_user FOR INSERT WITH CHECK (true);
CREATE POLICY change_own ON app_user FOR UPDATE
  USING (id = nullif(current_setting('app.user_id', true), '')::uuid);

-- People can see which businesses they belong to before one is chosen.
CREATE POLICY own_memberships ON membership FOR SELECT
  USING (user_id = nullif(current_setting('app.user_id', true), '')::uuid);
