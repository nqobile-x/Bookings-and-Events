---
description: Runs every check on the current work and reports what really happened. Use before saying work is finished or saving it.
---

1. Run `./mvnw verify -Pbrowser` (`.\mvnw.cmd` in PowerShell). If Docker isn't running, say so and stop.
2. If a migration or `database/schema-test.sh` changed, run `docker compose run --rm db-checks`.
3. Read the whole diff as a stranger who wants to get in. For each changed line ask:
   - Can one business reach another's data, or a worker reach an owner's page?
   - Does anything trust an id, price, role or time that came from the browser?
   - Does a plain link change something?
   - Does a log, error page or email show something private?
   - What happens with an empty value, a huge value, a double tap, and two people at once?
4. Fix what you find, with a test for each, and run step 1 again.
5. Report the test count from the output, what you fixed, and what you could not check. Never say something passed unless you saw it pass just now.
