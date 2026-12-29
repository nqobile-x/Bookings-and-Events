# Crowdyard build plan

**Where it stands:** step 1 is built and tested. [START-HERE.md](START-HERE.md) gets it running, and [PROMPTS.md](PROMPTS.md) has the prompt for each step after it.

Written on 28 December 2026. Prices, laws and software versions were checked that day and will change. The legal notes are a starting point for a developer, not legal advice.

- [Who it is for](#who-it-is-for)
- [One core for appointments and events](#one-core-for-appointments-and-events)
- [Events](#events)
- [Vendors](#vendors)
- [Rules the app follows](#rules-the-app-follows)
- [Data model](#data-model)
- [Pages](#pages)
- [Security](#security)
- [POPIA and other law](#popia-and-other-law)
- [Messages](#messages)
- [What is left out of the first version](#what-is-left-out-of-the-first-version)
- [Build order](#build-order)
- [Decisions](#decisions)
- [Open questions](#open-questions)
- [Sources](#sources)

## Who it is for

The first user owns a business with 1 to 5 workers who drive to customers in one city. Pool cleaning is the running example, because it has repeat visits, travel and weather.

Salons, clinics and restaurants are not the first users. Their customers come to them, and many tools already serve them.

The first version works if an owner runs two full weeks on it, and moving a rained-out day takes minutes instead of an evening of phone calls.

## One core for appointments and events

| Word | Meaning | Appointment | Event |
|---|---|---|---|
| Offering | What can be booked | Pool clean, 1 hour | Tech meetup, 2 hours |
| Session | A time with a number of spots | 1 spot, made when someone books | 80 spots, published first |
| Booking | Someone taking spots | Takes the 1 spot | Takes 1 or more |
| Resource | What can't be in two places | Worker, vehicle | Room, DJ, sound system |
| Series | A repeat | Every second Tuesday at 09:00 | A class every Thursday evening |

A booking moves through these states:

```mermaid
stateDiagram-v2
  [*] --> held: new customer asks
  [*] --> confirmed: known customer, or free event
  held --> confirmed: owner accepts
  held --> expired: hold runs out
  held --> cancelled: customer changes their mind
  confirmed --> cancelled: either side cancels
  confirmed --> attended: job done, or checked in
  confirmed --> no_show: nobody there
```

Held, confirmed, attended and no-show bookings use spots. Expired and cancelled ones give them back.

## Events

Any kind of event fits the core. Social events and tech meetups come first, in South Africa only for now. The order follows money, because free events need no payments engine.

| Kind | Example | What it needs | When |
|---|---|---|---|
| Free | Tech meetup, workshop, book club | Publish, share page, spots, waiting list, QR check-in | Step 5 |
| Paid, small | Paid workshop, comedy night | All of the above, plus payments and refunds | Step 7 |
| Private | Birthday, year-end function | A quote, a deposit and a changing guest list | After step 7 |
| Large | Festival, stadium show | Seat maps, many gates at once, crowd safety plans | Not planned |

Organisers of tech events in South Africa already have good free tools. This system earns its place when one business does both, for example a tutor who takes private lessons and also runs a Saturday workshop from the same diary.

## Vendors

An event needs food stalls, sound, decor and a photographer. There are two different jobs here, and the core covers both.

| Job | Who pays whom | How it fits the core | When |
|---|---|---|---|
| **A vendor wants a stall** at a market or festival | Vendor pays the organiser | A stall type, such as "food, 3 by 3 metres", is a session with a number of spots. An application is a booking that uses no spot until the organiser accepts it | Step 6 |
| **An organiser wants a supplier**, such as sound or catering | Organiser pays the vendor | The supplier is a resource with a diary, and a request is a held booking | Step 10, with creators and DJs |

Stalls come first. South African markets and shows run their own forms: one public list has about 40 organisers who take applications, each through its own page, email, PDF or online form. A vendor who trades at five markets fills in five forms. Here they keep one profile and apply with it.

Finding suppliers comes later, because directories for that already exist and an empty one helps nobody. The stall step brings in vendors who can then fill it.

What the stall step needs:

- Stall types on an event, each with a size, a number of stalls, a price and what is included, such as power.
- A vendor profile: business name, what they sell, photos and contact details. The vendor chooses which organisers see it.
- An application the organiser accepts, declines or puts on the waiting list, with a reason the vendor can read.
- A tick for "I have seen the Certificate of Acceptability" on food vendors. Regulation R638 of 2018 requires one from the local authority, and it belongs to one premises, so an organiser should ask the city what a temporary stall needs. The app stores the tick and the date, and no copy of the paper.
- Stall fees are arranged outside the app until step 7.

## Rules the app follows

### Which times a customer sees

1. The customer picks a service and an area.
2. The app takes the days the crew works in that area.
3. It takes each worker's hours and removes everything already in their diary.
4. It offers start times every 30 minutes where the job and the travel time fit.
5. If someone else takes the time first, the database refuses the second booking and the page shows the next three open times.

### Who gets confirmed at once

- **New customer:** the time is held for up to 24 hours until the owner accepts or declines. This stops a stranger from filling the diary.
- **Returning customer using their own link:** confirmed at once.
- **Free event:** confirmed at once while there are spots. After that, people join the waiting list.

A hold never outlives the visit. If the visit is tomorrow at 08:00, the hold ends before that.

### Repeat visits

A nightly job makes visits four weeks ahead. Running it twice makes nothing extra, because the database allows one visit per series per day. If a visit clashes with something, it goes on a "needs a time" list for the owner and is never dropped quietly.

### Rain day

1. The owner picks a day, and an area if only part of the city is wet.
2. The app lists the jobs that rain can move and suggests the next free time on a day the crew is in that area.
3. The owner changes any suggestion they don't like. Nothing has been sent yet.
4. The owner presses **Move them**. All moves are saved together, or none are.
5. Each customer gets the new time with a link. The new time stands unless they change it.

Jobs with no open time in the next 7 days stay on the list for the owner to sort out.

### Changes and cancelling

Customers can move or cancel for free in the first version, because no money has changed hands. Moving a booking cancels the old one and makes a new one that points back to it, so the history stays complete.

### Time

Times are stored in UTC and shown in the business's time zone. A series stores local time, because "every Tuesday at 09:00" means 09:00 on the customer's clock.

## Data model

The tables are in the [migrations](../src/main/resources/db/migration), and [schema-test.sh](../database/schema-test.sh) tries to break them.

```mermaid
erDiagram
  BUSINESS ||--o{ OFFERING : sells
  BUSINESS ||--o{ RESOURCE : has
  BUSINESS ||--o{ CUSTOMER : keeps
  BUSINESS ||--o{ AREA : covers
  OFFERING ||--o{ SESSION : "happens as"
  SERIES ||--o{ SESSION : repeats
  SESSION ||--o{ BOOKING : fills
  CUSTOMER ||--o{ BOOKING : makes
  CUSTOMER ||--o{ PLACE : "lives at"
  AREA ||--o{ PLACE : contains
  SESSION ||--o{ RESOURCE_BUSY : uses
  RESOURCE ||--o{ RESOURCE_BUSY : "diary of"
```

Four choices worth knowing before you change anything:

1. **Work and days off share one diary table.** A single rule then stops every kind of clash.
2. **The database counts the spots.** App code never adds or subtracts them, so the count can't drift.
3. **Moving means cancel and rebook.** A booking never changes its session.
4. **Messages go through an outbox.** The booking and the note to send a message are saved together, so a crash can't lose one of them.

Still to add, in the step that needs it:

- **Background jobs** must set the business before each one's work, or they will see no rows. Step 2.
- **Private links** must carry the business as well as the secret, for the same reason. Step 3.
- **A waiting list** and a way to link an event's QR codes to its bookings. Step 5.
- **Stall types, vendor profiles**, a link from a stall session to its event, and a new `applied` state that uses no spots. A held booking does use one, so 30 vendors could not apply for 10 stalls without it. Step 6.

## Pages

| Page | Who | What it does |
|---|---|---|
| `/b/{business}` | Customer | Pick a service, area and time |
| `/m` | Customer | See, move or cancel one booking, from a private link |
| `/app/today` | Owner, worker | Today's stops in order, mark done |
| `/app/week` | Owner | The week, plus the "needs a time" list |
| `/app/rain` | Owner | Move a day's jobs |
| `/app/customers` | Owner | Find, export or erase a customer |
| `/app/setup` | Owner | Services, areas, workers, hours |
| `/e/{event}` | Guest | Event page, from step 5 |
| `/e/{event}/stalls` | Vendor | Stall types and the application form, from step 6 |

Workers see only their own stops, for today and tomorrow. Pages must work on a cheap phone with a weak signal, so they are plain HTML first with very little JavaScript.

## Security

The target is OWASP ASVS 5.0 level 2, with the OWASP Top 10:2025 as the review list.

| Risk | What stops it |
|---|---|
| One business reads another's data | Every query is scoped to the business, and row level security in PostgreSQL blocks it again. A missing row and a forbidden row give the same "not found" answer |
| Someone guesses a private link | The link carries 256 random bits. The database stores only its SHA-256 hash |
| A private link leaks | The secret sits after the `#`, which browsers don't send to servers, so it stays out of logs. The page swaps it for a short session cookie. The link stops working 30 days after the visit |
| A link preview cancels a booking | Opening a link only shows it. Every change needs a button press that sends a POST |
| Someone takes over an owner's account | Argon2id password hashes, a code by email for everyone who signs in, and limits on tries. Passkeys are the next step up, because they can't be typed into a fake page |
| Bots fill the diary | Holds for new customers, limits per phone number and per address, and a challenge when limits are hit |
| A double tap makes two bookings | Each form carries a one-time key, and the database accepts it once |
| Home addresses leak | Only the owner, and the worker on the day, can see an address. Gate and alarm codes are never stored, and the notes box says so |
| Personal details end up in logs | Logs and queued jobs hold ids only |
| A bad dependency | Exact versions in `pom.xml`, scanner images pinned by fingerprint, only GitHub's own CI actions, and dependency and secret scans on every push |
| The app runs with too much power | It signs in to the database as `booking_app`, which owns nothing, and refuses to start as a superuser |

**Sessions, not tokens.** Owners sign in with an ordinary session cookie (HttpOnly, Secure, SameSite). There is no JWT to steal or revoke.

**Room to change the maths.** RSA and elliptic curves are expected to fall to quantum computers one day. The app signs nothing with them. Password hashes carry their own settings, so they can be upgraded when someone signs in, and the host should offer the X25519MLKEM768 key exchange for TLS.

**QR codes at the door.** Each guest's code holds a random number that is looked up in the guest list. It doesn't need a signature, and a post-quantum ML-DSA-65 signature is 3,309 bytes, which is too big for a QR code.

## POPIA and other law

The business that takes the booking is the responsible party. This platform is its operator, so each business needs a written agreement with the platform.

| Topic | What the app does |
|---|---|
| Collect little | Name, one way to reach them, and an address for visits. No ID numbers and no birth dates |
| Keep it briefly (section 14) | Wipe a customer's details 24 months after their last booking. The period is a choice, and the owner can shorten it |
| See or erase | The owner can export or wipe one customer from the customers page |
| Breaches | Report to the Information Regulator through its eServices portal and tell the people affected. There is no minimum size below which a breach need not be reported |
| Hosting abroad (section 72) | Allowed if the other country's law or a contract gives similar protection. Record which one applies |
| Children (sections 34 and 35) | The parent is the customer. A child's name is optional |
| Marketing (section 69) | None in the first version. Booking messages only |

Other laws to know:

- **Consumer Protection Act, section 17.** A business may keep a reasonable deposit or charge a reasonable cancellation fee. It may not charge one when the customer can't come because of death or hospitalisation. This matters from step 7.
- **Consumer Protection Act, section 47.** If a business overbooks and can't deliver, it owes a refund with interest. The spots rule in the database is there for this reason.
- **Direct marketing register.** The National Consumer Commission has extended registration for direct marketers to 31 January 2027. It applies to any business that later uses customer lists for marketing.
- **Safety at Sports and Recreational Events Act.** It covers venues certified for 2,000 people or more. The app caps an event at 1,999 spots. City by-laws can still apply to smaller events, and that is the organiser's job to check.
- **Food at events, R638 of 2018.** Food vendors need a Certificate of Acceptability from the local authority. See [Vendors](#vendors).
- **Employment Services Act.** See the [creators step](#step-10-creators-djs-and-suppliers), because placing people in work brings rules that selling software does not.

## Messages

**First version.** The app sends email by itself. For WhatsApp, the owner taps a button that opens a message already written, and presses send. That costs nothing and needs no approval from Meta.

**Later.** The WhatsApp Business Platform can send reminders by itself, at roughly 15 South African cents each at current rates. Check Meta's rate card before building, because South African prices changed on 1 October 2026.

Meta's terms don't allow AI providers to use the platform where AI is the main thing on offer. This system uses no AI, so its reminders are not affected.

## What is left out of the first version

| Left out | Why | When |
|---|---|---|
| Deposits, stall fees and payments | Needs the payments engine and its refund rules | Step 7 |
| Paid tickets | Same reason | Step 7 |
| Vendor stalls | Free events must work first | Step 6 |
| Automatic WhatsApp | Costs money and needs Meta's approval | Step 8 |
| Best-route maths | Area days solve most of the driving problem | If owners ask |
| Rain forecast | The owner already knows it is raining. Forecast data for business use costs from about 29 euros a month | If owners ask |
| Seat maps and scanning at many gates | Different product, with strong rivals | Not planned |
| A phone app | The website works on a phone | If owners ask |
| AI | Nothing here needs it | Not planned |

## Build order

Each step ends with something that works and a check that proves it.

### Step 0: five conversations

Talk to five owners who travel to customers. Ask how they planned last week and what they did the last time it rained. Don't pitch.

These talks can run beside the building. They decide what step 4 looks like, so finish them before it.

**Done when** three of the five bring up the area or rain problem themselves, and one agrees to try the app. If they don't, change the plan before step 4.

### Step 1: a safe, empty app (built)

Spring Boot app, the first migrations, sign-in with a password and an emailed code, one owner page, and automatic checks: unit, database, browser, OWASP ZAP, dependency and secret scans.

**Done when** `TenantIsolationTest` passes: business B asks for every kind of record that belongs to business A and gets "not found" each time.

### Step 2: the owner's diary

Owner sign-up, services, areas, workers, hours, days off, repeat visits, today and week pages.

**Done when** `SeriesJobTest` passes: the nightly job runs twice and makes each visit once, and a clash lands on the "needs a time" list.

### Step 3: customers book themselves

The booking page, holds, the private link, email, and the ready-written WhatsApp message.

**Done when** two browsers book the same time at once and exactly one wins, and fetching a private link with a preview bot changes nothing.

### Step 4: Rain day

**This is version 1.** Move a day's jobs together, with a review before anything is sent.

**Done when** a test moves 12 jobs and a forced failure on the 7th leaves all 12 where they were. Then one real crew uses the app for two weeks.

### Step 5: free events

Publish an event, share its page, take spots, run a waiting list and check guests in with a QR code at the door. The organiser scans with a phone, and can tick a name off a list when a guest's battery is dead. Start with one social event and one tech meetup.

**Done when** 60 people try for 10 spots in a browser test and exactly 10 get in, a cancellation offers the spot to the first person waiting, and the same QR code can't check in twice.

### Step 6: vendor stalls

An organiser adds stall types to an event. Vendors make a profile once and apply. The organiser accepts, declines or keeps them waiting.

**Done when** 30 vendors apply for 10 food stalls and the organiser can accept exactly 10, one vendor can't see another's application, and an organiser sees only the profiles sent to them.

### Step 7: money

Starts only when the payments engine exists. Money goes straight to each business's own PayFast account, so this system never holds it.

A booking is paid only after four checks on PayFast's notification: the signature, where it came from, the amount, and a confirmation from PayFast's own server. Build the signature from the fields **in the order PayFast sends them**. Sorting them alphabetically is for a different PayFast API and makes real payments fail the check.

**Done when** a payment with a changed amount, a repeated notification and a fake sender are each refused or ignored in tests against PayFast's sandbox.

### Step 8: automatic WhatsApp

Reminders the day before, and rain moves sent without a tap.

**Done when** a customer who opts out gets no more messages, and a failed message shows up on the owner's page.

### Step 9: connect other systems

- **A phone assistant** can list free times and hold one, using a key that allows only those two things.
- **An invoicing app** can receive a draft invoice when a job is marked done.

**Done when** a key for one business is refused at every other business and at every other action.

### Step 10: creators, DJs and suppliers

A page for a creator, the person who manages them, or a supplier such as sound or catering. It shows open dates and takes booking requests. The core already covers it: the creator is the resource, the gig is the session, and a request is a held booking.

Start with small creators. Well-known names are booked through managers and contracts, and they won't move to a new tool until others have proved it.

The system is a tool for creators and managers. It doesn't represent anyone, find them work or take a share of their fee. That choice has a legal reason:

- Section 15 of the Employment Services Act 4 of 2014 says nobody may charge a work seeker a fee for finding them work. Older regulations still allow a small one, reported as up to 7.5% of the pay for a short job.
- Whether a freelance DJ or influencer counts as a work seeker has not been settled. The rules on registering as an agency are unclear too: section 13 was left out when the Act started in 2015, yet the Department still registers agencies.
- A flat price for software stays well away from these questions. **Ask the Department of Employment and Labour, or a labour lawyer, before adding any commission.**

South Africa already has several apps for booking DJs and artists, so repeat step 0 with creators and managers before building this.

## Decisions

| Decision | Why | What would change it |
|---|---|---|
| One app, one database | One developer can run it. A booking and its spots must change together | A part that needs to scale alone |
| PostgreSQL | It can refuse overlapping times and hide rows between businesses by itself | Nothing foreseen |
| Spring Boot 4.2, Java 25 | Free fixes until 31 December 2027. Version 3 no longer gets them | The next long-supported version |
| Server-rendered pages | Fast on weak phones, less code to attack | A page that needs to work offline |
| No customer accounts | One less password to lose. Customers come back a few times a year | Customers asking for a history page |
| Owner accepts new customers | Protects the diary before deposits exist | Deposits, in step 7 |
| A code by email as the second factor | Everyone has email, and there is no app to install | Passkeys, once real owners sign in often |
| Stalls before a supplier directory | Organisers already need the form, and a directory starts empty | Owners in step 0 asking for suppliers |
| Email plus tap-to-send WhatsApp | Free, and no approval to wait for | Owners sending more than about 20 a day |
| Free events before paid ones | They need no payments engine | The engine being ready early |

## Open questions

1. **Who tries it first?** Step 0 should find one real crew.
2. **Where does it run?** Hosting in South Africa is simpler for POPIA. Hosting abroad is often cheaper.
3. **What would owners pay?** Ask what they pay for software now, in step 0.

## Sources

Read on 28 December 2026.

- [PayFast developer documentation](https://developers.payfast.co.za/docs)
- [Meta terms for WhatsApp Business Platform](https://www.facebook.com/legal/Meta-Terms-for-WhatsApp-Business-Platform) and [pricing](https://developers.facebook.com/documentation/business-messaging/whatsapp/pricing)
- [WhatsApp costs in South Africa, The Formula](https://www.theformula.co.za/whatsapp-automation-south-africa/), a secondary source for the price per message
- [POPIA section 72](https://popia.co.za/section-72-transfers-of-personal-information-outside-republic/) and [section 35](https://popia.co.za/section-35-general-authorisation-concerning-personal-information-of-children/)
- [Information Regulator fact sheet on security compromises](https://inforegulator.org.za/2025/08/19/fact-sheet-handling-of-security-compromises/)
- [National Consumer Commission, direct marketer registration](https://thencc.org.za/ncc-extends-closing-date-for-direct-marketer-registration/)
- [Consumer Protection Act, section 17](https://getlawed.co.za/law/acts/consumer-protection-act-68-of-2008/s17-consumer-s-right-to-cancel-advance-reservation-booking-or-order.html)
- [Safety at Sports and Recreational Events Act 2 of 2010](https://www.gov.za/sites/default/files/gcis_document/201409/a22010-ocr.pdf)
- [Employment Services Act 4 of 2014](https://www.saflii.org/za/legis/consol_act/esa2014241.pdf), in a copy updated to 2015, and [a summary of the talent agency question](https://infodot.co.za/question/view/1610), a secondary source for the 7.5% limit
- [Food premises regulations, R638 of 2018](https://www.health.gov.za/wp-content/uploads/2024/10/Regulations-governing-general-hygiene-requirements-for-food-premises-the-transport-of-food-and-related-matters-R638-of-2018.pdf)
- [Organisers who take vendors, Eventza](https://saeventfind.co.za/vendors/organisers)
- [PostgreSQL range types and exclusion constraints](https://www.postgresql.org/docs/current/rangetypes.html)
- [Spring Boot support dates](https://endoflife.date/spring-boot)
- [Open-Meteo pricing](https://open-meteo.com/en/pricing)
