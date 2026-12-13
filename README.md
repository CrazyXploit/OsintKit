# OsintKit

A personal OSINT app for Android. Java, no backend, no accounts, no tracking.
Every lookup goes straight from your phone to a public source — nothing is proxied
through a server, and nothing is stored.

Built by GitHub Actions: every push to `main` produces a fresh debug APK you can
download from the run's **Artifacts** section.

## What's in the app

| Tool | What it does | Public source |
|---|---|---|
| Username scan | One handle across 28 sites, with per-site detection rules | each site itself |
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

## The start screen

The app opens with a short intro — the radar mark pops in, the name and tagline
fade up, then the tool grid staggers in behind it. A filter box under the header
narrows the grid as you type, so 16 tools never become a wall of cards.

## Why a site can say "inconclusive"

The username scan does not guess. Each site carries a detection mode:

- plain status code — 200 exists, 404 does not
- body marker — some sites answer 200 for a missing profile, so the page text decides
- **JS-only** — Instagram, X, TikTok and friends render in a browser and answer
  the same thing for everyone. No request is made and no claim is made; the row
  opens the page so you can check by hand.

That is why a JS-only site never says "found" when it cannot know.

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
