package in.kunal.osintkit;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import in.kunal.osintkit.modules.ProxyChecker;

/**
 * Checks one proxy or a whole .txt list. Reports protocol, latency and exit IP for
 * each, and can save the working ones to a text file.
 */
public class ProxyActivity extends AppCompatActivity {

    private static final int REQ_OPEN = 401;
    private static final int REQ_SAVE = 402;

    private final ExecutorService pool = Executors.newFixedThreadPool(8);
    private final List<ProxyChecker.Entry> queue = new ArrayList<>();
    private final List<ProxyChecker.Entry> working = new ArrayList<>();
    private final List<Result> rows = new ArrayList<>();

    private TextInputEditText input;
    private MaterialButton checkBtn;
    private MaterialButton loadBtn;
    private LinearProgressIndicator progress;
    private TextView status;
    private TextView note;
    private RecyclerView list;
    private ResultAdapter adapter;

    private int total;
    private int done;
    private int okCount;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_proxy);

        input = findViewById(R.id.input);
        checkBtn = findViewById(R.id.checkBtn);
        loadBtn = findViewById(R.id.loadBtn);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.status);
        note = findViewById(R.id.note);
        list = findViewById(R.id.results);

        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.menuBtn).setOnClickListener(this::showMenu);

        adapter = new ResultAdapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        list.setHasFixedSize(true);

        checkBtn.setOnClickListener(v -> start());
        loadBtn.setOnClickListener(v -> pickFile());
    }

    private void showMenu(View anchor) {
        android.widget.PopupMenu popup = new android.widget.PopupMenu(this, anchor);
        popup.getMenuInflater().inflate(R.menu.proxy_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(this::onMenu);
        popup.show();
    }

    private boolean onMenu(MenuItem item) {
        if (item.getItemId() == R.id.action_save) {
            saveWorking();
            return true;
        }
        if (item.getItemId() == R.id.action_clear) {
            clearAll();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ input ---

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_OPEN);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode == REQ_OPEN) {
            loadFile(data.getData());
        } else if (requestCode == REQ_SAVE) {
            writeWorking(data.getData());
        }
    }

    private void loadFile(Uri uri) {
        try {
            String text = readAll(uri);
            queue.clear();
            for (String line : text.split("\\r?\\n")) {
                ProxyChecker.Entry e = ProxyChecker.parse(line);
                if (e != null) {
                    queue.add(e);
                }
            }
            if (queue.isEmpty()) {
                Ui.toast(this, "No usable proxy lines in that file");
                status.setText("No usable proxy lines in that file.");
                return;
            }
            status.setText("Loaded " + queue.size() + " proxies — tap Check");
            note.setText("Lines are read as ip:port, ip:port:user:pass or user:pass@ip:port.");
        } catch (Exception e) {
            Ui.toast(this, "Could not read that file");
            status.setText("Could not read that file: " + e.getMessage());
        }
    }

    private String readAll(Uri uri) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new Exception("no stream");
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > 2_000_000) {
                    break;
                }
            }
            return bos.toString("UTF-8");
        }
    }

    // ------------------------------------------------------------------ check ---

    private void start() {
        if (busy) {
            Ui.toast(this, "Still checking");
            return;
        }

        List<ProxyChecker.Entry> entries = new ArrayList<>();
        if (!queue.isEmpty()) {
            entries.addAll(queue);
        } else {
            String text = input.getText() == null ? "" : input.getText().toString();
            for (String line : text.split("\\r?\\n")) {
                ProxyChecker.Entry e = ProxyChecker.parse(line);
                if (e != null) {
                    entries.add(e);
                }
            }
        }

        if (entries.isEmpty()) {
            Ui.toast(this, "Enter ip:port or load a .txt file");
            return;
        }

        busy = true;
        checkBtn.setEnabled(false);
        rows.clear();
        working.clear();
        adapter.clear();
        total = entries.size();
        done = 0;
        okCount = 0;

        progress.setMax(total);
        progress.setProgress(0);
        progress.setVisibility(View.VISIBLE);
        status.setText("Checking 0 / " + total);
        note.setText("Working: 0");

        for (ProxyChecker.Entry e : entries) {
            pool.execute(() -> {
                ProxyChecker.Check c = ProxyChecker.check(e);
                runOnUiThread(() -> onResult(e, c));
            });
        }
    }

    private void onResult(ProxyChecker.Entry e, ProxyChecker.Check c) {
        done++;
        if (c.ok) {
            okCount++;
            working.add(e);
            rows.add(new Result(e.key(),
                    c.type + "  ·  " + c.ms + " ms  ·  exit " + c.exitIp, Result.OK));
        } else {
            rows.add(new Result(e.key(), c.type + "  ·  " + c.error + "  ·  " + c.ms + " ms",
                    Result.BAD));
        }
        adapter.submit(rows);
        progress.setProgress(done);
        status.setText("Checked " + done + " / " + total + "  ·  " + okCount + " working");

        if (done == total) {
            busy = false;
            checkBtn.setEnabled(true);
            progress.setVisibility(View.GONE);
            note.setText(okCount + " of " + total + " working  ·  "
                    + (total - okCount) + " dead  ·  ⋮ to save the working list");
        }
    }

    // ------------------------------------------------------------------- save ---

    private void saveWorking() {
        if (working.isEmpty()) {
            Ui.toast(this, "Nothing working to save yet");
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, "working_proxies.txt");
        startActivityForResult(i, REQ_SAVE);
    }

    private void writeWorking(Uri out) {
        StringBuilder sb = new StringBuilder();
        for (ProxyChecker.Entry e : working) {
            sb.append(e.raw.trim()).append('\n');
        }
        try (OutputStream os = getContentResolver().openOutputStream(out)) {
            if (os == null) {
                throw new Exception("no output stream");
            }
            os.write(sb.toString().getBytes("UTF-8"));
            os.flush();
            Ui.toast(this, "Saved " + working.size() + " working proxies");
        } catch (Exception e) {
            Ui.toast(this, "Could not write: " + e.getMessage());
        }
    }

    private void clearAll() {
        rows.clear();
        working.clear();
        queue.clear();
        adapter.clear();
        input.setText("");
        status.setText("Cleared.");
        note.setText("HTTP is tried first, then SOCKS.");
        progress.setVisibility(View.GONE);
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }
}
