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
| APK analyser | Signature, permissions, dex and native-lib headers, hashes | the file itself, on-device |
| DEX disassembler | APK → classes*.dex → smali, with live progress | on-device only |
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

### Pasting a captured request

Copy the whole block out of Burp, Reqable, Via or Charles and drop it in: tap
**Paste raw request**, or just paste it into the body box and hit Send — it is
detected and split automatically.

What it reads: the request line (method + path), every header, the blank line, the
body. HTTP/2 pseudo-headers (`:authority`) and folded continuation lines are
handled, and repeated headers such as two `cookie:` lines are joined.

The URL is rebuilt as `https://<host header><path>`. Three headers are deliberately
**dropped**: `host` (the URL carries it), `content-length` (recomputed for the body
you actually send), and `accept-encoding` (the app decodes gzip itself, and it
cannot decode brotli or zstd). Everything else — user-agent, cookies, referer,
`sec-*`, origin — is sent as captured, because that is usually what makes a
protected endpoint answer.

### When there is no response

The Parsed tab now says why instead of only printing an exception: error type and
message, plus a plain-language cause — DNS failure, timeout, TLS rejection,
connection refused, blocked verb, or cleartext blocked. For HTTP answers it adds
the meaning of the code: a redirect it did not follow (with the `Location` as a
tappable link), a 403 that is usually bot protection, a 429, a 5xx, or an empty
body.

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

## APK analyser

Pick an `.apk`, `.apkm`, `.xapk` or `.apks` and the app opens it as a zip and reads
what is inside:

- SHA-256 / SHA-1 / MD5 of the file, and its container type — single APK, split
  bundle, XAPK, APKM or APKS
- package name, version, min/target SDK, and the flags that matter before you
  install something: **debuggable**, **allowBackup**, test-only
- requested permissions, with the sensitive ones (location, contacts, SMS, call
  log, camera, microphone, storage, query-all-packages, overlay) marked
- signer certificate: subject, issuer, validity, whether it is self-signed, and the
  certificate's SHA-256 fingerprint — the fastest way to tell a repack from the
  original. Falls back to detecting the v2/v3 signing block when there is no v1
  certificate to read
- every `classes*.dex` with its version and class / method / field / string counts,
  read straight from the DEX header
- every `lib/<abi>/*.so` with its ELF class and machine type
- resource and asset totals, plus the full entry list in the Raw tab

The file is copied to cache, read, and deleted. Nothing is modified, repacked,
resigned or executed.

## DEX disassembler

Pick an APK and the app reads every `classes*.dex` with **dexlib2** and disassembles
it to smali with **baksmali** — the same engine `apktool` uses, running on the phone.

- Live progress while it works: which dex, which one of how many, class count, and a
  running seconds counter
- Every class listed by name, with a filter box, sorted
- Tap a class to read its smali, selectable and copyable
- **Save smali as zip** writes the whole tree to a file you pick

It is read-only: smali text goes into the app cache and out to a zip. Nothing is
reassembled, repacked or resigned. `apktool`'s own `b` (build) step is not here on
purpose.

Two costs worth knowing: the APK grows by roughly 5 MB (dexlib2, baksmali and
Guava), and a big APK takes a while — a 20 MB app is tens of thousands of classes
and will run for a minute or two on a phone. The work happens in the app cache and
is deleted at the start of the next run.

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
