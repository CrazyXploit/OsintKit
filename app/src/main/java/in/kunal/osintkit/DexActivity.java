package in.kunal.osintkit;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import org.jf.baksmali.Baksmali;
import org.jf.baksmali.BaksmaliOptions;
import org.jf.dexlib2.DexFileFactory;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.DexFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Takes an APK apart on the phone: reads every classes*.dex with dexlib2 and
 * disassembles it to smali with baksmali, reporting progress as it goes.
 *
 * <p>Read-only. It writes .smali text into the app's cache so you can read and
 * export it. Nothing is reassembled, repacked or resigned.
 */
public class DexActivity extends AppCompatActivity {

    private static final int REQ_PICK = 301;
    private static final int REQ_SAVE = 302;
    private static final int MAX_SMALI_SHOW = 80_000;

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private final List<String[]> all = new ArrayList<>();
    private final List<String[]> shown = new ArrayList<>();

    private MaterialToolbar bar;
    private TextView status;
    private LinearProgressIndicator progress;
    private EditText filter;
    private RecyclerView list;
    private ClassAdapter adapter;

    private File work;
    private File smaliDir;
    private String stepLabel = "Working";
    private long stepStart;
    private boolean busy;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!busy) {
                return;
            }
            long secs = (System.currentTimeMillis() - stepStart) / 1000;
            status.setText(stepLabel + "  ·  " + secs + "s");
            ticker.postDelayed(this, 300);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dex);

        bar = findViewById(R.id.bar);
        bar.setNavigationIcon(R.drawable.ic_back);
        bar.setNavigationOnClickListener(v -> finish());
        bar.inflateMenu(R.menu.dex);
        bar.setOnMenuItemClickListener(this::onMenu);

        status = findViewById(R.id.status);
        progress = findViewById(R.id.progress);
        filter = findViewById(R.id.filter);
        list = findViewById(R.id.list);

        adapter = new ClassAdapter(shown, this::openClass);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        list.setHasFixedSize(true);

        filter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                refilter(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        findViewById(R.id.pick).setOnClickListener(v -> pick());

        work = new File(getCacheDir(), "dexwork");
    }

    private boolean onMenu(MenuItem item) {
        if (item.getItemId() == R.id.action_pick) {
            pick();
            return true;
        }
        if (item.getItemId() == R.id.action_save) {
            saveZip();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ pick ---

    private void pick() {
        if (busy) {
            Ui.toast(this, "Still working — let it finish");
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode == REQ_PICK) {
            start(data.getData());
        } else if (requestCode == REQ_SAVE) {
            writeZip(data.getData());
        }
    }

    // ------------------------------------------------------------- disassemble ---

    private void start(Uri uri) {
        busy = true;
        all.clear();
        shown.clear();
        adapter.notifyDataSetChanged();
        filter.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        step("Copying the archive");
        ticker.removeCallbacks(tick);
        ticker.postDelayed(tick, 300);

        pool.execute(() -> {
            try {
                deleteTree(work);
                if (!work.mkdirs() && !work.isDirectory()) {
                    throw new Exception("Could not create a work folder");
                }
                File apk = new File(work, "input.apk");
                long bytes = copy(uri, apk);
                if (bytes <= 0) {
                    throw new Exception("Could not read that file");
                }

                List<String> dexNames = new ArrayList<>();
                try (ZipFile zip = new ZipFile(apk)) {
                    Enumeration<? extends ZipEntry> en = zip.entries();
                    while (en.hasMoreElements()) {
                        ZipEntry e = en.nextElement();
                        String n = e.getName().toLowerCase(Locale.US);
                        if (n.endsWith(".dex") && !n.contains("/")) {
                            dexNames.add(e.getName());
                        }
                    }
                }
                if (dexNames.isEmpty()) {
                    fail("No classes.dex inside — that is not an APK (or it is a bundle: open the base.apk).");
                    return;
                }
                Collections.sort(dexNames);

                smaliDir = new File(work, "smali");
                if (!smaliDir.mkdirs() && !smaliDir.isDirectory()) {
                    throw new Exception("Could not create the smali folder");
                }

                int total = 0;
                int files = 0;
                for (int i = 0; i < dexNames.size(); i++) {
                    String name = dexNames.get(i);
                    String pos = "(" + (i + 1) + "/" + dexNames.size() + ")";

                    step("Reading " + name + " " + pos);
                    File dexFile = new File(work, name);
                    try (ZipFile zip = new ZipFile(apk)) {
                        ZipEntry entry = zip.getEntry(name);
                        if (entry == null) {
                            continue;
                        }
                        copyStream(zip.getInputStream(entry), new FileOutputStream(dexFile));
                    }

                    DexFile dex = DexFileFactory.loadDexFile(dexFile, Opcodes.forApi(apiLevel()));
                    List<ClassDef> classDefs = new ArrayList<>(dex.getClasses());
                    for (ClassDef cd : classDefs) {
                        String type = cd.getType();
                        all.add(new String[]{prettyType(type), relPath(type)});
                    }
                    total += classDefs.size();
                    step("Disassembling " + name + " " + pos + " — "
                            + fmt(classDefs.size()) + " classes");

                    BaksmaliOptions options = new BaksmaliOptions();
                    options.apiLevel = apiLevel();
                    long t0 = System.currentTimeMillis();
                    boolean ok = Baksmali.disassembleDexFile(dex, smaliDir, 1, options);
                    long secs = (System.currentTimeMillis() - t0) / 1000;
                    files += classDefs.size();
                    log(name + " ✓ " + fmt(classDefs.size()) + " classes in " + secs + "s"
                            + (ok ? "" : " (finished with warnings)"));
                }

                Collections.sort(all, (a, b) -> a[0].compareToIgnoreCase(b[0]));
                final int doneTotal = total;
                final int doneFiles = files;
                ui(() -> {
                    busy = false;
                    ticker.removeCallbacks(tick);
                    progress.setVisibility(View.GONE);
                    filter.setVisibility(View.VISIBLE);
                    refilter("");
                    status.setText(fmt(doneTotal) + " classes → " + fmt(doneFiles)
                            + " smali files. Tap a class to read it.");
                });
            } catch (Throwable t) {
                fail(t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        });
    }

    private int apiLevel() {
        return Math.max(21, Build.VERSION.SDK_INT);
    }

    // ----------------------------------------------------------------- class ---

    private void refilter(String q) {
        String needle = q.trim().toLowerCase(Locale.US);
        shown.clear();
        for (String[] c : all) {
            if (needle.isEmpty() || c[0].toLowerCase(Locale.US).contains(needle)) {
                shown.add(c);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void openClass(String[] entry) {
        File file = new File(smaliDir, entry[1]);
        pool.execute(() -> {
            String text;
            try {
                text = readText(file);
            } catch (Exception e) {
                text = "Could not read " + entry[1] + "\n\n" + e;
            }
            final String body = text;
            ui(() -> showSmali(entry[0], body));
        });
    }

    private void showSmali(String title, String body) {
        String text = body;
        if (text.length() > MAX_SMALI_SHOW) {
            text = text.substring(0, MAX_SMALI_SHOW) + "\n\n… cut at " + MAX_SMALI_SHOW
                    + " of " + body.length() + " chars. Use Save smali as zip for the whole thing.";
        }
        TextView view = new TextView(this);
        view.setTypeface(android.graphics.Typeface.MONOSPACE);
        view.setTextSize(10f);
        view.setText(text);
        view.setTextColor(getColor(R.color.text));
        view.setTextIsSelectable(true);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        view.setPadding(pad, pad, pad, pad);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(view);

        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton("Copy", (d, w) -> Ui.copy(this, "smali", body))
                .setNegativeButton("Close", null)
                .show();
    }

    // ------------------------------------------------------------------ save ---

    private void saveZip() {
        if (smaliDir == null || !smaliDir.isDirectory() || all.isEmpty()) {
            Ui.toast(this, "Disassemble an APK first");
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, "smali.zip");
        startActivityForResult(i, REQ_SAVE);
    }

    private void writeZip(Uri out) {
        busy = true;
        progress.setVisibility(View.VISIBLE);
        step("Writing smali.zip");
        ticker.removeCallbacks(tick);
        ticker.postDelayed(tick, 300);

        pool.execute(() -> {
            try {
                OutputStream os = getContentResolver().openOutputStream(out);
                if (os == null) {
                    throw new Exception("The picker gave no writable file");
                }
                int count = 0;
                try (ZipOutputStream zos = new ZipOutputStream(os)) {
                    count = zipTree(smaliDir, smaliDir, zos);
                }
                final int files = count;
                ui(() -> {
                    busy = false;
                    ticker.removeCallbacks(tick);
                    progress.setVisibility(View.GONE);
                    status.setText("Saved " + fmt(files) + " smali files into the zip.");
                    Ui.toast(this, "Saved " + files + " files");
                });
            } catch (Exception e) {
                ui(() -> {
                    busy = false;
                    ticker.removeCallbacks(tick);
                    progress.setVisibility(View.GONE);
                    status.setText("Save failed: " + e.getMessage());
                });
            }
        });
    }

    private int zipTree(File root, File dir, ZipOutputStream zos) throws Exception {
        int count = 0;
        File[] children = dir.listFiles();
        if (children == null) {
            return 0;
        }
        for (File f : children) {
            if (f.isDirectory()) {
                count += zipTree(root, f, zos);
                continue;
            }
            String rel = f.getAbsolutePath().substring(root.getAbsolutePath().length() + 1);
            zos.putNextEntry(new ZipEntry(rel.replace(File.separatorChar, '/')));
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    zos.write(buf, 0, n);
                }
            }
            zos.closeEntry();
            count++;
        }
        return count;
    }

    // ----------------------------------------------------------------- utils ---

    private void step(String label) {
        stepLabel = label;
        stepStart = System.currentTimeMillis();
        ui(() -> status.setText(label));
    }

    private void log(String line) {
        ui(() -> status.setText(line));
    }

    private void fail(String message) {
        ui(() -> {
            busy = false;
            ticker.removeCallbacks(tick);
            progress.setVisibility(View.GONE);
            status.setText(message);
        });
    }

    private void ui(Runnable r) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) {
                r.run();
            }
        });
    }

    private static String prettyType(String type) {
        String t = type;
        if (t.startsWith("L") && t.endsWith(";")) {
            t = t.substring(1, t.length() - 1);
        }
        return t.replace('/', '.');
    }

    private static String relPath(String type) {
        String t = type;
        if (t.startsWith("L") && t.endsWith(";")) {
            t = t.substring(1, t.length() - 1);
        }
        return t + ".smali";
    }

    private static String fmt(int v) {
        return String.format(Locale.US, "%,d", v);
    }

    private long copy(Uri uri, File dest) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) {
            return -1;
        }
        long total = 0;
        try (FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
        } finally {
            in.close();
        }
        return total;
    }

    private static void copyStream(InputStream in, OutputStream out) throws Exception {
        try (InputStream i = in; OutputStream o = out) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = i.read(buf)) > 0) {
                o.write(buf, 0, n);
            }
        }
    }

    private static String readText(File f) throws Exception {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) Math.min(f.length(), 4_000_000)];
            int read = 0;
            while (read < buf.length) {
                int n = in.read(buf, read, buf.length - read);
                if (n <= 0) {
                    break;
                }
                read += n;
            }
            return new String(buf, 0, read, "UTF-8");
        }
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) {
            return;
        }
        File[] kids = f.listFiles();
        if (kids != null) {
            for (File k : kids) {
                deleteTree(k);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    @Override
    protected void onDestroy() {
        busy = false;
        ticker.removeCallbacks(tick);
        pool.shutdownNow();
        super.onDestroy();
    }

    // --------------------------------------------------------------- adapter ---

    private static class ClassAdapter extends RecyclerView.Adapter<ClassAdapter.VH> {

        interface OnClassClick {
            void onClass(String[] entry);
        }

        private final List<String[]> items;
        private final OnClassClick listener;

        ClassAdapter(List<String[]> items, OnClassClick listener) {
            this.items = items;
            this.listener = listener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_class, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String[] entry = items.get(position);
            holder.name.setText(entry[0]);
            holder.name.setOnClickListener(v -> listener.onClass(entry));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView name;

            VH(View v) {
                super(v);
                name = v.findViewById(R.id.className);
            }
        }
    }
}
