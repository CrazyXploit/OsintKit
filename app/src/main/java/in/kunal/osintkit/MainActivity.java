package in.kunal.osintkit;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        List<Tool> tools = ToolRegistry.all();
        TextView count = findViewById(R.id.count);
        count.setText(tools.size() + " tools · nothing leaves your phone");

        RecyclerView grid = findViewById(R.id.tools);
        grid.setLayoutManager(new GridLayoutManager(this, 2));
        grid.setAdapter(new ToolAdapter(tools, tool -> {
            Intent i = new Intent(MainActivity.this, ToolActivity.class);
            i.putExtra(ToolActivity.EXTRA_TOOL_ID, tool.id);
            startActivity(i);
        }));

        showDisclaimerOnce();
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
