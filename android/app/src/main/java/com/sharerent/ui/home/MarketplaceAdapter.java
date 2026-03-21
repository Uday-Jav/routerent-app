package com.sharerent.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.sharerent.R;

import java.util.ArrayList;
import java.util.List;

public class MarketplaceAdapter extends RecyclerView.Adapter<MarketplaceAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(MarketplaceItem item);
    }

    private final OnItemClickListener listener;
    private List<MarketplaceItem> items = new ArrayList<>();

    public MarketplaceAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<MarketplaceItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_nearby, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MarketplaceItem item = items.get(position);

        holder.tvTitle.setText(item.title != null ? item.title : "Untitled");
        holder.tvPrice.setText("₹" + (int) item.pricePerDay + "/day");

        if (holder.tvOwnerName != null) {
            holder.tvOwnerName.setText(item.ownerName != null ? item.ownerName : "Student");
        }

        double rating = item.ownerRating;
        if (rating > 0) {
            holder.tvRating.setText(String.format("%.1f", rating));
            holder.tvRating.setVisibility(View.VISIBLE);
        } else {
            holder.tvRating.setText("New");
            holder.tvRating.setVisibility(View.VISIBLE);
        }

        holder.tvDistance.setText(item.location != null ? item.location.split(",")[0] : "Nearby");

        if (item.imageUrl != null && !item.imageUrl.isEmpty()) {
            Glide.with(holder.itemView)
                    .load(item.imageUrl)
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .centerCrop()
                    .into(holder.ivItemImage);
        } else {
            holder.ivItemImage.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(item));

        if (holder.btnRequest != null) {
            holder.btnRequest.setOnClickListener(v -> listener.onItemClick(item));
        }

        holder.itemView.setAlpha(0f);
        holder.itemView.setTranslationY(20f);
        holder.itemView.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260)
                .setStartDelay(Math.min(position * 35L, 220L))
                .start();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivItemImage;
        TextView tvTitle, tvPrice, tvOwnerName, tvRating, tvDistance;
        View btnRequest;

        ViewHolder(View v) {
            super(v);
            ivItemImage = v.findViewById(R.id.ivItemImage);
            tvTitle = v.findViewById(R.id.tvItemTitle);
            tvPrice = v.findViewById(R.id.tvItemPrice);
            tvOwnerName = v.findViewById(R.id.tvOwnerName);
            tvRating = v.findViewById(R.id.tvRating);
            tvDistance = v.findViewById(R.id.tvItemDistance);
            btnRequest = v.findViewById(R.id.btnRequest);
        }
    }
}
