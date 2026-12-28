# Bookings and Events

A booking system for small South African businesses that travel to their customers: pool cleaners, plumbers, tutors, mobile groomers. The same system runs events, because an appointment and an event are both a time, a number of spots and the people who take them.

**Status:** planning. There is no app code yet. This repo holds the [build plan](docs/BUILD-PLAN.md) and a tested draft of the [database](docs/schema.sql).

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

Deposits and paid tickets wait for a payments engine. [What is left out, and why](docs/BUILD-PLAN.md#what-is-left-out-of-the-first-version) has the full list.

## One core for both

```mermaid
flowchart LR
  O["Offering<br/>Pool clean, or Tech meetup"] --> S["Session<br/>a time with a number of spots"]
  R["Resource<br/>worker, room or vehicle"] --> S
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

## Try the database draft

You need PostgreSQL 16 or newer and a superuser login. The script creates a database called `booking_schema_test`, tries to break the rules above, and drops it again.

```bash
PGHOST=localhost PGUSER=postgres ./docs/schema-test.sh
```

It runs 20 checks. One sends 60 people after 10 spots at the same moment and expects exactly 10 to get in.

## Planned stack

Java 25, Spring Boot 4.2, PostgreSQL, Flyway and server-rendered pages with Thymeleaf. It is one app, not a set of services. The reasons are in the [decisions table](docs/BUILD-PLAN.md#decisions).

## In this repo

| File | What it is |
|---|---|
| [docs/BUILD-PLAN.md](docs/BUILD-PLAN.md) | Who it is for, the rules, pages, security, law and build order |
| [docs/schema.sql](docs/schema.sql) | Draft database, to become the first migration |
| [docs/schema-test.sh](docs/schema-test.sh) | The 20 checks on that database |

Built by [Nqobile Sibiya](https://github.com/nqobile-x).
