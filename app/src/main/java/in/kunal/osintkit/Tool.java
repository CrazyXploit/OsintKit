package in.kunal.osintkit;

import android.content.Context;

import java.util.List;

/** A single recon tool: metadata plus the function that runs it. */
public class Tool {

    public interface Runner {
        List<Result> run(Context ctx, String input) throws Exception;
    }

    public final String id;
    public final String title;
    public final String subtitle;
    /** Line icon shown in the tool grid. */
    public final int icon;
    public final String hint;
    /** True when the tool takes a picked file instead of typed text. */
    public final boolean filePicker;
    public final Runner runner;

    public Tool(String id, String title, String subtitle, int icon,
                String hint, boolean filePicker, Runner runner) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
        this.hint = hint;
        this.filePicker = filePicker;
        this.runner = runner;
    }
}
