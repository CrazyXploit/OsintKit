package in.kunal.osintkit;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs whichever tool was picked, on a background thread, and lists the results. */
public class ToolActivity extends AppCompatActivity {

    public static final String EXTRA_TOOL_ID = "tool";

    private static final int REQ_PICK = 101;

    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private Tool tool;
    private TextInputLayout inputWrap;
    private TextInputEditText input;
    private MaterialButton runButton;
    private ProgressBar progress;
    private TextView note;
    private ResultAdapter adapter;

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

        MaterialToolbar bar = findViewById(R.id.bar);
        bar.setTitle(tool.title);
        bar.setNavigationIcon(R.drawable.ic_back);
        bar.setNavigationOnClickListener(v -> finish());

        ((TextView) findViewById(R.id.subtitle)).setText(tool.subtitle);

        inputWrap = findViewById(R.id.inputWrap);
        input = findViewById(R.id.input);
        runButton = findViewById(R.id.run);
        progress = findViewById(R.id.progress);
        note = findViewById(R.id.note);
        RecyclerView list = findViewById(R.id.results);

        adapter = new ResultAdapter();
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        if (tool.filePicker) {
            inputWrap.setVisibility(View.GONE);
            runButton.setText("Pick a photo");
            note.setText("The file never leaves your phone — only the metadata is read.");
        } else {
            inputWrap.setHint(tool.hint);
            input.setHint(tool.hint);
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
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            note.setText("Reading metadata from the picked file…");
            execute(uri.toString());
        }
    }

    private void execute(String query) {
        if (query == null || query.trim().isEmpty()) {
            Ui.toast(this, "Enter a value first");
            return;
        }
        adapter.clear();
        progress.setVisibility(View.VISIBLE);
        runButton.setEnabled(false);
        note.setText("Working…");

        final String q = query.trim();
        pool.execute(() -> {
            List<Result> results;
            try {
                results = tool.runner.run(ToolActivity.this, q);
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                results = new java.util.ArrayList<>();
                results.add(new Result("Error", msg, Result.BAD));
            }
            final List<Result> finalResults = results;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progress.setVisibility(View.GONE);
                runButton.setEnabled(true);
                adapter.submit(finalResults);
                note.setText(finalResults.size() + " rows · tap a row to copy or open");
            });
        });
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }
}
