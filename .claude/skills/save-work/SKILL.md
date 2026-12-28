---
description: Commits the finished work on a branch and pushes it.
argument-hint: "[short description]"
disable-model-invocation: true
---

1. Run `/check-all` if it hasn't passed since the last change.
2. If this is `main`, make a branch named after the work, such as `step-2-owner-diary`.
3. Show `git status` and `git diff --stat`. Stop if there is a secret, a real person's details or a file that doesn't belong.
4. Commit in small pieces with plain messages, such as `feat: add repeat visits`. The author is the person whose git name is set here. Add no co-author line, session link or "generated with" text.
5. Check the messages with `git log origin/main..HEAD --format=%B`.
6. Ask before pushing. Then push the branch and give the link GitHub prints for opening a pull request.
