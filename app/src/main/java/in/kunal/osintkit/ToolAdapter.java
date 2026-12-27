package in.kunal.osintkit;

import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Tool cards grouped under section headers, filterable, with a staggered entrance. */
public class ToolAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnToolClick {
        void onToolClick(Tool tool);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_TOOL = 1;

    private final List<Tool> all;
    private final List<Row> rows = new ArrayList<>();
    private final OnToolClick listener;
    private final Set<Integer> animated = new HashSet<>();
    private String query = "";

    private static class Row {
        final String section;
        final int count;
        final Tool tool;

        Row(String section, int count, Tool tool) {
            this.section = section;
            this.count = count;
            this.tool = tool;
        }
    }

    public ToolAdapter(List<Tool> all, OnToolClick listener) {
        this.all = all;
        this.listener = listener;
        rebuild();
    }

    public void setQuery(String q) {
        query = q == null ? "" : q.trim().toLowerCase(Locale.US);
        animated.clear();
        rebuild();
        notifyDataSetChanged();
    }

    public boolean isHeader(int position) {
        return position >= 0 && position < rows.size() && rows.get(position).tool == null;
    }

    private void rebuild() {
        rows.clear();
        Map<String, List<Tool>> grouped = new LinkedHashMap<>();
        for (Tool t : all) {
            boolean match = query.isEmpty()
                    || t.title.toLowerCase(Locale.US).contains(query)
                    || t.subtitle.toLowerCase(Locale.US).contains(query)
                    || t.desc.toLowerCase(Locale.US).contains(query)
                    || t.category.toLowerCase(Locale.US).contains(query);
            if (!match) {
                continue;
            }
            List<Tool> bucket = grouped.get(t.category);
            if (bucket == null) {
                bucket = new ArrayList<>();
                grouped.put(t.category, bucket);
            }
            bucket.add(t);
        }
        for (Map.Entry<String, List<Tool>> e : grouped.entrySet()) {
            rows.add(new Row(e.getKey(), e.getValue().size(), null));
            for (Tool t : e.getValue()) {
                rows.add(new Row(null, 0, t));
            }
        }
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).tool == null ? TYPE_HEADER : TYPE_TOOL;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new SectionVH(inflater.inflate(R.layout.item_section, parent, false));
        }
        return new VH(inflater.inflate(R.layout.item_tool, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof SectionVH) {
            ((SectionVH) holder).title.setText(row.section.toUpperCase(Locale.US));
            ((SectionVH) holder).count.setText(String.valueOf(row.count));
            return;
        }

        VH vh = (VH) holder;
        Tool t = row.tool;
        vh.icon.setImageResource(t.icon);
        vh.title.setText(t.title);
        vh.badge.setText(t.badge);
        vh.subtitle.setText(t.subtitle);
        vh.desc.setText(t.desc);
        vh.tags.setText(tagsOf(t.tags));

        vh.itemView.setOnClickListener(v -> listener.onToolClick(t));
        vh.itemView.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
                    break;
                default:
                    break;
            }
            return false;
        });

        if (animated.add(position)) {
            vh.itemView.setAlpha(0f);
            vh.itemView.setTranslationY(22f);
            vh.itemView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(Math.min(position, 12) * 30L)
                    .setDuration(260)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            vh.itemView.setAlpha(1f);
            vh.itemView.setTranslationY(0f);
        }
    }

    private static String tagsOf(String[] tags) {
        if (tags == null || tags.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String tag : tags) {
            if (sb.length() > 0) {
                sb.append("   ");
            }
            sb.append('#').append(tag);
        }
        return sb.toString();
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView badge;
        final TextView subtitle;
        final TextView desc;
        final TextView tags;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            title = v.findViewById(R.id.title);
            badge = v.findViewById(R.id.badge);
            subtitle = v.findViewById(R.id.subtitle);
            desc = v.findViewById(R.id.desc);
            tags = v.findViewById(R.id.tags);
        }
    }

    static class SectionVH extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView count;

        SectionVH(View v) {
            super(v);
            title = v.findViewById(R.id.sectionTitle);
            count = v.findViewById(R.id.sectionCount);
        }
    }
}
