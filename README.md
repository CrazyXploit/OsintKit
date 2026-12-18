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
| **India records** | IFSC lookup | Bank, branch, address, MICR, NEFT/UPI flags |
| | PIN code lookup | District, state, every post office under a PIN |
| | Vehicle plate / RTO | State, RTO office, series — offline |
| | PAN · GSTIN · UPI | Structure, GSTIN checksum, UPI provider |
| **Files & apps** | APK analyser | Signature, permissions, dex and native-lib headers, hashes |
| | DEX disassembler | APK → dex → smali, disassembled on demand |
| | Photo metadata | EXIF, GPS, camera, hashes |
| **Encode & crypto** | Decoder | JWT, Base64, hex, URL, HTML entities, ROT13, binary |
| | Hash identifier | What kind of hash a string is |
| | Hash & encode | MD5, SHA-1/256/512, Base64, hex, URL |
| **Research** | Dork builder | Ready-to-tap search queries |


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

The **Instagram** tool has an operation spinner above the input:

| Operation | Input | Returns |
|---|---|---|
| Profile | `cristiano` | handle, name, followers, following, posts, verified, private, avatar URL |
| Posts | `cristiano` | the account's posts — shortcode, kind, permalink for each |
| Highlights | `cristiano` | highlight titles and ids, with cover URLs |
| Reposts | `cristiano` | reposted items, with the original creator's handle |
| Single post | a post link or shortcode | that post's author, caption and link |

Profile, posts, highlights and reposts POST to a public JSON endpoint that needs no
login and no token — the same one a logged-out browser calls, with `Origin` set to
the site that hosts it. Single post resolves a shortcode through a second endpoint.

Not included, on purpose: follower/following lists, active stories, and anything
that needs someone else's session. Those are the parts of a "viewer" site that
turn it into a way to watch a person rather than read a public profile.

Recent posts often come back short — the logged-out page only carries so much — and
the app says so rather than pretending it failed.

## The start screen

The app opens with a short intro — the radar mark pops in, the name and tagline
fade up, then the tool grid staggers in behind it. Behind everything sits a slow
symmetric backdrop: concentric loops with ten spokes rotating at 25 fps, drawn
inside its own view so nothing else repaints. Cards dip slightly when you press
them. A filter box under the header narrows the grid as you type.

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
