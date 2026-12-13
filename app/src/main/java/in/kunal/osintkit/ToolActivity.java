package in.kunal.osintkit;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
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
 * payload it came from, with sorting and copy-out.
 */
public class ToolActivity extends AppCompatActivity {

    public static final String EXTRA_TOOL_ID = "tool";

    private static final int REQ_PICK = 101;

    private enum SortMode { STATUS, AZ }

    private final ExecutorService pool = Executors.newSingleThreadExecutor();

    private Tool tool;
    private MaterialToolbar bar;
    private TextInputLayout inputWrap;
    private TextInputEditText input;
    private MaterialButton runButton;
    private LinearProgressIndicator progress;
    private TextView note;
    private TextView rawText;
    private View rawScroll;
    private View empty;
    private RecyclerView list;
    private TabLayout tabs;
    private ResultAdapter adapter;

    private SortMode sortMode = SortMode.STATUS;
    private List<Result> last = new ArrayList<>();
    private String lastRaw = "";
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
        bar.setTitle(tool.title);
        bar.setNavigationIcon(R.drawable.ic_back);
        bar.setNavigationOnClickListener(v -> finish());
        bar.inflateMenu(R.menu.tool_menu);
        bar.setOnMenuItemClickListener(this::onMenu);

        ((TextView) findViewById(R.id.subtitle)).setText(tool.subtitle);

        inputWrap = findViewById(R.id.inputWrap);
        input = findViewById(R.id.input);
        runButton = findViewById(R.id.run);
        progress = findViewById(R.id.progress);
        note = findViewById(R.id.note);
        rawText = findViewById(R.id.rawText);
        rawScroll = findViewById(R.id.rawScroll);
        empty = findViewById(R.id.empty);
        list = findViewById(R.id.results);
        tabs = findViewById(R.id.tabs);

        adapter = new ResultAdapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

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
            runButton.setText("Pick a photo");
            note.setText("The file stays on your phone — only metadata is read.");
        } else {
            inputWrap.setHint(tool.hint);
            input.setHint(tool.hint);
            note.setText("Tap Run. The Raw tab shows exactly what the source returned.");
        }

        runButton.setOnClickListener(v -> {
            if (tool.filePicker) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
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
            if (lastRaw.isEmpty()) {
                Ui.toast(this, "Nothing to copy yet");
            } else {
                Ui.copy(this, "Raw response", lastRaw);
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
        MenuItem sortItem = bar.getMenu().findItem(R.id.action_sort);
        if (sortItem != null) {
            sortItem.setVisible(!raw);
        }

        View in = raw ? rawScroll : list;
        View out = raw ? list : rawScroll;
        out.setVisibility(View.GONE);
        in.setAlpha(0f);
        in.setVisibility(View.VISIBLE);
        in.animate().alpha(1f).setDuration(150).start();

        if (raw) {
            rawText.setText(lastRaw.isEmpty() ? "(run a tool first)" : lastRaw);
            empty.setVisibility(View.GONE);
        } else {
            empty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        }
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
        lastRaw = "";
        progress.setVisibility(View.VISIBLE);
        runButton.setEnabled(false);
        note.setText("Working…");

        final String q = query.trim();
        pool.execute(() -> {
            long started = System.currentTimeMillis();
            List<Result> results;
            String raw;
            try {
                RawLog.begin();
                results = tool.runner.run(ToolActivity.this, q);
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                results = new ArrayList<>();
                results.add(new Result("Error", msg, Result.BAD));
            } finally {
                raw = RawLog.end();
            }
            if (raw.startsWith("(this tool")) {
                raw = offlineDump(results);
            }
            long elapsed = System.currentTimeMillis() - started;

            final List<Result> done = results;
            final String captured = raw;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                last = done;
                lastRaw = captured;
                render();
                progress.setVisibility(View.GONE);
                runButton.setEnabled(true);
                note.setText(done.size() + " rows · " + elapsed + " ms · tap a row to copy or open");

                boolean failed = done.size() == 1 && done.get(0).kind == Result.BAD;
                if (failed && !captured.startsWith("(this tool") && tabs.getTabAt(1) != null) {
                    tabs.selectTab(tabs.getTabAt(1));
                }
            });
        });
    }

    private static String offlineDump(List<Result> results) {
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
