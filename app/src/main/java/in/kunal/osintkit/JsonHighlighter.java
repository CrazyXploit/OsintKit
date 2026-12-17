package in.kunal.osintkit;

import android.content.Context;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import androidx.core.content.ContextCompat;

/**
 * Colours a raw payload the way a terminal would: keys green, strings pink,
 * numbers blue, true/false/null purple, punctuation dim, and the request/status
 * lines in the app accent.
 *
 * <p>Spans are only built when a card is opened, and both the character count and
 * the span count are capped, so a huge body cannot make the list stutter.
 */
public final class JsonHighlighter {

    private static final int MAX_CHARS = 24_000;
    private static final int MAX_SPANS = 3_500;

    private static final String[] VERBS = {
            "GET ", "POST ", "PUT ", "PATCH ", "DELETE ", "HEAD ", "OPTIONS ", "TRACE "
    };

    private JsonHighlighter() {
    }

    public static CharSequence format(Context ctx, String body) {
        if (body == null || body.isEmpty()) {
            return "";
        }
        SpannableString text = new SpannableString(body);
        int[] c = {
                ContextCompat.getColor(ctx, R.color.hl_key),
                ContextCompat.getColor(ctx, R.color.hl_string),
                ContextCompat.getColor(ctx, R.color.hl_number),
                ContextCompat.getColor(ctx, R.color.hl_bool),
                ContextCompat.getColor(ctx, R.color.hl_punct),
                ContextCompat.getColor(ctx, R.color.hl_http)
        };
        paint(text.toString(), Math.min(body.length(), MAX_CHARS), text, c);
        return text;
    }

    private static void paint(String s, int end, SpannableString out, int[] c) {
        int spans = 0;
        int i = 0;
        boolean lineStart = true;

        while (i < end && spans < MAX_SPANS) {
            char ch = s.charAt(i);

            if (ch == '\n') {
                lineStart = true;
                i++;
                continue;
            }

            if (lineStart && !Character.isWhitespace(ch)) {
                lineStart = false;
                int lineEnd = s.indexOf('\n', i);
                if (lineEnd < 0 || lineEnd > end) {
                    lineEnd = end;
                }
                String line = s.substring(i, lineEnd);
                if (line.startsWith("HTTP ") || isRequestLine(line)) {
                    spans += span(out, c[5], i, lineEnd);
                    i = lineEnd;
                    continue;
                }
            }

            if (ch == '"') {
                int j = i + 1;
                while (j < end) {
                    char d = s.charAt(j);
                    if (d == '\\') {
                        j += 2;
                        continue;
                    }
                    if (d == '"') {
                        j++;
                        break;
                    }
                    j++;
                }
                int k = j;
                while (k < end && (s.charAt(k) == ' ' || s.charAt(k) == '\t')) {
                    k++;
                }
                boolean isKey = k < end && s.charAt(k) == ':';
                spans += span(out, isKey ? c[0] : c[1], i, Math.min(j, end));
                i = j;
                continue;
            }

            if (ch == '-' || (ch >= '0' && ch <= '9')) {
                int j = i;
                while (j < end && "-+.eE0123456789".indexOf(s.charAt(j)) >= 0) {
                    j++;
                }
                spans += span(out, c[2], i, j);
                i = j;
                continue;
            }

            if (Character.isLetter(ch)) {
                int j = i;
                while (j < end && Character.isLetter(s.charAt(j))) {
                    j++;
                }
                String word = s.substring(i, j);
                if ("true".equals(word) || "false".equals(word)) {
                    spans += span(out, c[3], i, j);
                } else if ("null".equals(word)) {
                    spans += span(out, c[4], i, j);
                }
                i = j;
                continue;
            }

            if (ch == '{' || ch == '}' || ch == '[' || ch == ']'
                    || ch == ',' || ch == ':' || ch == ';') {
                spans += span(out, c[4], i, i + 1);
            }
            i++;
        }
    }

    private static boolean isRequestLine(String line) {
        for (String verb : VERBS) {
            if (line.startsWith(verb)) {
                return true;
            }
        }
        return false;
    }

    private static int span(SpannableString out, int color, int start, int end) {
        if (end <= start || start < 0 || end > out.length()) {
            return 0;
        }
        out.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return 1;
    }
}
