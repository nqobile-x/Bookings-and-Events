---
description: Builds one step of the build plan with tests first. Use when asked to build, start or continue a numbered step.
argument-hint: "[step number: anything extra]"
disable-model-invocation: true
---

Build this step from `docs/BUILD-PLAN.md`, and nothing beyond it: $ARGUMENTS

1. Read that step in the plan, its "Done when" line, and any rules, pages or tables it names. Read the code it touches.
2. Check that the step before it is finished: its "Done when" test exists and `./mvnw verify` passes. If not, stop and say so.
3. Show a short plan before any code: the tables, pages, tests and files, and anything the build plan leaves open, with your pick. Wait for a yes.
4. Work in small pieces. For each one, write the test, see it fail for the right reason, write the least code that passes, and run it again.
5. For each new page or table, add its case to `TenantIsolationTest`: another business gets 404 or no rows.
6. Run `/check-all`.
7. Finish with: what works now and how to try it by hand, what you left out, and anything in the build plan that turned out wrong. Don't start the next step.
