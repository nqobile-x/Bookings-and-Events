---
paths:
  - "src/main/resources/db/migration/**"
  - "database/**"
---

# Database rules

- New change, new file: `V<next number>__<what_it_does>.sql`. Files already on `main` are finished.
- A table that belongs to a business needs all of these in the same file:
  - `business_id uuid NOT NULL REFERENCES business`, first in the primary key
  - foreign keys that include `business_id`, so a row can't point into another business
  - `ENABLE ROW LEVEL SECURITY`, `FORCE ROW LEVEL SECURITY` and a policy named `same_business`, written like the ones at the end of `V1__booking_core.sql`
  - a `GRANT` to `booking_app` for only what it needs, with no `DELETE` unless the build plan asks for it
- Let the database refuse what must never happen, with a constraint. Then add a line to `database/schema-test.sh` that tries it.
- Times are `timestamptz`. Repeating times are local `time` plus the business's time zone.
- Money is a whole number of cents.
