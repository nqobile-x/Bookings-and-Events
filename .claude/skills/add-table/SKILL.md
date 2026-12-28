---
description: Adds a new business table with its security rules, code and tests. Use when a feature needs to store something new.
argument-hint: "[what it stores]"
---

Add a table for: $ARGUMENTS

1. Read `.claude/rules/database.md` and the end of `V1__booking_core.sql`.
2. First check that no table already fits. If one does, say so and stop.
3. Write the next migration: table, keys, constraints, row level security, policy, grant.
4. Add a line to `database/schema-test.sh` for each thing the database must refuse.
5. Copy the shape of `area/Areas.java` for the queries: the business comes from `CurrentBusiness.get()`, every query names it, and changes are written to `audit_log`.
6. Add the other-business case to `TenantIsolationTest`.
7. Run `./mvnw verify`. `everyBusinessTableHasRowLevelSecurity` finds the new table by itself.
