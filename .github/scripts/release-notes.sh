#!/usr/bin/env bash
# Writes the "What's new" part of a GitHub release, in Markdown, on stdout.
#
# The release notes are read by people who run the app, not by developers:
# the website's download page (unlimitedmessaging.app/download/app) shows
# them as they are. So they say what changed for someone using the app, in
# plain English, never "feat(update): ... by @user in #23".
#
# Usage: release-notes.sh [<previous tag>]
#   Without a tag, the newest v* tag is used (the release being built is not
#   tagged yet). Without any tag, the whole history.
#
# With GEMINI_API_KEY set, Gemini rewrites the commit messages since the
# previous release for end users. Without it, or when the call fails or
# returns nothing usable, the fallback is the list of user-facing commit
# subjects (feat, fix, perf...), without their type prefix or PR number.
set -euo pipefail

previous="${1:-$(git tag --list 'v*' --sort=-v:refname | head -n 1)}"
range="${previous:+$previous..}HEAD"

# Subjects and bodies: a squash-merged pull request explains itself in its body.
commits=$(git log --no-merges --format='%s%n%n%b%n---' "$range")
subjects=$(git log --no-merges --format='%s' "$range")

# "feat(ui)!: show the thing (#26)" -> "Show the thing". Internal-only types
# (ci, docs, test, chore, build, refactor, style) are dropped.
fallback() {
  local lines
  lines=$(printf '%s\n' "$subjects" \
    | grep -viE '^(ci|docs|test|tests|chore|build|refactor|style|revert)(\([^)]*\))?!?:' \
    | sed -E 's/^[a-zA-Z]+(\([^)]*\))?!?:[[:space:]]*//; s/[[:space:]]*\(#[0-9]+\)$//' \
    | grep -v '^[[:space:]]*$' \
    | awk '{ print "- " toupper(substr($0, 1, 1)) substr($0, 2) "." }' \
    | sed -E 's/\.\.$/./' || true)
  if [ -z "$lines" ]; then
    lines="- Reliability and maintenance improvements."
  fi
  printf '%s\n' "$lines"
}

gemini() {
  [ -n "${GEMINI_API_KEY:-}" ] || return 1
  [ -n "$commits" ] || return 1

  local prompt request response text
  prompt="You write the release notes of an Android app, Unlimited Messaging. The app turns the user's own Android phone and SIM into an SMS gateway: it sends and receives SMS for their Unlimited Messaging account (the API, n8n, the MCP server) in the background.

The notes are shown to people who install and run the app, on a download page. From the commit messages below, write what changed for them.

Rules:
- Markdown bullet points only (\"- \"), at most 6, no heading, no intro or closing sentence.
- Plain, short, friendly English that a non-developer understands. Say what they can now do or what works better, not how it was built.
- Never mention commit types (feat, fix...), scopes, pull request or issue numbers, usernames, file names, class names, branch names, CI, workflows, tests, documentation, dependencies or refactoring.
- Leave out changes that do not affect people using the app. If nothing affects them, output exactly: - Reliability and maintenance improvements.
- Do not invent anything that the commits do not say.
- Do not use the em dash character; use a comma, a period or a hyphen.

Commits since the previous release:
$commits"

  request=$(jq -n --arg text "$prompt" '{contents: [{parts: [{text: $text}]}]}')
  response=$(curl -sf --max-time 60 \
    "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent" \
    -H "Content-Type: application/json" \
    -H "x-goog-api-key: $GEMINI_API_KEY" \
    --data "$request") || return 1

  # Keep the bullet lines only, whatever the model added around them, and
  # replace any em dash that slipped through.
  text=$(printf '%s' "$response" \
    | jq -r '.candidates[0].content.parts[0].text // empty' 2>/dev/null \
    | sed -E 's/^[*+][[:space:]]+/- /' \
    | grep -E '^- [^[:space:]]' \
    | sed $'s/\xe2\x80\x94/-/g' \
    | head -n 6 || true)
  [ -n "$text" ] || return 1
  printf '%s\n' "$text"
}

if ! gemini; then
  echo "Release notes: Gemini unavailable or empty, using the commit subjects." >&2
  fallback
fi
