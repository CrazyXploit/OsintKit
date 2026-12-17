package in.kunal.osintkit;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final long INTRO_MS = 1000;

    private List<Tool> tools;
    private RecyclerView grid;
    private EditText search;
    private ToolAdapter adapter;
    private LoopBackdrop backdrop;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tools = ToolRegistry.all();
        ((TextView) findViewById(R.id.count))
                .setText(tools.size() + " tools · nothing leaves your phone");

        grid = findViewById(R.id.tools);
        GridLayoutManager layout = new GridLayoutManager(this, 2);
        layout.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return adapter != null && adapter.isHeader(position) ? 2 : 1;
            }
        });
        grid.setLayoutManager(layout);
        grid.setHasFixedSize(true);

        backdrop = findViewById(R.id.backdrop);

        search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (adapter != null) {
                    adapter.setQuery(s == null ? "" : s.toString());
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        playIntro();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (backdrop != null) {
            backdrop.start();
        }
    }

    @Override
    protected void onPause() {
        if (backdrop != null) {
            backdrop.stop();
        }
        super.onPause();
    }

    /** Logo pops in, name and tagline fade up, then the grid staggers in behind it. */
    private void playIntro() {
        final View splash = findViewById(R.id.splash);
        ImageView logo = findViewById(R.id.splashLogo);
        View name = findViewById(R.id.splashName);
        View tag = findViewById(R.id.splashTag);

        logo.setAlpha(0f);
        logo.setScaleX(0.6f);
        logo.setScaleY(0.6f);
        logo.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(520)
                .setInterpolator(new OvershootInterpolator(1.4f))
                .start();

        name.setAlpha(0f);
        name.setTranslationY(16f);
        name.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(170)
                .setDuration(400)
                .start();

        tag.setAlpha(0f);
        tag.setTranslationY(10f);
        tag.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(310)
                .setDuration(400)
                .start();

        splash.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            attachGrid();
            splash.animate()
                    .alpha(0f)
                    .setDuration(320)
                    .withEndAction(() -> {
                        splash.setVisibility(View.GONE);
                        showDisclaimerOnce();
                    })
                    .start();
        }, INTRO_MS);
    }

    private void attachGrid() {
        adapter = new ToolAdapter(tools, tool -> {
            if (tool.screen != null) {
                startActivity(new Intent(MainActivity.this, tool.screen));
                return;
            }
            Intent i = new Intent(MainActivity.this, ToolActivity.class);
            i.putExtra(ToolActivity.EXTRA_TOOL_ID, tool.id);
            startActivity(i);
        });
        grid.setAdapter(adapter);
        String q = search.getText().toString();
        if (!q.isEmpty()) {
            adapter.setQuery(q);
        }
    }

    private void showDisclaimerOnce() {
        SharedPreferences prefs = getSharedPreferences("osintkit", MODE_PRIVATE);
        if (prefs.getBoolean("ack", false)) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.disclaimer_title)
                .setMessage(R.string.disclaimer_body)
                .setCancelable(false)
                .setPositiveButton("I understand", (d, w) ->
                        prefs.edit().putBoolean("ack", true).apply())
                .setNegativeButton("Exit", (d, w) -> finish())
                .show();
    }
}
