package in.kunal.osintkit;

/** One row in the results list. */
public class Result {

    public static final int OK = 0;
    public static final int INFO = 1;
    public static final int WARN = 2;
    public static final int BAD = 3;

    public final String label;
    public final String value;
    public final int kind;
    /** Optional URL opened when the row is tapped. */
    public final String link;

    public Result(String label, String value) {
        this(label, value, INFO, null);
    }

    public Result(String label, String value, int kind) {
        this(label, value, kind, null);
    }

    public Result(String label, String value, int kind, String link) {
        this.label = label;
        this.value = value == null ? "" : value;
        this.kind = kind;
        this.link = link;
    }
}
