package com.sharerent.ui.profile;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.sharerent.R;
import com.sharerent.data.model.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MyItemsAdapter extends RecyclerView.Adapter<MyItemsAdapter.ViewHolder> {

    public interface ItemActionListener {
        void onEdit(Item item);
        void onTogglePaused(Item item);
        void onDelete(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final ItemActionListener actionListener;

    public MyItemsAdapter(ItemActionListener actionListener) {
        this.actionListener = actionListener;
    }

    public void submitList(List<Item> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_my_listed, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Item item = items.get(position);
        holder.tvTitle.setText(item.title != null ? item.title : "Untitled");
        holder.tvPrice.setText(String.format(Locale.US, "\u20B9%d/day", (int) item.pricePerDay));
        holder.tvStatus.setText(item.status != null ? item.status : "ACTIVE");

        if (item.status != null && item.status.equalsIgnoreCase("INACTIVE")) {
            holder.btnPause.setText("Resume");
        } else {
            holder.btnPause.setText("Pause");
        }

        if (item.getFirstPhoto() != null) {
            Glide.with(holder.itemView.getContext())
                    .load(item.getFirstPhoto())
                    .centerCrop()
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .into(holder.ivPhoto);
        } else {
            holder.ivPhoto.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        holder.btnEdit.setOnClickListener(v -> actionListener.onEdit(item));
        holder.btnPause.setOnClickListener(v -> actionListener.onTogglePaused(item));
        holder.btnDelete.setOnClickListener(v -> actionListener.onDelete(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivPhoto;
        private final TextView tvTitle;
        private final TextView tvPrice;
        private final TextView tvStatus;
        private final MaterialButton btnEdit;
        private final MaterialButton btnPause;
        private final MaterialButton btnDelete;

        ViewHolder(View view) {
            super(view);
            ivPhoto = view.findViewById(R.id.ivPhoto);
            tvTitle = view.findViewById(R.id.tvTitle);
            tvPrice = view.findViewById(R.id.tvPrice);
            tvStatus = view.findViewById(R.id.tvStatus);
            btnEdit = view.findViewById(R.id.btnEdit);
            btnPause = view.findViewById(R.id.btnPause);
            btnDelete = view.findViewById(R.id.btnDelete);
        }
    }
}
