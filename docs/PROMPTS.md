# Prompts for Claude Code

These build Crowdyard, one prompt per piece of work, in order. The [build plan](BUILD-PLAN.md) says what each step means, so the prompts are short.

**How to use them**

1. Start each prompt in a fresh conversation. Type `/clear` first.
2. Paste the prompt. Claude Code shows a plan and waits. Read it, change what you don't like, then say yes.
3. Do the check under the prompt yourself. Move on only when it passes.
4. Type `/save-work` to commit and push it on its own branch. Merge the pull request once the checks on GitHub are green.

The project's own commands:

| Command | What it does |
|---|---|
| `/build-step` | Builds one step, tests first |
| `/check-all` | Runs every check and reviews the changes for holes |
| `/add-table` | Adds a table with its security rules and tests |
| `/save-work` | Commits and pushes, after asking you |

## Prompt 1: meet the project

Nothing gets built here. It proves that your setup works and shows you how the app protects data.

```text
Read CLAUDE.md, docs/BUILD-PLAN.md and the code in src/main. Don't change any files.
1. Make sure Docker is running, then run the tests and tell me the exact number that passed.
2. Explain in plain words how the app stops one business from seeing another's data. Name the file for each part, and tell me which test would fail if that part broke.
3. Explain the sign-in the same way.
4. List anything in the code that disagrees with the build plan.
5. Tell me what step 2 needs that isn't there yet.
```

**Check:** 30 tests passed. You can say in your own words what `CurrentBusiness` and row level security each do.

## Prompt 2: lock the GitHub checks

```text
In .github/workflows/checks.yml, replace each version tag on actions/checkout and actions/setup-java with the full commit fingerprint of that release, and keep the version in a comment. Get the fingerprints from the official actions repositories with git ls-remote, and show me the commands and their output. Change nothing else.
```

**Check:** the checks on GitHub are still green. Then, on GitHub, open **Settings > Rules > Rulesets** and require the three checks before anything merges into `main`.

## Step 2: the owner's diary

### Prompt 3: sign-up and setup pages

```text
/build-step 2, first part: owner sign-up, services, workers and working hours.
Sign-up makes the person, the business and the owner membership together, and sends a code before anything can be used. It must give the same answer when the email is already registered. Passwords need at least 12 characters and nothing else, and block the most common ones. Follow the area pages for the rest. Leave out repeat visits and the week page.
```

**Check:** sign up as a new made-up business, add a service and a worker, and confirm that the two demo businesses can't see them. Sign up again with the same email and see the same message.

### Prompt 4: the diary

```text
/build-step 2, second part: customers, places, days off, one-time bookings made by the owner, and the today and week pages.
The travel time goes into the worker's busy time. When the database refuses a clash, show which booking it clashes with and the next three open times. Erasing a customer wipes their details and keeps the booking history without a name.
```

**Check:** book a worker twice at the same time and read the message. Book a day off over a visit. Erase a customer and look for their name anywhere in the database.

### Prompt 5: repeat visits

```text
/build-step 2, last part: repeat visits, the nightly job and the "needs a time" list.
Write SeriesJobTest first. Cover: the job runs twice, two copies run at once, a clash, a day off, a series that ends, and every second week across the new year. The job must set the business before each business's work and carry on with the others if one fails.
```

**Check:** `SeriesJobTest` passes. Make a weekly visit that clashes with a day off and find it on the "needs a time" list.

## Step 3: customers book themselves

### Prompt 6: open times and the booking page

```text
/build-step 3, first part: the public page at /b/{business}, finding open times, and holds.
Write the open-times code as plain Java with no database, and test it hard: travel time, days off, closing time, today, and a day with nothing open. A hold ends before the visit does. Limit how many holds one phone number or internet address can make.
```

**Check:** open the page in two browsers, pick the same time in both, and press book. One wins, and the other sees three more times.

### Prompt 7: private links and messages

```text
/build-step 3, last part: the private link page at /m, email, and the ready-written WhatsApp message.
The secret sits after the # and is swapped for a short session with a POST. A tiny script is allowed for that one page, as a file and never inline, with a clear message when scripts are off. Store only the SHA-256 of the secret. Send emails from the outbox after the booking is saved, and prove that a mail failure can't lose a booking or send twice.
```

**Check:** open the link, change the time, then cancel. Look in the database and the app's log for the secret. It must be in neither.

## Step 4: Rain day, which finishes version 1

Finish the five owner talks before this one. They may change it.

### Prompt 8: Rain day

```text
/build-step 4. Here is what the owners told me about rainy days: [write what you heard].
If that disagrees with the plan, tell me before you build. Write the test with 12 jobs where the 7th fails first, and prove that all 12 stay where they were.
```

**Check:** move a rained-out day with the demo data and time yourself. It should take a few minutes. Every message waits until you press **Move them**.

### Prompt 9: get ready for a real crew

```text
Version 1 is built. Before a real business uses it, act as an attacker, then as a careful reviewer. Go through OWASP Top 10:2025 one by one against this code, and OWASP ASVS 5.0 level 2 for sign-in, sessions and access. For each finding, name the file, show how it could be used, and fix it with a test. Then write docs/RUNNING.md: what a host must provide, the settings it needs, backups and a tested restore, and what to do on the day of a data breach under POPIA. Don't put it online.
```

**Check:** read every finding. Choose a host, then run `/clear` and ask for help with that host only.

## Step 5: free events

### Prompt 10: events

```text
/build-step 5: publish an event, the page at /e/{event}, taking spots, the waiting list, and check-in with a QR code.
Use the same session and booking tables. Cap an event at 1,999 spots. A code can't check in twice, and the organiser can tick a name by hand. Ask me before adding a QR library, and compare two.
```

**Check:** run a made-up tech meetup with 3 spots and 5 friends. Cancel one and see who gets the spot. Scan the same code twice.

## Step 6: vendor stalls

### Prompt 11: stalls

```text
/build-step 6: stall types on an event, vendor profiles, applying, and accepting or declining.
Add the "applied" state, which uses no spots, and prove that 30 vendors can apply for 10 stalls while only 10 can be accepted. A vendor belongs to no organiser, so tell me first how you will keep one vendor's application from another vendor, and one organiser's from another.
```

**Check:** apply as two vendors to two organisers. Each one sees only what is theirs.

## Step 7: money

Wait until the payments engine exists.

### Prompt 12: deposits, tickets and stall fees

```text
/build-step 7, with PayFast's sandbox only. Read PayFast's current documentation first and quote the lines you rely on. All four checks run before anything is marked paid, and the signature uses the fields in the order PayFast sends them. Money is whole cents. The same notification twice changes nothing the second time. Never write a merchant key into a file.
```

**Check:** pay, fail, cancel and refund in the sandbox. Send yourself a fake notification and see it refused.

## Steps 8 to 10

Read each step in the plan again before you start it, because prices, rules and what owners want will have changed.

```text
/build-step 8. Read Meta's current WhatsApp pricing and terms first, and tell me what one busy business would pay a month before you build anything.
```

```text
/build-step 9, for one system: [name it]. The key can do only what the plan lists, works for one business, can be switched off, and is stored only as a hash.
```

```text
/build-step 10. Start with one kind of person: [creators, DJs or suppliers]. The app takes no share of anyone's fee.
```

## When something breaks

```text
This is broken: [what you did, what you expected, what happened]. Find the cause before you change anything, and tell me what it is and how you know. Then write a test that fails because of it, fix it, and show me the test passing.
```
