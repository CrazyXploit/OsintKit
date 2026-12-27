package in.kunal.osintkit;

import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.modules.ApkAnalyser;
import in.kunal.osintkit.modules.ApkSecrets;
import in.kunal.osintkit.modules.Decoder;
import in.kunal.osintkit.modules.DomainRecon;
import in.kunal.osintkit.modules.DorkBuilder;
import in.kunal.osintkit.modules.EmailRecon;
import in.kunal.osintkit.modules.ExifMeta;
import in.kunal.osintkit.modules.HashId;
import in.kunal.osintkit.modules.HashTool;
import in.kunal.osintkit.modules.IfscLookup;
import in.kunal.osintkit.modules.IpIntel;
import in.kunal.osintkit.modules.PhoneIntel;
import in.kunal.osintkit.modules.PincodeLookup;
import in.kunal.osintkit.modules.ProxyChecker;
import in.kunal.osintkit.modules.TaxIdCheck;
import in.kunal.osintkit.modules.TelegramChannel;
import in.kunal.osintkit.modules.UsernameScan;
import in.kunal.osintkit.modules.VehicleRto;

/**
 * The tools, grouped. Order here is the order on the home screen, and the first
 * time a category is seen decides where its section sits.
 */
public final class ToolRegistry {

    public static final String LAB = "Request lab";
    public static final String PEOPLE = "People & identity";
    public static final String NETWORK = "Network & domains";
    public static final String INDIA = "India records";
    public static final String FILES = "Files & apps";
    public static final String ENCODE = "Encode & crypto";
    public static final String RESEARCH = "Research";

    private ToolRegistry() {
    }

    public static List<Tool> all() {
        List<Tool> t = new ArrayList<>();

        // ---------------------------------------------------------- request lab
        t.add(new Tool("compose", LAB, "API composer",
                "Any method, headers, body",
                "Send a request, read the parsed answer or the raw payload, save it and replay it later.",
                "CORE", new String[]{"http", "api", "replay"},
                R.drawable.ic_tool_compose, "", false, null, ComposeActivity.class));

        // ---------------------------------------------------- people & identity
        t.add(new Tool("username", PEOPLE, "Username scan",
                "13 status-verified sites",
                "One handle checked across sites that answer 200 for a real profile and 404 for a missing one.",
                "ACTIVE", new String[]{"handle", "sites"},
                R.drawable.ic_tool_username, "e.g. torvalds", false,
                UsernameScan::run, null));

        t.add(new Tool("instagram", PEOPLE, "Instagram",
                "Profile, posts, reels",
                "Public profile with avatar, counts and a grid of posts and highlights you can open and play in the app.",
                "API", new String[]{"profile", "reels", "media"},
                R.drawable.ic_tool_instagram, "", false, null, InstagramActivity.class));

        t.add(new Tool("email", PEOPLE, "Email recon",
                "MX, SPF, DMARC, DKIM",
                "Mail records, domain posture and known breach exposure for an address.",
                "API", new String[]{"dns", "breach"},
                R.drawable.ic_tool_email, "e.g. you@example.com", false,
                EmailRecon::run, null));

        t.add(new Tool("phone", PEOPLE, "Phone intel",
                "Validate, carrier, area",
                "Offline check of a number: validity, formatting, original carrier and area.",
                "OFFLINE", new String[]{"validate", "carrier"},
                R.drawable.ic_tool_phone, "e.g. +91 98765 43210", false,
                PhoneIntel::run, null));

        // ---------------------------------------------------- network & domains
        t.add(new Tool("domain", NETWORK, "Domain recon",
                "RDAP, DNS, certificate hosts",
                "Registration, every DNS record and the hosts that appear in certificate transparency.",
                "API", new String[]{"rdap", "dns", "certs"},
                R.drawable.ic_tool_domain, "e.g. example.com", false,
                DomainRecon::run, null));

        t.add(new Tool("proxy", NETWORK, "Proxy checker",
                "Check one or a whole list",
                "Tests each proxy for HTTP or SOCKS, reports latency and the exit IP, and saves the working ones to a file.",
                "ACTIVE", new String[]{"proxy", "list", "check"},
                R.drawable.ic_tool_proxy, "", false, null, ProxyActivity.class));

        t.add(new Tool("ip", NETWORK, "IP & host intel",
                "Owner, ASN, geo, reverse DNS",
                "Who owns an address, where it sits, its ASN and its reverse DNS name.",
                "API", new String[]{"geo", "asn", "rdns"},
                R.drawable.ic_tool_ip, "e.g. 8.8.8.8 or github.com", false,
                IpIntel::run, null));

        // ------------------------------------------------------- india records
        t.add(new Tool("ifsc", INDIA, "IFSC lookup",
                "Bank branch details",
                "Bank, branch, address, MICR and the NEFT / RTGS / IMPS / UPI flags.",
                "API", new String[]{"bank", "branch"},
                R.drawable.ic_tool_ifsc, "e.g. HDFC0001234", false,
                IfscLookup::run, null));

        t.add(new Tool("pincode", INDIA, "PIN code lookup",
                "District, state, post offices",
                "Every post office under a PIN, with district, state and postal circle.",
                "API", new String[]{"postal", "india"},
                R.drawable.ic_tool_pincode, "e.g. 110001", false,
                PincodeLookup::run, null));

        t.add(new Tool("vehicle", INDIA, "Vehicle plate / RTO",
                "State, RTO office, series",
                "Decodes a registration number offline. Owner details are not public and the tool says so.",
                "OFFLINE", new String[]{"rto", "plate"},
                R.drawable.ic_tool_vehicle, "e.g. KA01AB1234", false,
                VehicleRto::run, null));

        t.add(new Tool("taxid", INDIA, "PAN · GSTIN · UPI",
                "Structure and checksum",
                "PAN holder type, the GSTIN mod-36 checksum and the bank behind a UPI handle.",
                "OFFLINE", new String[]{"pan", "gstin", "upi"},
                R.drawable.ic_tool_taxid, "PAN, GSTIN or name@bank", false,
                TaxIdCheck::run, null));

        // --------------------------------------------------------- files & apps
        t.add(new Tool("apk", FILES, "APK analyser",
                "Signature, permissions, dex",
                "Who signed it, what it asks for and what is inside — before you install it.",
                "CORE", new String[]{"apk", "signature"},
                R.drawable.ic_tool_apk, "Pick an APK, APKM, XAPK or APKS", true,
                ApkAnalyser::run, null));

        t.add(new Tool("secrets", FILES, "APK secret scanner",
                "API keys, tokens, endpoints",
                "Pulls every string out of an APK and matches it against a set of secret and URL rules.",
                "CORE", new String[]{"apk", "secrets", "leaks"},
                R.drawable.ic_tool_secrets, "Pick an APK", true,
                ApkSecrets::run, null));

        t.add(new Tool("exif", FILES, "Photo metadata",
                "EXIF, GPS, camera, hashes",
                "Camera, timestamps, embedded GPS coordinates and the file's hashes.",
                "OFFLINE", new String[]{"exif", "gps"},
                R.drawable.ic_tool_exif, "Pick a photo", true,
                ExifMeta::run, null));

        // ----------------------------------------------------- encode & crypto
        t.add(new Tool("decoder", ENCODE, "Decoder",
                "JWT, Base64, hex, URL",
                "Tries every common encoding at once and shows whatever decodes cleanly.",
                "OFFLINE", new String[]{"jwt", "base64", "rot13"},
                R.drawable.ic_tool_decode, "Paste anything encoded", false,
                Decoder::run, null));

        t.add(new Tool("hashid", ENCODE, "Hash identifier",
                "What kind of hash is this",
                "Length and alphabet narrow a string down to its likely hash type.",
                "OFFLINE", new String[]{"hash", "id"},
                R.drawable.ic_tool_hashid, "Paste a hash", false,
                HashId::run, null));

        t.add(new Tool("hash", ENCODE, "Hash & encode",
                "MD5, SHA-1/256/512, Base64",
                "Hashes and encodings for any text, computed on the phone.",
                "OFFLINE", new String[]{"sha", "md5", "hex"},
                R.drawable.ic_tool_hash, "Any text", false,
                HashTool::run, null));

        // ------------------------------------------------------------- research
        t.add(new Tool("telegram", RESEARCH, "Telegram channel",
                "Public channel posts",
                "Reads the public web preview of a Telegram channel and lists its recent posts.",
                "API", new String[]{"telegram", "channel"},
                R.drawable.ic_tool_telegram, "e.g. durov or t.me/durov", false,
                TelegramChannel::run, null));

        t.add(new Tool("dork", RESEARCH, "Dork builder",
                "Ready-made search queries",
                "Search queries for a name, handle, domain or email — tap one to run it in the browser.",
                "CORE", new String[]{"search", "queries"},
                R.drawable.ic_tool_dork, "A name, handle, domain or email", false,
                DorkBuilder::run, null));

        return t;
    }

    public static Tool byId(String id) {
        for (Tool tool : all()) {
            if (tool.id.equals(id)) {
                return tool;
            }
        }
        return null;
    }
}
