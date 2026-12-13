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
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Two-column grid of tool cards, filterable, with a staggered entrance on first bind. */
public class ToolAdapter extends RecyclerView.Adapter<ToolAdapter.VH> {

    public interface OnToolClick {
        void onToolClick(Tool tool);
    }

    private final List<Tool> all;
    private final List<Tool> visible = new ArrayList<>();
    private final OnToolClick listener;
    private final Set<Integer> animated = new HashSet<>();
    private String query = "";

    public ToolAdapter(List<Tool> all, OnToolClick listener) {
        this.all = all;
        this.listener = listener;
        refilter();
    }

    public void setQuery(String q) {
        query = q == null ? "" : q.trim().toLowerCase(Locale.US);
        animated.clear();
        refilter();
        notifyDataSetChanged();
    }

    private void refilter() {
        visible.clear();
        for (Tool t : all) {
            if (query.isEmpty()
                    || t.title.toLowerCase(Locale.US).contains(query)
                    || t.subtitle.toLowerCase(Locale.US).contains(query)) {
                visible.add(t);
            }
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tool, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Tool t = visible.get(position);
        holder.icon.setImageResource(t.icon);
        holder.title.setText(t.title);
        holder.subtitle.setText(t.subtitle);
        holder.itemView.setOnClickListener(v -> listener.onToolClick(t));

        holder.itemView.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.955f).scaleY(0.955f).setDuration(90).start();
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
            holder.itemView.setAlpha(0f);
            holder.itemView.setTranslationY(28f);
            holder.itemView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(position * 40L)
                    .setDuration(280)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        } else {
            holder.itemView.setAlpha(1f);
            holder.itemView.setTranslationY(0f);
        }
    }

    @Override
    public int getItemCount() {
        return visible.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView subtitle;

        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
        }
    }
}
