# Crowdyard

Crowdyard is a booking system for small South African businesses that travel to their customers: pool cleaners, plumbers, tutors, mobile groomers. The same system runs events, because an appointment and an event are both a time, a number of spots and the people who take them.

**Status:** the starter app works. You can sign in, each business is kept apart, and the booking database is in place. The booking pages come next. Want to run it? [Start here](docs/START-HERE.md).

## The problem

A one-van business often runs its week from WhatsApp and memory. Two customers on opposite sides of the city get the same morning. A regular visit is forgotten. When a storm comes, the owner phones everyone on the list to find new times.

## What the first version does

| For the owner | For the customer |
|---|---|
| Choose which areas the crew works in on each day | See only the days the crew is nearby |
| Set up repeat visits, such as every second Tuesday | Book without making an account |
| Press **Rain day** to move a day's jobs together | Get the new time with a link to keep it or change it |
| See today's stops in order | Change or cancel from a private link |

Events come straight after that: social events and tech meetups in South Africa, starting with free ones. An organiser publishes a page, people take spots, a waiting list fills the gaps, and a QR code checks guests in at the door.

After events come vendors. An organiser lists the stalls on offer, and food and craft vendors apply with one profile.

Deposits, stall fees and paid tickets wait for a payments engine. [What is left out, and why](docs/BUILD-PLAN.md#what-is-left-out-of-the-first-version) has the full list.

## One core for both

```mermaid
flowchart LR
  O["Offering<br/>Pool clean, or Tech meetup"] --> S["Session<br/>a time with a number of spots"]
  R["Resource<br/>worker, room or DJ"] --> S
  S --> B["Booking<br/>takes one or more spots"]
  C["Customer"] --> B
```

- An **appointment** is a session with 1 spot. It is made at the moment someone books.
- An **event** is a session with many spots. It is published first, and people book into it.

Everything else (holds, changes, cancellations, reminders) works the same way for both.

## Security in short

- **Double bookings are refused by the database itself**, so two people tapping at the same second can't both win.
- **One business can't read another's data.** The app checks this, and so does the database.
- **Few personal details are kept.** Gate and alarm codes are never stored.
- **Private links are stored only as a fingerprint.** Opening a link never changes a booking, because chat apps open links by themselves to show a preview.

The [security section](docs/BUILD-PLAN.md#security) of the plan covers the rest, including POPIA.

## Run it

You need Java 25 and Docker.

```bash
docker compose up -d --wait
./mvnw spring-boot:run      # Windows: .\mvnw.cmd spring-boot:run
```

Open http://localhost:8080 and sign in as `owner@pool.example` with `local-demo-only`. The code arrives in a fake mailbox at http://localhost:8025. These are made-up accounts that exist only on your computer.

`./mvnw verify` runs the tests against a real PostgreSQL. `docker compose run --rm db-checks` tries to break the database rules, and one of its 22 checks sends 60 people after 10 spots at the same moment.

## Stack

Java 25, Spring Boot 4.2, Spring Security 7, PostgreSQL 18, Flyway and server-rendered pages with Thymeleaf. It is one app, not a set of services. The reasons are in the [decisions table](docs/BUILD-PLAN.md#decisions).

## In this repo

| Where | What it is |
|---|---|
| [docs/START-HERE.md](docs/START-HERE.md) | From an empty Windows computer to a running app |
| [docs/BUILD-PLAN.md](docs/BUILD-PLAN.md) | Who it is for, the rules, pages, security, law and build order |
| [docs/PROMPTS.md](docs/PROMPTS.md) | One Claude Code prompt per step, with a check for each |
| [CLAUDE.md](CLAUDE.md) and [.claude](.claude) | Project rules, settings and commands for Claude Code |
| [src](src) | The app and its tests |
| [database](database) | Local logins, and the checks on the database rules |

Built by [Nqobile Sibiya](https://github.com/nqobile-x).
