#!/usr/bin/env bash
# Loads every migration into a throwaway database and tries to break it.
# Needs a PostgreSQL 16+ server and a superuser; set PGHOST, PGPORT, PGUSER as usual.
# Simplest way: docker compose run --rm db-checks
# It only ever creates and drops the database booking_schema_test.
set -uo pipefail
cd "$(dirname "$0")/.."
DB=booking_schema_test
export PGOPTIONS='-c client_min_messages=warning'
fails=0
admin() { psql -X -q -v ON_ERROR_STOP=1 -d "$DB" "$@"; }
A=aaaaaaaa-0000-0000-0000-000000000001; B=bbbbbbbb-0000-0000-0000-000000000001
as_business() { psql -X -q -At -v ON_ERROR_STOP=1 -d "$DB" 2>&1 <<SQL
SET ROLE booking_app; BEGIN; SET LOCAL app.business_id = '$1'; $2; COMMIT;
SQL
}
check() { # name, wanted, actual. "~text" means an error that names it; anything else must match exactly
  if [[ "$2" == "~"* && "$3" == *ERROR*"${2#\~}"* ]] || [[ "$2" != "~"* && "$3" == "$2" ]]; then echo "ok    $1"
  else echo "FAIL  $1: wanted '$2', got '$3'"; fails=$((fails + 1)); fi
}
id() { printf '%s0000000-0000-0000-0000-%012d' "$1" "$2"; }
session() { # number, start, end, capacity
  echo "INSERT INTO session (business_id, id, offering_id, during, capacity)
        VALUES ('$A', '$(id 5 "$1")', '$(id 2 1)', '[2027-02-01 $2+02, 2027-02-01 $3+02)', $4)"; }
uses() { # session number, worker number, start, end
  echo "INSERT INTO resource_busy (business_id, session_id, resource_id, busy)
        VALUES ('$A', '$(id 5 "$1")', '$(id 3 "$2")', '[2027-02-01 $3+02, 2027-02-01 $4+02)')"; }
book() { # session number, spots, status
  local hold=NULL; [[ $3 == held ]] && hold="now() - interval '1 minute'"
  echo "INSERT INTO booking (business_id, session_id, customer_id, spots, status, hold_expires_at,
          manage_token_hash, idempotency_key)
        VALUES ('$A', '$(id 5 "$1")', '$(id 4 1)', $2, '$3', $hold,
          sha256(gen_random_uuid()::text::bytea), gen_random_uuid())"; }
taken() { as_business $A "SELECT spots_taken FROM session WHERE id = '$(id 5 "$1")'"; }

dropdb --if-exists "$DB"; createdb "$DB"
trap 'dropdb --if-exists "$DB"' EXIT
for file in $(ls src/main/resources/db/migration/V*.sql | sort -V); do admin -f "$file" || exit 1; done
admin <<SQL || exit 1
INSERT INTO business (id, slug, name) VALUES ('$A', 'pool-crew', 'Pool crew'), ('$B', 'other-shop', 'Other shop');
INSERT INTO offering (business_id, id, kind, name, duration) VALUES ('$A', '$(id 2 1)', 'appointment', 'Pool clean', '1 hour');
INSERT INTO resource (business_id, id, kind, name) VALUES ('$A', '$(id 3 1)', 'worker', 'One'), ('$A', '$(id 3 2)', 'worker', 'Two');
INSERT INTO customer (business_id, id, name, phone_e164) VALUES ('$A', '$(id 4 1)', 'Test', '+27000000000');
SQL

check "worker booked 09:00 to 10:30"            ""  "$(as_business $A "$(session 1 09:00 10:00 1); $(uses 1 1 09:00 10:30)")"
check "same worker at 10:00 is refused"         "~resource_not_double_booked" "$(as_business $A "$(session 2 10:00 11:00 1); $(uses 2 1 10:00 11:30)")"
check "same worker straight after is fine"      "0" "$(as_business $A "$(session 3 10:30 11:30 1); $(uses 3 1 10:30 12:00)"; taken 3)"
check "other worker at the same time is fine"   "0" "$(as_business $A "$(session 4 09:00 10:00 1); $(uses 4 2 09:00 10:30)"; taken 4)"
check "cancelling frees the worker"             "0" "$(as_business $A "UPDATE session SET status = 'cancelled' WHERE id = '$(id 5 1)'; $(session 5 09:15 10:00 1); $(uses 5 1 09:15 10:15)"; taken 5)"
check "a day off blocks new work"               "~resource_not_double_booked" "$(as_business $A "INSERT INTO resource_busy (business_id, resource_id, busy) VALUES ('$A', '$(id 3 1)', '[2027-02-02, 2027-02-03)');
  INSERT INTO session (business_id, id, offering_id, during, capacity) VALUES ('$A', '$(id 5 9)', '$(id 2 1)', '[2027-02-02 09:00+02, 2027-02-02 10:00+02)', 1);
  INSERT INTO resource_busy (business_id, session_id, resource_id, busy) VALUES ('$A', '$(id 5 9)', '$(id 3 1)', '[2027-02-02 09:00+02, 2027-02-02 10:00+02)')")"
weekly="INSERT INTO session (business_id, offering_id, series_id, series_day, during, capacity) VALUES ('$A', '$(id 2 1)', '$(id 6 1)', '2027-02-09', '[2027-02-09 09:00+02, 2027-02-09 10:00+02)', 1) ON CONFLICT DO NOTHING"
check "making a weekly visit twice makes one"   "1" "$(as_business $A "INSERT INTO series (business_id, id, offering_id, customer_id, resource_id, weekday, starts_at, first_day) VALUES ('$A', '$(id 6 1)', '$(id 2 1)', '$(id 4 1)', '$(id 3 1)', 2, '09:00', '2027-02-09'); $weekly; $weekly; SELECT count(*) FROM session WHERE series_id = '$(id 6 1)'")"
check "booking a cancelled session is refused"  "~session is not open" "$(as_business $A "$(book 1 1 confirmed)")"
check "event with 10 spots takes 8"             "8" "$(as_business $A "$(session 6 18:00 20:00 10); $(book 6 8 confirmed)"; taken 6)"
check "3 more is refused"                       "~session_not_overbooked" "$(as_business $A "$(book 6 3 confirmed)")"
check "2 more held fills it"                    "10" "$(as_business $A "$(book 6 2 held)"; taken 6)"
check "an expired hold gives its spots back"    "8" "$(as_business $A "UPDATE booking SET status = 'expired', hold_expires_at = NULL WHERE status = 'held' AND hold_expires_at < now()"; taken 6)"
check "a cancelled booking gives spots back"    "0" "$(as_business $A "UPDATE booking SET status = 'cancelled' WHERE session_id = '$(id 5 6)' AND status = 'confirmed'"; taken 6)"
check "another business sees none of this"      "0" "$(as_business $B "SELECT count(*) FROM booking")"
check "no business set means no rows"           "0" "$(psql -X -q -At -d $DB -c 'SET ROLE booking_app; SELECT count(*) FROM customer' 2>&1)"
check "writing into another business is refused" "~row-level security" "$(as_business $B "INSERT INTO area (business_id, name) VALUES ('$A', 'x')")"
check "the app can't delete bookings"           "~permission denied" "$(as_business $A "DELETE FROM booking")"
check "the app can't rename another business" "Other shop" "$(as_business $A "UPDATE business SET name = 'hacked' WHERE id = '$B'"; as_business $B "SELECT name FROM business WHERE id = '$B'")"
check "the app can't change a sign-in email"    "~permission denied" "$(as_business $A "UPDATE app_user SET email = 'x@example.com'")"
check "the app can't edit the audit log"        "~permission denied" "$(as_business $A "UPDATE audit_log SET action = 'x'")"

# The rush: 60 people at once for 10 spots, and 30 at once for one worker's slot.
as_business $A "$(session 7 14:00 15:00 10)" >/dev/null
for _ in $(seq 60); do as_business $A "$(book 7 1 confirmed)" >/dev/null & done; wait
check "60 buyers, 10 spots: exactly 10 sold"    "10|10" "$(as_business $A "SELECT s.spots_taken, (SELECT count(*) FROM booking b WHERE b.session_id = s.id) FROM session s WHERE s.id = '$(id 5 7)'")"
for n in $(seq 100 129); do as_business $A "$(session "$n" 16:00 17:00 1); $(uses "$n" 2 16:00 17:00)" >/dev/null & done; wait
check "30 people, 1 worker slot: exactly 1 wins" "1" "$(as_business $A "SELECT count(*) FROM resource_busy WHERE resource_id = '$(id 3 2)' AND lower(busy) = '2027-02-01 16:00+02'")"

echo; [[ $fails == 0 ]] && echo "All checks passed." || { echo "$fails failed."; exit 1; }
