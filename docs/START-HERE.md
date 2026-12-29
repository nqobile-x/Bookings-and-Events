# Start here

This gets Crowdyard running on Windows and hands the building to Claude Code. Do the steps in order. Every command goes into **PowerShell**: press Start, type `powershell`, press Enter.

## 1. Install what you need, once

Skip any that you already have.

```powershell
winget install --id Git.Git -e
winget install --id EclipseAdoptium.Temurin.25.JDK -e
winget install --id Docker.DockerDesktop -e
irm https://claude.ai/install.ps1 | iex
```

Close PowerShell and open it again. Start **Docker Desktop** and wait until it says it is running. Then check all four:

```powershell
git --version
java -version
docker version
claude --version
```

`java -version` must say 25. If it shows an older one, the older Java comes first on your PATH.

Claude Code needs a paid Claude plan. The free plan doesn't include it.

## 2. Get the code

```powershell
cd $HOME\Documents
git clone https://github.com/nqobile-x/Bookings-and-Events.git
cd Bookings-and-Events
git config user.name "Your Name"
git config user.email "the email on your GitHub account"
```

The last two lines put your name on the commits you make in this folder only. To keep your email private, use the `noreply` address from GitHub, under **Settings > Emails**.

## 3. Run it

```powershell
docker compose up -d --wait
.\mvnw.cmd spring-boot:run
```

The first run downloads a few hundred megabytes. Later runs don't. When you see `Started BookingsApplication`:

1. Open http://localhost:8080 and press **Sign in**.
2. Use `owner@pool.example` with the password `local-demo-only`.
3. Open http://localhost:8025 in another tab. That is a fake mailbox on your computer. Copy the code from the email.
4. You should see today's three made-up stops.

Now sign out and sign in as `owner@tutor.example`, with the same password. You see a different business, with none of the first one's data. That separation is the most important thing in this app.

Press **Ctrl + C** in PowerShell to stop the app.

## 4. Run the checks

```powershell
.\mvnw.cmd verify
```

It starts its own database in Docker and should end with `Tests run: 30, Failures: 0`.

The browser test is separate because it downloads a browser first:

```powershell
.\mvnw.cmd test-compile exec:java
$env:PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD = 1
.\mvnw.cmd verify -Pbrowser
```

That should end with `Tests run: 31`. It saves pictures of each page in `target\pictures`.

## 5. Start Claude Code

From the same folder:

```powershell
claude
```

1. Sign in when the browser opens.
2. Claude Code asks whether you trust this folder. Say yes, because this is your own repo. The project's settings only work after that.
3. Type `/status` and look for **Project settings** in the sources. Then type `/permissions` to see what it may do by itself, what it asks about and what is blocked.
4. Paste the first prompt from [PROMPTS.md](PROMPTS.md).

## What the project settings do

They are in [.claude/settings.json](../.claude/settings.json).

| Setting | Effect |
|---|---|
| Runs without asking | Tests, database start and read-only git commands |
| Asks you first | Commits, pushes, deleting files, and changes to `pom.xml`, the GitHub checks or these settings |
| Blocked | Reading `.env` and key files, force pushes, `git reset --hard`, and edits to finished migrations |
| Credit lines off | Commits and pull requests carry your name only |

The blocks stop mistakes. They are not a wall: a program that Claude Code runs could still open a blocked file. So keep real passwords out of this folder.

## Update requests on GitHub

Once a week GitHub may open pull requests that update a library. Merge one only when all three of its checks are green. If a check fails, leave it open and ask Claude Code to look at it.

## If something goes wrong

| You see | Do this |
|---|---|
| `error during connect` or `Cannot connect to the Docker daemon` | Docker Desktop isn't running. Start it and try again |
| `Port 8080 was already in use` | Another copy is running. Stop it with Ctrl + C in its window |
| `migration checksum mismatch` | A finished migration was edited. Undo the edit, then run `docker compose down -v`, which deletes your local made-up data, and start again |
| The code email doesn't come | Look at http://localhost:8025. After 5 codes in an hour, no more are sent |
| "That email and password don't match" with the right password | After 10 tries you must wait 15 minutes |
