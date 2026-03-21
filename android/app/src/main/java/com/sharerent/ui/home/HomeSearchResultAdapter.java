package com.sharerent.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;
import com.sharerent.R;

import java.util.ArrayList;
import java.util.List;

public class HomeSearchResultAdapter extends RecyclerView.Adapter<HomeSearchResultAdapter.ViewHolder> {

    public interface OnResultClickListener {
        void onClick(MarketplaceItem item);
    }

    private final OnResultClickListener listener;
    private final List<MarketplaceItem> items = new ArrayList<>();

    public HomeSearchResultAdapter(OnResultClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<MarketplaceItem> newItems) {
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
                .inflate(R.layout.item_search_result, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MarketplaceItem item = items.get(position);
        holder.tvTitle.setText(item.title != null ? item.title : "Untitled");
        holder.tvSubtitle.setText(item.location != null ? item.location : "Nearby");
        holder.tvPrice.setText("\u20B9" + (int) item.pricePerDay + "/day");

        if (item.imageUrl != null && !item.imageUrl.isEmpty()) {
            Glide.with(holder.itemView)
                    .load(item.imageUrl)
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .centerCrop()
                    .into(holder.ivThumb);
        } else {
            holder.ivThumb.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        holder.itemView.setOnClickListener(v -> listener.onClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ShapeableImageView ivThumb;
        private final TextView tvTitle;
        private final TextView tvSubtitle;
        private final TextView tvPrice;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivSearchThumb);
            tvTitle = itemView.findViewById(R.id.tvSearchTitle);
            tvSubtitle = itemView.findViewById(R.id.tvSearchSubtitle);
            tvPrice = itemView.findViewById(R.id.tvSearchPrice);
        }
    }
}
