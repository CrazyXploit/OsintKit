package in.kunal.osintkit;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.PopupMenu;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Runs a tool on a background thread, then shows the parsed rows and the raw
 * payload it came from — one collapsible card per request, filterable by site.
 */
public class ToolActivity extends AppCompatActivity {

    public static final String EXTRA_TOOL_ID = "tool";

    private static final int REQ_PICK = 101;

    private enum SortMode { STATUS, AZ }

    private final ExecutorService pool = Executors.newSingleThreadExecutor();

    private Tool tool;
    private TextView bar;
    private TextInputLayout inputWrap;
    private TextInputEditText input;
    private MaterialButton runButton;
    private LinearProgressIndicator progress;
    private Spinner mode;
    private TextView note;
    private View rawPane;
    private ChipGroup rawChips;
    private RecyclerView rawList;
    private View empty;
    private RecyclerView list;
    private TabLayout tabs;
    private ResultAdapter adapter;
    private RawAdapter rawAdapter;

    private SortMode sortMode = SortMode.STATUS;
    private List<Result> last = new ArrayList<>();
    private List<RawLog.Entry> lastEntries = new ArrayList<>();
    private boolean showingRaw = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tool);

        String id = getIntent().getStringExtra(EXTRA_TOOL_ID);
        tool = ToolRegistry.byId(id == null ? "" : id);
        if (tool == null) {
            finish();
            return;
        }

        bar = findViewById(R.id.bar);
        bar.setText(tool.title);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.menuBtn).setOnClickListener(this::showMenu);

        ((TextView) findViewById(R.id.subtitle)).setText(tool.subtitle);
        ((TextView) findViewById(R.id.heroTitle)).setText(tool.title);
        ((TextView) findViewById(R.id.badge)).setText(tool.badge);
        ((android.widget.ImageView) findViewById(R.id.heroIcon)).setImageResource(tool.icon);

        inputWrap = findViewById(R.id.inputWrap);
        input = findViewById(R.id.input);
        runButton = findViewById(R.id.run);
        progress = findViewById(R.id.progress);
        mode = findViewById(R.id.mode);
        note = findViewById(R.id.note);
        rawPane = findViewById(R.id.rawPane);
        rawChips = findViewById(R.id.rawChips);
        rawList = findViewById(R.id.rawList);
        empty = findViewById(R.id.empty);
        list = findViewById(R.id.results);
        tabs = findViewById(R.id.tabs);

        adapter = new ResultAdapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        list.setHasFixedSize(true);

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

        if (tool.operations != null && tool.operations.length > 0) {
            ArrayAdapter<String> modes = new ArrayAdapter<>(this, R.layout.item_spinner, tool.operations);
            modes.setDropDownViewResource(R.layout.item_spinner);
            mode.setAdapter(modes);
            mode.setVisibility(View.VISIBLE);
        }

        tabs.addTab(tabs.newTab().setText("Parsed"));
        tabs.addTab(tabs.newTab().setText("Raw"));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showRaw(tab.getPosition() == 1);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        if (tool.filePicker) {
            inputWrap.setVisibility(View.GONE);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) runButton.getLayoutParams();
            lp.width = LinearLayout.LayoutParams.MATCH_PARENT;
            lp.weight = 0f;
            runButton.setLayoutParams(lp);
            runButton.setText("apk".equals(tool.id) ? "Pick an archive" : "Pick a photo");
            setNote("apk".equals(tool.id)
                    ? "Read on your phone and deleted from cache afterwards — nothing is modified."
                    : "The file stays on your phone — only metadata is read.");
        } else {
            inputWrap.setHint(tool.hint);
            input.setHint(tool.hint);
            setNote("Tap Run. The Raw tab shows exactly what the source returned.");
        }

        runButton.setOnClickListener(v -> {
            if (tool.filePicker) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("apk".equals(tool.id) ? "*/*" : "image/*");
                startActivityForResult(i, REQ_PICK);
            } else {
                execute(input.getText() == null ? "" : input.getText().toString());
            }
        });

        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO) {
                execute(input.getText() == null ? "" : input.getText().toString());
                return true;
            }
            return false;
        });

        render();
    }

    /** One place to update the status line under the button. */
    private void setNote(String base) {
        note.setText(base);
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenuInflater().inflate(R.menu.tool_menu, popup.getMenu());
        MenuItem sortItem = popup.getMenu().findItem(R.id.action_sort);
        if (sortItem != null) {
            sortItem.setVisible(!showingRaw);
        }
        popup.setOnMenuItemClickListener(this::onMenu);
        popup.show();
    }

    private boolean onMenu(MenuItem item) {
        if (item.getItemId() == R.id.action_sort) {
            sortMode = sortMode == SortMode.STATUS ? SortMode.AZ : SortMode.STATUS;
            Ui.toast(this, sortMode == SortMode.STATUS ? "Sorted: found first" : "Sorted: A to Z");
            render();
            return true;
        }
        if (item.getItemId() == R.id.action_copy) {
            copyAll();
            return true;
        }
        return false;
    }

    private void copyAll() {
        if (showingRaw) {
            if (lastEntries.isEmpty()) {
                Ui.toast(this, "Nothing to copy yet");
            } else {
                Ui.copy(this, "Raw response", RawLog.text(lastEntries));
            }
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Result r : adapter.items()) {
            sb.append(r.label).append(": ").append(r.value).append('\n');
        }
        if (sb.length() == 0) {
            Ui.toast(this, "Nothing to copy yet");
        } else {
            Ui.copy(this, "Results", sb.toString().trim());
        }
    }

    private void showRaw(boolean raw) {
        showingRaw = raw;


        View in = raw ? rawPane : list;
        View out = raw ? list : rawPane;
        out.setVisibility(View.GONE);
        in.setAlpha(0f);
        in.setVisibility(View.VISIBLE);
        in.animate().alpha(1f).setDuration(150).start();

        empty.setVisibility(!raw && adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void buildChips(List<RawLog.Entry> entries) {
        rawChips.removeAllViews();
        addChip("All sites", null, entries.size() > 1);
        for (String host : rawAdapter.hosts()) {
            addChip(host, host, false);
        }
        if (rawChips.getChildCount() > 0) {
            Chip first = (Chip) rawChips.getChildAt(0);
            first.setChecked(true);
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

    private static int rank(int kind) {
        switch (kind) {
            case Result.OK:
                return 0;
            case Result.INFO:
                return 1;
            case Result.WARN:
                return 2;
            default:
                return 3;
        }
    }

    private void render() {
        List<Result> sorted = new ArrayList<>(last);
        if (sortMode == SortMode.AZ) {
            Collections.sort(sorted, (a, b) -> a.label.compareToIgnoreCase(b.label));
        } else {
            Collections.sort(sorted, (a, b) -> Integer.compare(rank(a.kind), rank(b.kind)));
        }
        adapter.submit(sorted);
        if (!showingRaw) {
            empty.setVisibility(sorted.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            execute(uri.toString());
        }
    }

    private void execute(String query) {
        if (query == null || query.trim().isEmpty()) {
            Ui.toast(this, "Enter a value first");
            return;
        }

        adapter.clear();
        last = new ArrayList<>();
        lastEntries = new ArrayList<>();
        progress.setVisibility(View.VISIBLE);
        runButton.setEnabled(false);
        setNote("Working…");

        final String q = query.trim();
        pool.execute(() -> {
            long started = System.currentTimeMillis();
            List<Result> results;
            List<RawLog.Entry> entries;
            try {
                RawLog.begin();
                results = tool.modeRunner != null
                        ? tool.modeRunner.run(ToolActivity.this,
                        mode.getSelectedItemPosition(), q)
                        : tool.runner.run(ToolActivity.this, q);
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                results = new ArrayList<>();
                results.add(new Result("Error", msg, Result.BAD));
            } finally {
                entries = RawLog.end();
            }
            long elapsed = System.currentTimeMillis() - started;

            if (entries.isEmpty()) {
                List<RawLog.Entry> offline = new ArrayList<>();
                offline.add(new RawLog.Entry("offline", "Offline tool output", "local",
                        offlineText(results)));
                entries = offline;
            }

            final List<Result> done = results;
            final List<RawLog.Entry> captured = entries;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                last = done;
                lastEntries = captured;
                rawAdapter.setEntries(captured);
                buildChips(captured);
                render();
                progress.setVisibility(View.GONE);
                runButton.setEnabled(true);
                setNote(done.size() + " rows · " + captured.size() + " raw · " + elapsed + " ms");

                boolean failed = done.size() == 1 && done.get(0).kind == Result.BAD;
                if (failed && tabs.getTabAt(1) != null) {
                    tabs.selectTab(tabs.getTabAt(1));
                }
            });
        });
    }

    private static String offlineText(List<Result> results) {
        StringBuilder sb = new StringBuilder();
        sb.append("(no network calls — this tool runs offline)\n\nParsed output:\n");
        for (Result r : results) {
            sb.append("  ").append(r.label).append(": ").append(r.value).append('\n');
        }
        return sb.toString();
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }
}
