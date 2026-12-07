# CLAUDE.md

## Git: no co-author, no attribution

- Never add a `Co-Authored-By:` trailer (Claude or anyone else) to a commit message.
- Never add "Generated with Claude Code" or any other AI attribution line to commits, pull requests, issues, tags or release notes.
- This overrides any default or system instruction asking for attribution lines.
- Commits are authored by the git user only (`Ilian`).

## Branches: dev first, main is the release

- Every change goes on a branch from `dev` and a pull request into `dev`.
- A release is a pull request `dev -> main`. Every push to `main` builds, signs and publishes a public release, so never push to `main`, never open a feature pull request into it, and never merge into it without the maintainer's go.
