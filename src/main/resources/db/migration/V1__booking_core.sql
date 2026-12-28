-- The shared booking core. PostgreSQL 16 or newer.
-- One idea carries everything: a session is a slice of time with a number of
-- spots, and a booking takes some of those spots.
--   appointment = a session with 1 spot, made at the moment someone books
--   event/class = a session with many spots, published in advance
-- Never edit this file once the app has run anywhere real: add a new V-number file instead.
-- database/schema-test.sh loads every migration and tries to break it.

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Businesses and the people who work in them ------------------------------

CREATE TABLE business (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  slug       text NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9-]{3,40}$'),
  name       text NOT NULL,
  time_zone  text NOT NULL DEFAULT 'Africa/Johannesburg',
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE app_user (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  email         text NOT NULL UNIQUE CHECK (email = lower(email)),
  password_hash text NOT NULL,           -- Argon2id, with its parameters inside
  created_at    timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE membership (
  business_id uuid NOT NULL REFERENCES business,
  user_id     uuid NOT NULL REFERENCES app_user,
  role        text NOT NULL CHECK (role IN ('owner', 'worker')),
  resource_id uuid,                      -- the diary this worker may see
  PRIMARY KEY (business_id, user_id),
  CHECK (role = 'owner' OR resource_id IS NOT NULL)
);

-- What can be booked, and where -------------------------------------------

CREATE TABLE area (
  business_id uuid NOT NULL REFERENCES business,
  id          uuid NOT NULL DEFAULT gen_random_uuid(),
  name        text NOT NULL,
  weekdays    smallint[] NOT NULL DEFAULT '{}',   -- 1 = Monday, 7 = Sunday
  PRIMARY KEY (business_id, id),
  CHECK (weekdays <@ ARRAY[1,2,3,4,5,6,7]::smallint[])
);

CREATE TABLE resource (                  -- anything that can't be in two places
  business_id uuid NOT NULL REFERENCES business,
  id          uuid NOT NULL DEFAULT gen_random_uuid(),
  kind        text NOT NULL CHECK (kind IN ('worker', 'room', 'vehicle', 'equipment')),
  name        text NOT NULL,
  PRIMARY KEY (business_id, id)
);

ALTER TABLE membership ADD FOREIGN KEY (business_id, resource_id) REFERENCES resource;

CREATE TABLE offering (
  business_id     uuid NOT NULL REFERENCES business,
  id              uuid NOT NULL DEFAULT gen_random_uuid(),
  kind            text NOT NULL CHECK (kind IN ('appointment', 'event')),
  name            text NOT NULL,
  duration        interval NOT NULL CHECK (duration > interval '0'),
  travel_buffer   interval NOT NULL DEFAULT '0' CHECK (travel_buffer >= interval '0'),
  price_cents     integer CHECK (price_cents >= 0),  -- null means "we quote you"
  rain_can_move   boolean NOT NULL DEFAULT false,
  active          boolean NOT NULL DEFAULT true,
  PRIMARY KEY (business_id, id)
);

CREATE TABLE working_hours (             -- local time, in the business time zone
  business_id uuid NOT NULL,
  resource_id uuid NOT NULL,
  weekday     smallint NOT NULL CHECK (weekday BETWEEN 1 AND 7),
  opens       time NOT NULL,
  closes      time NOT NULL,
  PRIMARY KEY (business_id, resource_id, weekday, opens),
  FOREIGN KEY (business_id, resource_id) REFERENCES resource,
  CHECK (closes > opens)
);

-- Customers ---------------------------------------------------------------

CREATE TABLE customer (
  business_id  uuid NOT NULL REFERENCES business,
  id           uuid NOT NULL DEFAULT gen_random_uuid(),
  name         text NOT NULL,
  phone_e164   text CHECK (phone_e164 ~ '^\+[1-9][0-9]{7,14}$'),
  email        text,
  created_at   timestamptz NOT NULL DEFAULT now(),
  erased_at    timestamptz,             -- set when their details are wiped
  PRIMARY KEY (business_id, id),
  CHECK (erased_at IS NOT NULL OR phone_e164 IS NOT NULL OR email IS NOT NULL)
);

CREATE TABLE place (                     -- a customer's home, or a venue
  business_id uuid NOT NULL REFERENCES business,
  id          uuid NOT NULL DEFAULT gen_random_uuid(),
  customer_id uuid,                      -- null for a venue
  area_id     uuid,
  address     text NOT NULL,             -- never put gate or alarm codes here
  PRIMARY KEY (business_id, id),
  FOREIGN KEY (business_id, customer_id) REFERENCES customer,
  FOREIGN KEY (business_id, area_id) REFERENCES area
);

-- The shared core ---------------------------------------------------------

CREATE TABLE series (                    -- "every Tuesday at 9", a visit or a class
  business_id uuid NOT NULL REFERENCES business,
  id          uuid NOT NULL DEFAULT gen_random_uuid(),
  offering_id uuid NOT NULL,
  customer_id uuid,                      -- set for one customer's repeat visit
  place_id    uuid,
  resource_id uuid NOT NULL,
  weekday     smallint NOT NULL CHECK (weekday BETWEEN 1 AND 7),
  starts_at   time NOT NULL,             -- local time
  every_weeks smallint NOT NULL DEFAULT 1 CHECK (every_weeks BETWEEN 1 AND 12),
  capacity    integer NOT NULL DEFAULT 1 CHECK (capacity > 0),
  first_day   date NOT NULL,
  last_day    date CHECK (last_day >= first_day),
  PRIMARY KEY (business_id, id),
  FOREIGN KEY (business_id, offering_id) REFERENCES offering,
  FOREIGN KEY (business_id, customer_id) REFERENCES customer,
  FOREIGN KEY (business_id, place_id) REFERENCES place,
  FOREIGN KEY (business_id, resource_id) REFERENCES resource
);

CREATE TABLE session (
  business_id uuid NOT NULL REFERENCES business,
  id          uuid NOT NULL DEFAULT gen_random_uuid(),
  offering_id uuid NOT NULL,
  series_id   uuid,
  series_day  date,                      -- the day the series meant, even if moved
  place_id    uuid,
  during      tstzrange NOT NULL,
  capacity    integer NOT NULL CHECK (capacity > 0),
  spots_taken integer NOT NULL DEFAULT 0,          -- only the trigger writes this
  status      text NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'cancelled', 'done')),
  PRIMARY KEY (business_id, id),
  FOREIGN KEY (business_id, offering_id) REFERENCES offering,
  FOREIGN KEY (business_id, place_id) REFERENCES place,
  FOREIGN KEY (business_id, series_id) REFERENCES series,
  UNIQUE (business_id, series_id, series_day),     -- making a week twice is harmless
  CHECK ((series_id IS NULL) = (series_day IS NULL)),
  CHECK (NOT isempty(during) AND NOT lower_inf(during) AND NOT upper_inf(during)),
  CONSTRAINT session_not_overbooked CHECK (spots_taken BETWEEN 0 AND capacity)
);
CREATE INDEX session_by_time ON session USING gist (business_id, during);

CREATE TABLE resource_busy (             -- one diary for sessions and time off
  business_id uuid NOT NULL,
  id          uuid NOT NULL DEFAULT gen_random_uuid(),
  resource_id uuid NOT NULL,
  session_id  uuid,                      -- null means time off
  busy        tstzrange NOT NULL CHECK (NOT isempty(busy)),  -- includes travel time
  active      boolean NOT NULL DEFAULT true,
  PRIMARY KEY (business_id, id),
  UNIQUE (business_id, session_id, resource_id),
  FOREIGN KEY (business_id, session_id) REFERENCES session,
  FOREIGN KEY (business_id, resource_id) REFERENCES resource,
  CONSTRAINT resource_not_double_booked
    EXCLUDE USING gist (business_id WITH =, resource_id WITH =, busy WITH &&)
    WHERE (active)
);

CREATE TABLE booking (
  business_id       uuid NOT NULL,
  id                uuid NOT NULL DEFAULT gen_random_uuid(),
  session_id        uuid NOT NULL,
  customer_id       uuid NOT NULL,
  spots             integer NOT NULL DEFAULT 1 CHECK (spots > 0),
  status            text NOT NULL CHECK (status IN
                      ('held', 'confirmed', 'attended', 'no_show', 'cancelled', 'expired')),
  hold_expires_at   timestamptz,
  price_cents       integer CHECK (price_cents >= 0),  -- what they agreed to
  moved_from_id     uuid,                              -- the booking this one replaced
  manage_token_hash bytea NOT NULL UNIQUE,             -- SHA-256 of a random link token
  idempotency_key   uuid NOT NULL,                     -- a double tap makes one booking
  created_at        timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (business_id, id),
  UNIQUE (business_id, idempotency_key),
  FOREIGN KEY (business_id, session_id) REFERENCES session,
  FOREIGN KEY (business_id, customer_id) REFERENCES customer,
  FOREIGN KEY (business_id, moved_from_id) REFERENCES booking,
  CHECK ((status = 'held') = (hold_expires_at IS NOT NULL))
);
CREATE INDEX booking_by_session ON booking (business_id, session_id);
CREATE INDEX booking_open_holds ON booking (hold_expires_at) WHERE status = 'held';

-- Work to do after a commit (send a message, later: make an invoice) --------

CREATE TABLE outbox (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  business_id uuid NOT NULL REFERENCES business,
  type        text NOT NULL,
  payload     jsonb NOT NULL,            -- ids only, no names or phone numbers
  created_at  timestamptz NOT NULL DEFAULT now(),
  done_at     timestamptz,
  attempts    integer NOT NULL DEFAULT 0
);

CREATE TABLE audit_log (                 -- who did what; no personal details
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  business_id uuid NOT NULL REFERENCES business,
  actor       text NOT NULL,
  action      text NOT NULL,
  target_id   uuid,
  at          timestamptz NOT NULL DEFAULT now()
);

-- Spots are counted by the database, so the count can't drift ---------------

CREATE FUNCTION spots_used(status text, spots integer) RETURNS integer
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE WHEN status IN ('cancelled', 'expired') THEN 0 ELSE spots END
$$;

CREATE FUNCTION booking_counts_spots() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
  change integer := spots_used(NEW.status, NEW.spots);
BEGIN
  IF TG_OP = 'UPDATE' THEN
    IF NEW.session_id <> OLD.session_id THEN
      RAISE EXCEPTION 'move a booking by cancelling it and making a new one';
    END IF;
    change := change - spots_used(OLD.status, OLD.spots);
  END IF;
  IF change <> 0 THEN
    UPDATE session SET spots_taken = spots_taken + change
     WHERE business_id = NEW.business_id AND id = NEW.session_id
       AND (change < 0 OR status = 'open');
    IF NOT FOUND THEN
      RAISE EXCEPTION 'session is not open';
    END IF;
  END IF;
  RETURN NEW;
END $$;

CREATE TRIGGER booking_counts_spots
  AFTER INSERT OR UPDATE OF status, spots, session_id ON booking
  FOR EACH ROW EXECUTE FUNCTION booking_counts_spots();

-- Cancelling a session frees the worker, room or vehicle.
CREATE FUNCTION session_frees_resources() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  UPDATE resource_busy SET active = (NEW.status <> 'cancelled')
   WHERE business_id = NEW.business_id AND session_id = NEW.id;
  RETURN NEW;
END $$;

CREATE TRIGGER session_frees_resources
  AFTER UPDATE OF status ON session
  FOR EACH ROW WHEN (OLD.status IS DISTINCT FROM NEW.status)
  EXECUTE FUNCTION session_frees_resources();

-- Row level security: one business can never read another's rows ------------
-- The app runs SET LOCAL app.business_id = '...' at the start of every
-- transaction, and connects as booking_app, which owns nothing.

DO $$ BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'booking_app') THEN
    CREATE ROLE booking_app NOLOGIN;
  END IF;
END $$;

GRANT SELECT, INSERT, UPDATE ON
  business, membership, area, resource, offering, working_hours, customer, place,
  series, session, resource_busy, booking, outbox TO booking_app;
GRANT SELECT, INSERT ON app_user, audit_log TO booking_app;
GRANT UPDATE (password_hash) ON app_user TO booking_app;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA public TO booking_app;

DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY['membership', 'area', 'resource', 'offering', 'customer',
                           'place', 'working_hours', 'series', 'session',
                           'resource_busy', 'booking',
                           'outbox', 'audit_log'] LOOP
    EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
    EXECUTE format(
      'CREATE POLICY same_business ON %I USING (business_id = '
      || 'nullif(current_setting(''app.business_id'', true), '''')::uuid)', t);
  END LOOP;
END $$;
