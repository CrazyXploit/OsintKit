# OsintKit

A personal OSINT app for Android. Java, no backend, no accounts, no tracking.
Every lookup goes straight from your phone to a public source — nothing is proxied
through a server, and nothing is stored.

Built by GitHub Actions: every push to `main` produces a fresh debug APK you can
download from the run's **Artifacts** section.

## What's in the app

| Tool | What it does | Public source |
|---|---|---|
| API composer | Any method, headers, body — send, read, save, replay | whatever you point it at |
| Username scan | One handle across 13 sites that answer 200/404 honestly | each site itself |
| Instagram profile | Followers, bio, verified flag, avatar — public data only | ig-k1jod.vercel.app |
| Domain recon | RDAP/WHOIS, A/AAAA/MX/NS/TXT/CAA, certificate hosts | rdap.org, dns.google, crt.sh |
| IP & host intel | Owner, ASN, geo, reverse DNS (two providers) | ipwho.is → ipapi.co, dns.google |
| Email recon | MX, SPF, DMARC, DKIM, breach exposure | dns.google, xposedornot.com |
| Phone intel | Validation, formatting, carrier, area — fully offline | libphonenumber |
| Photo metadata | EXIF, GPS, camera, SHA-256/MD5 | on-device only |
| Hash & encode | MD5, SHA-1/256/512, Base64, hex, URL | on-device only |
| Redirect trace | Follows short links hop by hop | the target host |
| HTTP headers | Status, server, HSTS/CSP/XFO posture | the target host |
| Dork builder | Ready-to-tap search queries | Google, Bing, GitHub, others |
| IFSC lookup | Bank, branch, address, MICR, NEFT/UPI flags | ifsc.razorpay.com |
| PIN code lookup | District, state, every post office under a PIN | api.postalpincode.in |
| Vehicle plate / RTO | State, RTO office, series — fully offline | on-device only |
| PAN · GSTIN · UPI | PAN structure, GSTIN checksum, UPI provider | on-device only |
| Decoder | JWT, Base64, hex, URL, HTML entities, ROT13, binary | on-device only |
| Hash identifier | What kind of hash a string is | on-device only |

## Two views on every result

- **Parsed** — the readable rows, colour-coded by outcome (green found, amber
  inconclusive, red missing/failed). Tap a row to copy it or open its link.
- **Raw** — one collapsible card per HTTP request: the URL, status code, payload
  size and the body itself, pretty-printed. Chips along the top filter to a single
  site, so you can look at just `instagram.com` or just `dns.google` instead of
  scrolling one giant blob. Offline tools list their parsed output as one card.

Sort with the toolbar icon: **found first** (default) or **A–Z**. Copy the whole
result set, or every raw card, with the copy icon.

## Instagram profile

The **Instagram profile** tool calls an HTTPS endpoint and reads only what a
logged-out visitor already sees: handle, display name, follower / following /
post counts, verified flag, private flag, bio, page summary, external link and
avatar URL. No login, no private accounts, no post scraping.

Type `cristiano`, or `post:<shortcode>` for a single post, or paste any full
`https://` URL to point it at a different endpoint. Recent posts usually come
back empty — the logged-out page carries no shortcodes — and the app says so
instead of pretending it failed.

## API composer

A Postman-style screen: pick a verb from GET / POST / PUT / PATCH / DELETE / HEAD /
OPTIONS / CONNECT / TRACE, paste a URL, add any number of headers, write a JSON
body, then Send. Three tabs follow — **Request**, **Parsed** (status, time,
content type, and the JSON flattened into rows) and **Raw** (the exact bytes,
filterable by host).

Notes that matter on Android:

- `PATCH` is not in `HttpURLConnection`'s allowed list. The app sets it directly
  first, and if the runtime refuses, sends `POST` with
  `X-HTTP-Method-Override: PATCH` and tells you it did.
- `CONNECT` is a proxy tunnel verb and is rejected with a clear message.
- Gzip responses are decoded, so `Accept-Encoding: gzip` in your own headers is safe.

### Saving, and surviving an uninstall

Requests save into the app immediately. That storage dies with the app, so there is
also a mirror: **⋮ → Backup folder…**, pick any folder with the system picker, and
every save writes `osintkit-api-requests.json` there.

After reinstalling: **⋮ → Backup folder…** again (pick the same folder), then
**⋮ → Restore from backup**. Requests come back, newest copy winning on conflicts.

## The start screen

The app opens with a short intro — the radar mark pops in, the name and tagline
fade up, then the tool grid staggers in behind it. Behind everything sits a slow
symmetric backdrop: concentric loops with ten spokes rotating at 25 fps, drawn
inside its own view so nothing else repaints. Cards dip slightly when you press
them. A filter box under the header narrows the grid as you type.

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
