package in.kunal.osintkit;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Two-column grid of tool cards, with a staggered entrance on first bind. */
public class ToolAdapter extends RecyclerView.Adapter<ToolAdapter.VH> {

    public interface OnToolClick {
        void onToolClick(Tool tool);
    }

    private final List<Tool> tools;
    private final OnToolClick listener;
    private final Set<Integer> animated = new HashSet<>();

    public ToolAdapter(List<Tool> tools, OnToolClick listener) {
        this.tools = tools;
        this.listener = listener;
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
        Tool t = tools.get(position);
        holder.icon.setImageResource(t.icon);
        holder.title.setText(t.title);
        holder.subtitle.setText(t.subtitle);
        holder.itemView.setOnClickListener(v -> listener.onToolClick(t));

        if (animated.add(position)) {
            holder.itemView.setAlpha(0f);
            holder.itemView.setTranslationY(28f);
            holder.itemView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(position * 45L)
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
        return tools.size();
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
