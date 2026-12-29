# Crowdyard

Crowdyard is one app for small South African businesses that travel to customers, and for people who run events. An appointment and an event are the same thing underneath: a time, a number of spots and the people who take them.

- What to build and in which order: `docs/BUILD-PLAN.md`. Read the step you are on before you write code.
- The app is called Crowdyard. The name it shows lives in `src/main/resources/application.yml` under `app.name`. Never write it anywhere else in code or pages. The repo keeps its own name, Bookings-and-Events.

## Stack

Java 25, Spring Boot 4.2, Spring Security 7, PostgreSQL 18, Flyway, JdbcClient with plain SQL, Thymeleaf. One app, one database. No JavaScript framework, no JPA, no JWT.

## Commands

On Windows PowerShell use `.\mvnw.cmd`. In Git Bash use `./mvnw`.

| Job | Command |
|---|---|
| Start the database and fake mailbox | `docker compose up -d --wait` |
| Run the app at http://localhost:8080 | `./mvnw spring-boot:run` |
| Unit and database tests (needs Docker) | `./mvnw verify` |
| One test | `./mvnw test -Dtest=TenantIsolationTest` |
| Browser tests too | `./mvnw verify -Pbrowser` |
| Try to break the database rules | `docker compose run --rm db-checks` |

## Rules

1. **Every business table** has `business_id`, row level security and a `same_business` policy. Every query names the business as well. Copy `area/Areas.java`.
2. **Get the business from `CurrentBusiness.get()`**, never from a form, link or header.
3. **Someone else's record gives 404**, the same as one that never existed.
4. **Never edit a migration that is on `main`.** Add the next `V` number.
5. **Every link that changes something is a POST form.** Chat apps open links by themselves.
6. **Log ids only.** No names, phone numbers, emails, addresses, codes or links.
7. **Test first.** Write the test named in the build plan, watch it fail, then write the code. A finished step passes `./mvnw verify -Pbrowser`.
8. **Never weaken a check to make it pass.** If a test or scan is wrong, say why and ask.
9. **Ask before adding a library.** Prefer what Spring and PostgreSQL already do.
10. **Made-up data only**, with `example.com` or `.example` addresses. This repo is public, so no keys, real people or private notes.

## Style

- Small classes by feature (`area`, `signin`), package-private unless something else needs them.
- Plain words in pages and docs, with hyphens in place of long dashes.
- Commits read like `feat: add repeat visits`. The author is the person at the keyboard. Add no co-author, session link or "generated with" line.
