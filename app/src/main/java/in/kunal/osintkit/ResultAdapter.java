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

/** Result rows: tap to copy, or open when the row carries a link. */
public class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.VH> {

    private final List<Result> items = new ArrayList<>();

    public void submit(List<Result> results) {
        items.clear();
        if (results != null) {
            items.addAll(results);
        }
        notifyDataSetChanged();
    }

    public void clear() {
        items.clear();
        notifyDataSetChanged();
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
            default:
                color = R.color.text;
                break;
        }
        holder.value.setTextColor(ContextCompat.getColor(ctx, color));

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
        final TextView label;
        final TextView value;

        VH(View v) {
            super(v);
            label = v.findViewById(R.id.label);
            value = v.findViewById(R.id.value);
        }
    }
}
