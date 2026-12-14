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
import in.kunal.osintkit.modules.HttpHeaders;
import in.kunal.osintkit.modules.IfscLookup;
import in.kunal.osintkit.modules.IpIntel;
import in.kunal.osintkit.modules.InstagramProfile;
import in.kunal.osintkit.modules.PhoneIntel;
import in.kunal.osintkit.modules.PincodeLookup;
import in.kunal.osintkit.modules.RedirectTrace;
import in.kunal.osintkit.modules.TaxIdCheck;
import in.kunal.osintkit.modules.UsernameScan;
import in.kunal.osintkit.modules.VehicleRto;

/** The single place where tools are registered. Add a tool here and it shows up in the grid. */
public final class ToolRegistry {

    private ToolRegistry() {
    }

    public static List<Tool> all() {
        List<Tool> tools = new ArrayList<>();

        tools.add(new Tool("compose", "API composer",
                "Any method, headers, body — save and replay", R.drawable.ic_tool_compose,
                "", false, null, ComposeActivity.class));

        tools.add(new Tool("username", "Username scan",
                "One handle across 13 status-verified sites", R.drawable.ic_tool_username,
                "e.g. torvalds", false,
                UsernameScan::run));

        tools.add(new Tool("instagram", "Instagram profile",
                "Followers, bio, verified — public data only", R.drawable.ic_tool_instagram,
                "e.g. cristiano  ·  post:<code>  ·  or a URL", false,
                InstagramProfile::run));

        tools.add(new Tool("domain", "Domain recon",
                "RDAP/WHOIS, DNS records, certificate hosts", R.drawable.ic_tool_domain,
                "e.g. example.com", false,
                DomainRecon::run));

        tools.add(new Tool("ip", "IP & host intel",
                "Owner, ASN, geo, reverse DNS", R.drawable.ic_tool_ip,
                "e.g. 8.8.8.8 or github.com", false,
                IpIntel::run));

        tools.add(new Tool("email", "Email recon",
                "MX, SPF, DMARC, DKIM, breach exposure", R.drawable.ic_tool_email,
                "e.g. you@example.com", false,
                EmailRecon::run));

        tools.add(new Tool("phone", "Phone intel",
                "Validate, format, carrier, area — offline", R.drawable.ic_tool_phone,
                "e.g. +91 98765 43210", false,
                PhoneIntel::run));

        tools.add(new Tool("ifsc", "IFSC lookup",
                "Bank, branch, address, MICR, NEFT/UPI", R.drawable.ic_tool_ifsc,
                "e.g. HDFC0001234", false,
                IfscLookup::run));

        tools.add(new Tool("pincode", "PIN code lookup",
                "District, state and post offices under a PIN", R.drawable.ic_tool_pincode,
                "e.g. 110001", false,
                PincodeLookup::run));

        tools.add(new Tool("vehicle", "Vehicle plate / RTO",
                "State, RTO office, series — offline", R.drawable.ic_tool_vehicle,
                "e.g. KA01AB1234", false,
                VehicleRto::run));

        tools.add(new Tool("taxid", "PAN · GSTIN · UPI",
                "Structure, GSTIN checksum, UPI provider", R.drawable.ic_tool_taxid,
                "PAN, GSTIN or name@bank", false,
                TaxIdCheck::run));

        tools.add(new Tool("decoder", "Decoder",
                "JWT, Base64, hex, URL, HTML, ROT13, binary", R.drawable.ic_tool_decode,
                "Paste anything encoded", false,
                Decoder::run));

        tools.add(new Tool("hashid", "Hash identifier",
                "What kind of hash is this — offline", R.drawable.ic_tool_hashid,
                "Paste a hash", false,
                HashId::run));

        tools.add(new Tool("dex", "DEX disassembler",
                "APK → dex → smali, on the phone", R.drawable.ic_tool_dex,
                "", false, null, DexActivity.class));

        tools.add(new Tool("apk", "APK analyser",
                "Signature, permissions, dex, native libs", R.drawable.ic_tool_apk,
                "Pick an APK, APKM, XAPK or APKS", true,
                ApkAnalyser::run));

        tools.add(new Tool("exif", "Photo metadata",
                "EXIF, GPS, camera, hashes", R.drawable.ic_tool_exif,
                "Pick a photo", true,
                ExifMeta::run));

        tools.add(new Tool("hash", "Hash & encode",
                "MD5, SHA-1/256/512, Base64, hex, URL", R.drawable.ic_tool_hash,
                "Any text", false,
                HashTool::run));

        tools.add(new Tool("redirect", "Redirect trace",
                "Follow short links hop by hop", R.drawable.ic_tool_redirect,
                "e.g. bit.ly/xxxx", false,
                RedirectTrace::run));

        tools.add(new Tool("headers", "HTTP headers",
                "Status, server, security headers", R.drawable.ic_tool_headers,
                "e.g. example.com", false,
                HttpHeaders::run));

        tools.add(new Tool("dork", "Dork builder",
                "Ready-made search queries you can tap", R.drawable.ic_tool_dork,
                "A name, handle, domain or email", false,
                DorkBuilder::run));

        return tools;
    }

    public static Tool byId(String id) {
        for (Tool t : all()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }
}
