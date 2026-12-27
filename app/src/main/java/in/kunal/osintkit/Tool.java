package in.kunal.osintkit;

import android.app.Activity;
import android.content.Context;

import java.util.List;

/** A single tool: what it is, how it is shown, and how it runs. */
public class Tool {

    public interface Runner {
        List<Result> run(Context ctx, String input) throws Exception;
    }

    /** For tools that offer a choice of operation above the input field. */
    public interface ModeRunner {
        List<Result> run(Context ctx, int operation, String input) throws Exception;
    }

    public final String id;
    /** Section the tool appears under on the home screen. */
    public final String category;
    public final String title;
    /** Short accent line under the title. */
    public final String subtitle;
    /** Longer muted line describing what the tool does. */
    public final String desc;
    /** Small uppercase badge: CORE, API, OFFLINE, ACTIVE. */
    public final String badge;
    /** Tiny tag words shown under the description. */
    public final String[] tags;
    /** Line icon shown in the tool card. */
    public final int icon;
    public final String hint;
    /** True when the tool takes a picked file instead of typed text. */
    public final boolean filePicker;
    public final Runner runner;
    /** When set, tapping the card opens this screen instead of the generic runner. */
    public final Class<? extends Activity> screen;

    /** Operation labels shown in the spinner, or null for a single-purpose tool. */
    public final String[] operations;
    public final ModeRunner modeRunner;

    public Tool(String id, String category, String title, String subtitle, String desc,
                String badge, String[] tags, int icon, String hint, boolean filePicker,
                Runner runner, Class<? extends Activity> screen) {
        this.id = id;
        this.category = category;
        this.title = title;
        this.subtitle = subtitle;
        this.desc = desc;
        this.badge = badge;
        this.tags = tags;
        this.icon = icon;
        this.hint = hint;
        this.filePicker = filePicker;
        this.runner = runner;
        this.screen = screen;
        this.operations = null;
        this.modeRunner = null;
    }

    public Tool(String id, String category, String title, String subtitle, String desc,
                String badge, String[] tags, int icon, String hint,
                String[] operations, ModeRunner modeRunner) {
        this.id = id;
        this.category = category;
        this.title = title;
        this.subtitle = subtitle;
        this.desc = desc;
        this.badge = badge;
        this.tags = tags;
        this.icon = icon;
        this.hint = hint;
        this.filePicker = false;
        this.runner = null;
        this.screen = null;
        this.operations = operations;
        this.modeRunner = modeRunner;
    }
}
