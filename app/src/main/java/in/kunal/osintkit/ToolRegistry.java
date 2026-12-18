package in.kunal.osintkit;

import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.modules.ApkAnalyser;
import in.kunal.osintkit.modules.Decoder;
import in.kunal.osintkit.modules.DomainRecon;
import in.kunal.osintkit.modules.DorkBuilder;
import in.kunal.osintkit.modules.EmailRecon;
import in.kunal.osintkit.modules.ExifMeta;
import in.kunal.osintkit.modules.HashId;
import in.kunal.osintkit.modules.HashTool;
import in.kunal.osintkit.modules.IfscLookup;
import in.kunal.osintkit.modules.InstagramProfile;
import in.kunal.osintkit.modules.IpIntel;
import in.kunal.osintkit.modules.PhoneIntel;
import in.kunal.osintkit.modules.PincodeLookup;
import in.kunal.osintkit.modules.TaxIdCheck;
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
                "Any method, headers, body — save and replay",
                R.drawable.ic_tool_compose, "", false, null, ComposeActivity.class));

        // ---------------------------------------------------- people & identity
        t.add(new Tool("username", PEOPLE, "Username scan",
                "One handle across 13 status-verified sites",
                R.drawable.ic_tool_username, "e.g. torvalds", false,
                UsernameScan::run, null));

        t.add(new Tool("instagram", PEOPLE, "Instagram",
                "Pick an operation — profile, posts, highlights, reposts",
                R.drawable.ic_tool_instagram,
                "Username, post link, or shortcode",
                new String[]{"Profile", "Posts", "Highlights", "Reposts", "Single post"},
                InstagramProfile::run));

        t.add(new Tool("email", PEOPLE, "Email recon",
                "MX, SPF, DMARC, DKIM, breach exposure",
                R.drawable.ic_tool_email, "e.g. you@example.com", false,
                EmailRecon::run, null));

        t.add(new Tool("phone", PEOPLE, "Phone intel",
                "Validate, format, carrier, area — offline",
                R.drawable.ic_tool_phone, "e.g. +91 98765 43210", false,
                PhoneIntel::run, null));

        // ---------------------------------------------------- network & domains
        t.add(new Tool("domain", NETWORK, "Domain recon",
                "RDAP/WHOIS, DNS records, certificate hosts",
                R.drawable.ic_tool_domain, "e.g. example.com", false,
                DomainRecon::run, null));

        t.add(new Tool("ip", NETWORK, "IP & host intel",
                "Owner, ASN, geo, reverse DNS",
                R.drawable.ic_tool_ip, "e.g. 8.8.8.8 or github.com", false,
                IpIntel::run, null));

        // ------------------------------------------------------- india records
        t.add(new Tool("ifsc", INDIA, "IFSC lookup",
                "Bank, branch, address, MICR, NEFT/UPI",
                R.drawable.ic_tool_ifsc, "e.g. HDFC0001234", false,
                IfscLookup::run, null));

        t.add(new Tool("pincode", INDIA, "PIN code lookup",
                "District, state and post offices under a PIN",
                R.drawable.ic_tool_pincode, "e.g. 110001", false,
                PincodeLookup::run, null));

        t.add(new Tool("vehicle", INDIA, "Vehicle plate / RTO",
                "State, RTO office, series — offline",
                R.drawable.ic_tool_vehicle, "e.g. KA01AB1234", false,
                VehicleRto::run, null));

        t.add(new Tool("taxid", INDIA, "PAN · GSTIN · UPI",
                "Structure, GSTIN checksum, UPI provider",
                R.drawable.ic_tool_taxid, "PAN, GSTIN or name@bank", false,
                TaxIdCheck::run, null));

        // --------------------------------------------------------- files & apps
        t.add(new Tool("apk", FILES, "APK analyser",
                "Signature, permissions, dex, native libs",
                R.drawable.ic_tool_apk, "Pick an APK, APKM, XAPK or APKS", true,
                ApkAnalyser::run, null));

        t.add(new Tool("dex", FILES, "DEX disassembler",
                "APK → dex → smali, on demand",
                R.drawable.ic_tool_dex, "", false, null, DexActivity.class));

        t.add(new Tool("exif", FILES, "Photo metadata",
                "EXIF, GPS, camera, hashes",
                R.drawable.ic_tool_exif, "Pick a photo", true,
                ExifMeta::run, null));

        // ----------------------------------------------------- encode & crypto
        t.add(new Tool("decoder", ENCODE, "Decoder",
                "JWT, Base64, hex, URL, HTML, ROT13, binary",
                R.drawable.ic_tool_decode, "Paste anything encoded", false,
                Decoder::run, null));

        t.add(new Tool("hashid", ENCODE, "Hash identifier",
                "What kind of hash is this — offline",
                R.drawable.ic_tool_hashid, "Paste a hash", false,
                HashId::run, null));

        t.add(new Tool("hash", ENCODE, "Hash & encode",
                "MD5, SHA-1/256/512, Base64, hex, URL",
                R.drawable.ic_tool_hash, "Any text", false,
                HashTool::run, null));

        // ------------------------------------------------------------- research
        t.add(new Tool("dork", RESEARCH, "Dork builder",
                "Ready-made search queries you can tap",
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
