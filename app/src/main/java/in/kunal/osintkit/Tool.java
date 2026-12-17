package in.kunal.osintkit;

import android.app.Activity;
import android.content.Context;

import java.util.List;

/** A single tool: metadata, its group on the home screen, and how it runs. */
public class Tool {

    public interface Runner {
        List<Result> run(Context ctx, String input) throws Exception;
    }

    public final String id;
    /** Section the tool appears under on the home screen. */
    public final String category;
    public final String title;
    public final String subtitle;
    /** Line icon shown in the tool grid. */
    public final int icon;
    public final String hint;
    /** True when the tool takes a picked file instead of typed text. */
    public final boolean filePicker;
    public final Runner runner;
    /** When set, tapping the card opens this screen instead of the generic runner. */
    public final Class<? extends Activity> screen;

    public Tool(String id, String category, String title, String subtitle, int icon,
                String hint, boolean filePicker, Runner runner,
                Class<? extends Activity> screen) {
        this.id = id;
        this.category = category;
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
        this.hint = hint;
        this.filePicker = filePicker;
        this.runner = runner;
        this.screen = screen;
    }
}
