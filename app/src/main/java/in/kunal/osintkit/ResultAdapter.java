package in.kunal.osintkit;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Result rows: coloured status bar, tap to copy, or open when the row carries a link. */
public class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.VH> {

    private final List<Result> items = new ArrayList<>();

    public void submit(List<Result> results) {
        int old = items.size();
        items.clear();
        if (old > 0) {
            notifyItemRangeRemoved(0, old);
        }
        if (results != null && !results.isEmpty()) {
            items.addAll(results);
            notifyItemRangeInserted(0, items.size());
        }
    }

    public void clear() {
        submit(null);
    }

    public List<Result> items() {
        return items;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_result, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Result r = items.get(position);
        Context ctx = holder.itemView.getContext();

        holder.label.setText(r.label.toUpperCase());
        holder.value.setText(r.value);

        int color;
        switch (r.kind) {
            case Result.OK:
                color = R.color.ok;
                break;
            case Result.WARN:
                color = R.color.warn;
                break;
            case Result.BAD:
                color = R.color.bad;
                break;
            case Result.INFO:
                color = R.color.info;
                break;
            default:
                color = R.color.text;
                break;
        }
        int resolved = ContextCompat.getColor(ctx, color);
        holder.bar.setBackgroundColor(resolved);
        holder.value.setTextColor(r.kind == Result.INFO ? ContextCompat.getColor(ctx, R.color.text) : resolved);

        holder.itemView.setOnClickListener(v -> {
            if (r.link != null && !r.link.isEmpty()) {
                Ui.open(ctx, r.link);
            } else {
                Ui.copy(ctx, r.label, r.value);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            Ui.copy(ctx, r.label, r.value);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final View bar;
        final TextView label;
        final TextView value;

        VH(View v) {
            super(v);
            bar = v.findViewById(R.id.bar);
            label = v.findViewById(R.id.label);
            value = v.findViewById(R.id.value);
        }
    }
}
