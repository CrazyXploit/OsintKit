package in.kunal.osintkit;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Collapsible raw entries, one card per request, filterable by host.
 *
 * <p>The body text is only handed to the TextView when the card is open. Binding
 * a closed card to a 12 KB monospace, selectable string is what used to freeze
 * the screen — most of those strings were never read.
 */
public class RawAdapter extends RecyclerView.Adapter<RawAdapter.VH> {

    private final List<RawLog.Entry> all = new ArrayList<>();
    private final List<RawLog.Entry> shown = new ArrayList<>();
    private final Set<Integer> expanded = new HashSet<>();

    public void setEntries(List<RawLog.Entry> entries) {
        all.clear();
        if (entries != null) {
            all.addAll(entries);
        }
        filter(null);
    }

    /** Hosts in the order they were captured, for the filter chips. */
    public List<String> hosts() {
        Set<String> seen = new LinkedHashSet<>();
        for (RawLog.Entry e : all) {
            seen.add(e.host);
        }
        return new ArrayList<>(seen);
    }

    public void filter(String host) {
        shown.clear();
        for (RawLog.Entry e : all) {
            if (host == null || host.equals(e.host)) {
                shown.add(e);
            }
        }
        expanded.clear();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_raw, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        RawLog.Entry e = shown.get(position);
        boolean open = expanded.contains(position);

        holder.title.setText(e.title);
        holder.meta.setText(e.status + " · " + size(e.size()));
        holder.chevron.setRotation(open ? 180f : 0f);

        if (open) {
            holder.body.setText(JsonHighlighter.format(holder.body.getContext(), e.body));
            holder.body.setVisibility(View.VISIBLE);
        } else {
            holder.body.setText(null);
            holder.body.setVisibility(View.GONE);
        }

        holder.header.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) {
                return;
            }
            if (!expanded.remove(pos)) {
                expanded.add(pos);
            }
            notifyItemChanged(pos);
        });
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    private static String size(int chars) {
        if (chars < 1024) {
            return chars + " B";
        }
        return String.format(Locale.US, "%.1f KB", chars / 1024.0);
    }

    static class VH extends RecyclerView.ViewHolder {
        final View header;
        final TextView title;
        final TextView meta;
        final TextView body;
        final ImageView chevron;

        VH(View v) {
            super(v);
            header = v.findViewById(R.id.header);
            title = v.findViewById(R.id.rawTitle);
            meta = v.findViewById(R.id.rawMeta);
            body = v.findViewById(R.id.rawBody);
            chevron = v.findViewById(R.id.chevron);
        }
    }
}
