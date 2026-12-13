package in.kunal.osintkit;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** Two-column grid of tool cards on the home screen. */
public class ToolAdapter extends RecyclerView.Adapter<ToolAdapter.VH> {

    public interface OnToolClick {
        void onToolClick(Tool tool);
    }

    private final List<Tool> tools;
    private final OnToolClick listener;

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
        holder.glyph.setText(t.glyph);
        holder.title.setText(t.title);
        holder.subtitle.setText(t.subtitle);
        holder.itemView.setOnClickListener(v -> listener.onToolClick(t));
    }

    @Override
    public int getItemCount() {
        return tools.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView glyph;
        final TextView title;
        final TextView subtitle;

        VH(View v) {
            super(v);
            glyph = v.findViewById(R.id.glyph);
            title = v.findViewById(R.id.title);
            subtitle = v.findViewById(R.id.subtitle);
        }
    }
}
