# OsintKit

A personal OSINT app for Android. Java, no backend, no accounts, no tracking.
Every lookup goes straight from your phone to a public source — nothing is proxied
through a server I run, and nothing is stored.

Built by GitHub Actions: every push to `main` produces a fresh debug APK you can
download from the run's **Artifacts** section.

## Tools

| Tool | What it does | Public source |
|---|---|---|
| Username scan | One handle across 28 sites | each site itself |
| Domain recon | RDAP/WHOIS, A/AAAA/MX/NS/TXT/CAA, certificate hosts | rdap.org, dns.google, crt.sh |
| IP & host intel | Owner, ASN, geo, reverse DNS | ipwho.is, dns.google |
| Email recon | MX, SPF, DMARC, DKIM, breach exposure | dns.google, xposedornot.com |
| Phone intel | Validation, formatting, carrier, area — fully offline | libphonenumber |
| Photo metadata | EXIF, GPS, camera, SHA-256/MD5 | on-device only |
| Hash & encode | MD5, SHA-1/256/512, Base64, hex, URL | on-device only |
| Redirect trace | Follows short links hop by hop | the target host |
| HTTP headers | Status, server, HSTS/CSP/XFO posture | the target host |
| Dork builder | Ready-to-tap search queries | Google, Bing, GitHub, others |

## Build locally

You need JDK 17 and the Android SDK (Android Studio is the easy path).

```bash
git clone https://github.com/<you>/OsintKit.git
cd OsintKit
gradle :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

Android Studio will offer to generate the Gradle wrapper on first sync — accept it,
then `./gradlew :app:assembleDebug` works too.

## Build on GitHub Actions

Push to `main` (or run the workflow by hand from the Actions tab):

1. Actions → **Build OsintKit APK** → latest run
2. Download the **OsintKit-debug-apk** artifact
3. Sideload the APK — you will need to allow installs from unknown sources

Tagging a commit `v1.0.0` also publishes the APK as a GitHub Release.

## Adding a tool

1. Write a class in `modules/` with `public static List<Result> run(Context, String)`
2. Register it in `ToolRegistry.all()`

It appears in the grid automatically. No other wiring.

## Layout

```
app/src/main/java/in/kunal/osintkit/
├── MainActivity.java      tool grid + first-run notice
├── ToolActivity.java      input, background run, results list
├── Tool.java              tool metadata + Runner interface
├── ToolRegistry.java      the list of tools
├── Net.java               HTTP + DNS-over-HTTPS helper
├── Result.java            one result row
├── ResultAdapter.java     result rendering
├── ToolAdapter.java       grid rendering
├── Ui.java                copy / open-link helpers
└── modules/               one file per tool
```

## Scope and limits

- Username checks read HTTP status codes only. Sites that answer 200 for every
  handle (or block scripted requests) show as **inconclusive**, not "not found".
- Carrier and area data is the original allocation, not the ported operator.
- Breach data comes from XposedOrNot's free tier; it is not exhaustive.
- Free APIs rate-limit. If a row says *unreachable*, wait a minute and re-run.

## Use it responsibly

These are public sources, but assembling them about another person is a different
act from reading one page. Use OsintKit on your own footprint, for authorised
security work, or for research. Profiling, tracking or harassing someone with it
can break India's IT Act and DPDP Act, and equivalent laws elsewhere. The app asks
you to acknowledge this on first launch.
