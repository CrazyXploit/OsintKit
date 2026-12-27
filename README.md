# OsintKit

A personal OSINT app for Android. Java, no backend, no accounts, no tracking.
Every lookup goes straight from your phone to a public source — nothing is proxied
through a server, and nothing is stored.

Built by GitHub Actions: every push to `main` produces a fresh debug APK you can
download from the run's **Artifacts** section.

## What's in the app

| Group | Tool | What it does |
|---|---|---|
| **Request lab** | API composer | Any method, headers, body — send, read, save, replay, paste a captured request |
| **People & identity** | Username scan | One handle across 13 sites that answer 200/404 honestly |
| | Instagram | Pick an operation: profile, profile + recent posts, or one post |
| | Email recon | MX, SPF, DMARC, DKIM, breach exposure |
| | Phone intel | Validate, format, carrier, area — fully offline |
| **Network & domains** | Domain recon | RDAP/WHOIS, A/AAAA/MX/NS/TXT/CAA, certificate hosts |
| | IP & host intel | Owner, ASN, geo, reverse DNS (two providers) |
| | Proxy checker | Check one or a .txt list, latency + exit IP, save the working ones |
| **India records** | IFSC lookup | Bank, branch, address, MICR, NEFT/UPI flags |
| | PIN code lookup | District, state, every post office under a PIN |
| | Vehicle plate / RTO | State, RTO office, series — offline |
| | PAN · GSTIN · UPI | Structure, GSTIN checksum, UPI provider |
| **Files & apps** | APK analyser | Signature, permissions, dex and native-lib headers, hashes |
| | APK secret scanner | 27 rules for API keys, tokens, private keys and endpoints (APKLeaks rule set) |
| | Photo metadata | EXIF, GPS, camera, hashes |
| **Encode & crypto** | Decoder | JWT, Base64, hex, URL, HTML entities, ROT13, binary |
| | Hash identifier | What kind of hash a string is |
| | Hash & encode | MD5, SHA-1/256/512, Base64, hex, URL |
| **Research** | Telegram channel | Recent posts of a public channel from t.me/s |
| | Dork builder | Ready-to-tap search queries |


## Two views on every result

- **Parsed** — the readable rows, colour-coded by outcome (green found, amber
  inconclusive, red missing/failed). Tap a row to copy it or open its link.
- **Raw** — one collapsible card per HTTP request: the URL, status code, payload
  size and the body itself, pretty-printed. Chips along the top filter to a single
  site, so you can look at just `instagram.com` or just `dns.google` instead of
  scrolling one giant blob. The body is coloured like a terminal — keys green,
  strings pink, numbers blue, true/false purple, request and status lines in the
  accent — and long lines wrap instead of running off the edge. Offline tools list
  their parsed output as one card.

Sort with the toolbar icon: **found first** (default) or **A–Z**. Copy the whole
result set, or every raw card, with the copy icon.

## Instagram profile

## Instagram

Type a username and get the public profile as a screen, not a wall of text:

- avatar, display name, handle, followers / following / posts, verified and private flags
- a two-column grid of the account's posts and highlights, thumbnails loaded from
  Instagram's CDN
- **tap an image** to see it full screen; **tap a reel or video** and it plays in
  place with a scrubber — `VideoView`, no extra player dependency
- chips filter the grid: All / Posts / Highlights
- **Details** tab for the same data as rows, **Raw** tab for every HTTP payload

Data comes from the public endpoint a logged-out browser uses — profile, posts and
highlights in three requests. Media URLs are whatever that endpoint returns, and
Instagram's CDN links expire after a while, so an old tile may refuse to load; the
app says so rather than hanging.

Not included: follower and following lists. That is the one part of a "viewer" site
that turns a profile reader into a way to map who a person knows, and it is the part
I will not build.

## Look

One skin everywhere: near-black background, crimson accent, hero cards, section
headers. The home screen has a shield header, a **Select a Tool** card with the
count, a search field, then the tools as full-width cards — icon in a tinted box,
title, a badge (CORE / API / OFFLINE / ACTIVE), an accent subtitle, a muted
description and tag words.

Each tool opens with its own hero card and a **terminal panel** for the raw
payload: monospace, colour-coded JSON, one collapsible card per request.

Motion: the intro animation on launch, a slow symmetric loop backdrop behind the
home screen, cards that dip slightly on touch, staggered entrance on first bind.

## Removed in 2.0

HTTP headers and Redirect trace are gone — the API composer does both, better, with
the raw payload and an explanation of every status code. Duplicating them made the
grid longer without adding an answer.

## What was removed, and why

Instagram, X, TikTok, Threads, Pinterest, Medium, Behance, Kaggle, Replit,
HackerOne, TryHackMe, Telegram, Steam, Twitch and Hacker News are no longer in the
username scan. Every one of them either renders in a browser or answers 200 for
handles that do not exist, so their rows were guesses. What is left — 13 sites —
answers 200 for a real profile and 404 for a missing one, which is a result you can
act on.

## Build locally

You need JDK 17 and the Android SDK (Android Studio is the easy path).

```bash
git clone https://github.com/<you>/OsintKit.git
cd OsintKit
gradle :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. Android Studio will offer to
generate the Gradle wrapper on first sync.

## Build on GitHub Actions

Push to `main`, or run the workflow by hand from the Actions tab:

1. Actions → **Build OsintKit APK** → latest run
2. Download the **OsintKit-debug-apk** artifact
3. Sideload the APK — allow installs from unknown sources

Tagging a commit `v1.0.0` also publishes the APK as a GitHub Release.

## Adding a tool

1. Write a class in `modules/` with `public static List<Result> run(Context, String)`
2. Register it in `ToolRegistry.all()` with an icon from `res/drawable/ic_tool_*`

It appears in the grid automatically, and gets the Raw tab, sorting and copy-out
for free — every HTTP call is captured centrally in `Net`, not per tool.

## Layout

```
app/src/main/java/in/kunal/osintkit/
├── MainActivity.java      tool grid + first-run notice
├── ToolActivity.java      input, Parsed/Raw tabs, sorting, copy-out
├── Tool.java              tool metadata + Runner interface
├── ToolRegistry.java      the list of tools
├── Net.java               HTTP + DNS-over-HTTPS helper
├── RawLog.java            captures every request as a separate entry
├── RawAdapter.java        collapsible raw cards
├── Result.java            one result row
├── ResultAdapter.java     result rendering
├── ToolAdapter.java       grid rendering + entrance animation
├── Ui.java                copy / open-link helpers
└── modules/               one file per tool
```

## Scope and limits

- Raw payloads are cut at 12 KB per request. Enough to read a JSON answer, small
  enough that a 2012 phone lays the list out without dropping frames.
- Not included on purpose: the SMC insurance VAHAN endpoint that returns owner
  name, chassis and engine numbers for any plate. That data is restricted under
  the Motor Vehicles Act and the DPDP Act, and it is a stalking tool more than a
  research one. The plate/RTO tool decodes the number and says so.
- Free APIs rate-limit. A 429 is reported as "rate-limited", not as "nothing found".
- Carrier and area data is the original allocation, not the ported operator.
- Breach data comes from XposedOrNot's free tier; it is not exhaustive.
- crt.sh is slow and sometimes returns 502. That row fails alone, not the whole tool.

## Use it responsibly

These are public sources, but assembling them about another person is a different
act from reading one page. Use OsintKit on your own footprint, for authorised
security work, or for research. Profiling, tracking or harassing someone with it
can break India's IT Act and DPDP Act, and equivalent laws elsewhere. The app asks
you to acknowledge this on first launch.
