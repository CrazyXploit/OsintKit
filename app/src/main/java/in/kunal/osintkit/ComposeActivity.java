package in.kunal.osintkit;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A Postman-style composer: pick a method, set the URL, headers and body, send it,
 * then read the parsed rows or the raw payload. Requests can be saved and mirrored
 * to a folder the user picks, so they survive an uninstall.
 */
public class ComposeActivity extends AppCompatActivity {

    private static final int REQ_TREE = 201;

    private static final String[] METHODS = {
            "GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS", "CONNECT", "TRACE"
    };

    private final ExecutorService pool = Executors.newSingleThreadExecutor();

    private MaterialToolbar bar;
    private TabLayout tabs;
    private Spinner method;
    private TextInputEditText url;
    private TextInputEditText body;
    private LinearLayout headers;
    private MaterialButton send;
    private RecyclerView parsedList;
    private RecyclerView rawList;
    private ChipGroup rawChips;
    private View requestPane;
    private View rawPane;
    private TextView note;
    private ResultAdapter parsedAdapter;
    private RawAdapter rawAdapter;

    private List<RawLog.Entry> lastEntries = new ArrayList<>();
    private ApiRequest current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_compose);

        bar = findViewById(R.id.bar);
        bar.setNavigationIcon(R.drawable.ic_back);
        bar.setNavigationOnClickListener(v -> finish());
        bar.inflateMenu(R.menu.compose);
        bar.setOnMenuItemClickListener(this::onMenu);

        tabs = findViewById(R.id.tabs);
        method = findViewById(R.id.method);
        url = findViewById(R.id.url);
        body = findViewById(R.id.body);
        headers = findViewById(R.id.headers);
        send = findViewById(R.id.send);
        parsedList = findViewById(R.id.parsedList);
        rawList = findViewById(R.id.rawList);
        rawChips = findViewById(R.id.rawChips);
        requestPane = findViewById(R.id.requestPane);
        rawPane = findViewById(R.id.rawPane);
        note = findViewById(R.id.note);

        ArrayAdapter<String> methods = new ArrayAdapter<>(this, R.layout.item_spinner, METHODS);
        methods.setDropDownViewResource(R.layout.item_spinner);
        method.setAdapter(methods);
        method.setSelection(0);

        parsedAdapter = new ResultAdapter();
        parsedList.setLayoutManager(new LinearLayoutManager(this));
        parsedList.setAdapter(parsedAdapter);
        parsedList.setHasFixedSize(true);

        rawAdapter = new RawAdapter();
        rawList.setLayoutManager(new LinearLayoutManager(this));
        rawList.setAdapter(rawAdapter);
        rawList.setHasFixedSize(true);
        rawList.setItemViewCacheSize(4);

        rawChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                rawAdapter.filter(null);
                return;
            }
            View chip = group.findViewById(checkedIds.get(0));
            rawAdapter.filter(chip == null || chip.getTag() == null
                    ? null : String.valueOf(chip.getTag()));
        });

        tabs.addTab(tabs.newTab().setText("Request"));
        tabs.addTab(tabs.newTab().setText("Parsed"));
        tabs.addTab(tabs.newTab().setText("Raw"));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showTab(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        addHeaderRow("", "");
        send.setOnClickListener(v -> send());
        findViewById(R.id.addHeader).setOnClickListener(v -> addHeaderRow("", ""));
        findViewById(R.id.pasteRaw).setOnClickListener(v -> pasteRawDialog());

        note.setText("Saved requests stay after uninstall once you set a backup folder (⋮ menu).");
    }

    private void showTab(int index) {
        requestPane.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        parsedList.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        rawPane.setVisibility(index == 2 ? View.VISIBLE : View.GONE);
    }

    private boolean onMenu(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_send) {
            send();
            return true;
        }
        if (id == R.id.action_save) {
            saveDialog();
            return true;
        }
        if (id == R.id.action_open) {
            openDialog();
            return true;
        }
        if (id == R.id.action_delete) {
            deleteDialog();
            return true;
        }
        if (id == R.id.action_backup) {
            chooseFolder();
            return true;
        }
        if (id == R.id.action_restore) {
            restore();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ form ---

    private void addHeaderRow(String key, String value) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_header, headers, false);
        TextInputEditText k = row.findViewById(R.id.hKeyText);
        TextInputEditText v = row.findViewById(R.id.hValueText);
        k.setText(key);
        v.setText(value);
        row.findViewById(R.id.hDelete).setOnClickListener(x -> headers.removeView(row));
        headers.addView(row);
    }

    private Map<String, String> collectHeaders() {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < headers.getChildCount(); i++) {
            View row = headers.getChildAt(i);
            TextInputEditText k = row.findViewById(R.id.hKeyText);
            TextInputEditText v = row.findViewById(R.id.hValueText);
            String key = k.getText() == null ? "" : k.getText().toString().trim();
            if (key.isEmpty()) {
                continue;
            }
            map.put(key, v.getText() == null ? "" : v.getText().toString().trim());
        }
        return map;
    }

    private static String textOf(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private ApiRequest collect(String name) {
        ApiRequest r = current != null ? current : new ApiRequest();
        r.name = name;
        r.method = METHODS[method.getSelectedItemPosition()];
        r.url = textOf(url);
        r.body = body.getText() == null ? "" : body.getText().toString();
        r.headers.clear();
        for (Map.Entry<String, String> e : collectHeaders().entrySet()) {
            r.headers.add(new ApiRequest.Header(e.getKey(), e.getValue()));
        }
        return r;
    }

    private void load(ApiRequest r) {
        current = r;
        url.setText(r.url);
        body.setText(r.body);
        for (int i = 0; i < METHODS.length; i++) {
            if (METHODS[i].equals(r.method)) {
                method.setSelection(i);
                break;
            }
        }
        headers.removeAllViews();
        if (r.headers.isEmpty()) {
            addHeaderRow("", "");
        } else {
            for (ApiRequest.Header h : r.headers) {
                addHeaderRow(h.key, h.value);
            }
        }
        tabs.selectTab(tabs.getTabAt(0));
        note.setText("Loaded: " + r.displayName());
    }

    // ------------------------------------------------------------------ send ---

    private void send() {
        String bodyText = body.getText() == null ? "" : body.getText().toString();
        if (RawRequestParser.looksRaw(bodyText)) {
            RawRequestParser.Parsed split = RawRequestParser.parse(bodyText);
            if (split.ok) {
                applyParsed(split);
                note.setText("Split the paste into " + split.method + " " + split.url
                        + " · " + split.headers.size() + " headers");
            } else {
                note.setText("Could not read that as a request: " + split.message);
            }
        }

        String raw = textOf(url);
        if (raw.isEmpty()) {
            Ui.toast(this, "Enter a request URL");
            return;
        }
        final String finalUrl = raw.startsWith("http://") || raw.startsWith("https://")
                ? raw : "https://" + raw;
        final String verb = METHODS[method.getSelectedItemPosition()];
        final Map<String, String> hdrs = collectHeaders();
        final String payload = body.getText() == null ? "" : body.getText().toString();

        send.setEnabled(false);
        note.setText("Sending " + verb + " …");

        pool.execute(() -> {
            long started = System.currentTimeMillis();
            List<Result> rows = new ArrayList<>();
            List<RawLog.Entry> entries;
            String summary;
            try {
                RawLog.begin();
                Net.Res r = Net.fetch(finalUrl, verb, hdrs, payload, 30000);
                long ms = System.currentTimeMillis() - started;

                rows.add(new Result("Status", String.valueOf(r.code),
                        r.ok() ? Result.OK : Result.BAD));
                rows.add(new Result("Time", ms + " ms", Result.INFO));
                String ct = r.header("Content-Type");
                if (ct != null) {
                    rows.add(new Result("Content-Type", ct, Result.INFO));
                }
                rows.add(new Result("Received", r.body.length() + " chars", Result.INFO));
                if (r.note != null) {
                    rows.add(new Result("Method override",
                            "PATCH was sent as POST with X-HTTP-Method-Override", Result.WARN));
                }
                rows.addAll(explain(r, finalUrl));
                if (r.body.isEmpty()) {
                    rows.add(new Result("Body", "empty — the server sent nothing back", Result.WARN));
                } else {
                    rows.addAll(JsonFlat.rows(r.body));
                }
                summary = verb + " " + r.code + " · " + ms + " ms";
            } catch (Exception e) {
                rows.addAll(diagnose(e));
                summary = "Failed: " + e.getClass().getSimpleName();
            } finally {
                entries = RawLog.end();
            }

            final List<Result> done = rows;
            final List<RawLog.Entry> captured = entries;
            final String summaryText = summary;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                lastEntries = captured;
                parsedAdapter.submit(done);
                rawAdapter.setEntries(captured);
                buildChips(captured);
                send.setEnabled(true);
                note.setText(summaryText);
                tabs.selectTab(tabs.getTabAt(1));
            });
        });
    }

    /** Puts a parsed request into the form so you can see and edit what was read. */
    private void applyParsed(RawRequestParser.Parsed p) {
        for (int i = 0; i < METHODS.length; i++) {
            if (METHODS[i].equals(p.method)) {
                method.setSelection(i);
                break;
            }
        }
        url.setText(p.url);
        body.setText(p.body);
        headers.removeAllViews();
        if (p.headers.isEmpty()) {
            addHeaderRow("", "");
        } else {
            for (ApiRequest.Header h : p.headers) {
                addHeaderRow(h.key, h.value);
            }
        }
    }

    private void pasteRawDialog() {
        EditText input = new EditText(this);
        input.setHint("POST /path HTTP/1.1\nhost: example.com\ncontent-type: application/json\n\n{\"key\":\"value\"}");
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setTextSize(11f);
        input.setTypeface(Typeface.MONOSPACE);
        input.setMinLines(8);
        input.setMaxLines(14);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(input);
        scroll.setPadding(dp(16), dp(8), dp(16), 0);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Paste a raw request")
                .setView(scroll)
                .setPositiveButton("Split it", (d, w) -> {
                    RawRequestParser.Parsed p = RawRequestParser.parse(
                            input.getText() == null ? "" : input.getText().toString());
                    if (!p.ok) {
                        Ui.toast(this, p.message);
                        return;
                    }
                    applyParsed(p);
                    tabs.selectTab(tabs.getTabAt(0));
                    note.setText("Read " + p.method + " " + p.url + " · "
                            + p.headers.size() + " headers · " + p.body.length() + " body chars");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    /** Extra rows that explain a response instead of only printing a number. */
    private static List<Result> explain(Net.Res r, String baseUrl) {
        List<Result> out = new ArrayList<>();
        if (r.code >= 300 && r.code < 400) {
            String loc = r.header("Location");
            if (loc != null) {
                out.add(new Result("Redirect — not followed", loc, Result.WARN,
                        absolute(baseUrl, loc)));
                out.add(new Result("Why the body is empty",
                        "The composer does not follow redirects. Send that URL as the target instead.",
                        Result.INFO));
            }
        }
        if (r.code == 401 || r.code == 403) {
            out.add(new Result("Blocked",
                    "The server refused it. Usually bot protection — copy the user-agent, "
                            + "cookie and referer from the original capture.", Result.WARN));
        }
        if (r.code == 429) {
            out.add(new Result("Rate limited", "Too many requests — wait a minute.", Result.WARN));
        }
        if (r.code >= 500) {
            out.add(new Result("Server error", "The problem is on their side, not yours.", Result.WARN));
        }
        return out;
    }

    private static String absolute(String base, String location) {
        try {
            return java.net.URI.create(base).resolve(location).toString();
        } catch (Exception e) {
            return location;
        }
    }

    /** Turns a thrown exception into something you can act on. */
    private static List<Result> diagnose(Exception e) {
        List<Result> out = new ArrayList<>();
        String type = e.getClass().getSimpleName();
        String msg = e.getMessage() == null ? "(no message)" : e.getMessage();
        out.add(new Result("Error type", type, Result.BAD));
        out.add(new Result("Message", msg, Result.BAD));

        String low = (type + " " + msg).toLowerCase(java.util.Locale.US);
        String hint;
        if (e instanceof java.net.UnknownHostException) {
            hint = "That host did not resolve. Check the spelling, and that data or Wi-Fi is on.";
        } else if (e instanceof java.net.SocketTimeoutException) {
            hint = "The server did not answer in time. Retry, or try on Wi-Fi.";
        } else if (low.contains("cleartext")) {
            hint = "Android blocks plain http://. Use https:// — captured requests are upgraded for this reason.";
        } else if (low.contains("ssl") || low.contains("certificate") || low.contains("cert")) {
            hint = "TLS failed: the server rejected the handshake, or its certificate does not match the host.";
        } else if (low.contains("refused")) {
            hint = "Connection refused — wrong port, or the service is down.";
        } else if (e instanceof java.net.ProtocolException) {
            hint = "Android's HTTP stack rejected that verb.";
        } else {
            hint = "Open the Raw tab to see exactly what was sent.";
        }
        out.add(new Result("What to try", hint, Result.WARN));
        return out;
    }

    private void buildChips(List<RawLog.Entry> entries) {
        rawChips.removeAllViews();
        addChip("All", null, true);
        for (String host : rawAdapter.hosts()) {
            addChip(host, host, false);
        }
    }

    private void addChip(String text, String host, boolean checked) {
        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setTag(host);
        chip.setCheckable(true);
        chip.setChecked(checked);
        chip.setTextSize(12f);
        rawChips.addView(chip);
    }

    // ---------------------------------------------------------------- saving ---

    private void saveDialog() {
        EditText name = new EditText(this);
        name.setHint("Name this request");
        name.setText(current == null || current.name == null ? "" : current.name);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Save request")
                .setView(name)
                .setPositiveButton("Save", (d, w) -> {
                    String label = name.getText().toString().trim();
                    ApiRequest r = collect(label);
                    if (r.url.isEmpty()) {
                        Ui.toast(this, "Nothing to save — add a URL first");
                        return;
                    }
                    if (r.name.isEmpty()) {
                        r.name = r.method + " " + r.url.replaceFirst("^https?://", "");
                    }
                    ApiStore.upsert(this, r);
                    current = r;
                    boolean mirrored = ApiBackup.mirror(this, ApiStore.load(this));
                    Ui.toast(this, mirrored
                            ? "Saved and backed up to your folder"
                            : "Saved on this phone — set a backup folder to survive reinstall");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openDialog() {
        final List<ApiRequest> list = ApiStore.load(this);
        if (list.isEmpty()) {
            Ui.toast(this, "No saved requests yet");
            return;
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            names[i] = list.get(i).displayName();
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Saved requests")
                .setItems(names, (d, which) -> load(list.get(which)))
                .setNegativeButton("Close", null)
                .show();
    }

    private void deleteDialog() {
        final List<ApiRequest> list = ApiStore.load(this);
        if (list.isEmpty()) {
            Ui.toast(this, "No saved requests yet");
            return;
        }
        String[] names = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            names[i] = list.get(i).displayName();
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete a saved request")
                .setItems(names, (d, which) -> {
                    ApiRequest r = list.get(which);
                    ApiStore.delete(this, r.id);
                    if (current != null && current.id != null && current.id.equals(r.id)) {
                        current = null;
                    }
                    ApiBackup.mirror(this, ApiStore.load(this));
                    Ui.toast(this, "Deleted");
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // ---------------------------------------------------------------- backup ---

    private void chooseFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_TREE);
        } catch (Exception e) {
            Ui.toast(this, "No file manager found");
        }
    }

    private void restore() {
        if (ApiBackup.folder(this) == null) {
            Ui.toast(this, "Pick a backup folder first");
            return;
        }
        List<ApiRequest> incoming = ApiBackup.read(this);
        if (incoming.isEmpty()) {
            Ui.toast(this, "No " + ApiBackup.FILE_NAME + " in that folder");
            return;
        }
        int added = ApiStore.merge(this, incoming);
        note.setText("Restored " + incoming.size() + " requests (" + added + " new)");
        Ui.toast(this, "Restored " + incoming.size() + " requests");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_TREE || resultCode != RESULT_OK || data == null
                || data.getData() == null) {
            return;
        }
        Uri tree = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(tree,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception ignored) {
            // some providers do not offer persistable grants
        }
        ApiBackup.setFolder(this, tree);
        boolean ok = ApiBackup.mirror(this, ApiStore.load(this));
        note.setText(ok
                ? "Backup folder set · " + ApiBackup.FILE_NAME + " written"
                : "Folder set, but writing the file failed");
        Ui.toast(this, ok ? "Backup folder set" : "Could not write to that folder");
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }
}
