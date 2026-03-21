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

/**
 * NearbyItemAdapter — Renders rich item cards with:
 * - Item image
 * - Owner verification badge
 * - Rating
 * - Distance / location
 * - Price per day
 * - Delivery option indicator
 * - Trust indicators
 */
public class NearbyItemAdapter extends RecyclerView.Adapter<NearbyItemAdapter.ViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(NearbyItem item);
    }

    private final OnItemClickListener listener;
    private List<NearbyItem> items = new ArrayList<>();

    public NearbyItemAdapter(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<NearbyItem> newItems) {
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
        NearbyItem item = items.get(position);

        // Title & Price
        holder.tvTitle.setText(item.getTitle());
        holder.tvPrice.setText(item.getPrice());

        // Owner
        if (holder.tvOwnerName != null) {
            holder.tvOwnerName.setText(item.getOwnerName());
        }

        // Rating
        double rating = item.getRating();
        if (rating > 0) {
            holder.tvRating.setText(String.format("%.1f", rating));
            holder.tvRating.setVisibility(View.VISIBLE);
        } else {
            holder.tvRating.setText("New");
            holder.tvRating.setVisibility(View.VISIBLE);
        }

        // Verified badge
        holder.ivVerifiedBadge.setVisibility(
                item.isOwnerVerified() ? View.VISIBLE : View.GONE);

        // Distance / location
        holder.tvDistance.setText(item.getDistance());

        // Load item image
        String photoUrl = item.getFirstPhotoUrl();
        if (photoUrl != null && !photoUrl.isEmpty()) {
            Glide.with(holder.itemView)
                    .load(photoUrl)
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .centerCrop()
                    .into(holder.ivItemImage);
        } else {
            holder.ivItemImage.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        // Load owner image
        if (item.item != null && item.item.owner != null
                && item.item.owner.profilePhotoUrl != null
                && !item.item.owner.profilePhotoUrl.isEmpty()) {
            Glide.with(holder.itemView)
                    .load(item.item.owner.profilePhotoUrl)
                    .placeholder(android.R.drawable.ic_menu_camera)
                    .error(android.R.drawable.ic_menu_camera)
                    .centerCrop()
                    .into(holder.ivOwnerPhoto);
        } else {
            holder.ivOwnerPhoto.setImageResource(android.R.drawable.ic_menu_camera);
        }

        // Click
        holder.itemView.setOnClickListener(v -> listener.onItemClick(item));

        // Request button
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
        ImageView ivItemImage, ivOwnerPhoto, ivVerifiedBadge;
        TextView tvTitle, tvPrice, tvOwnerName, tvRating, tvDistance;
        View btnRequest;

        ViewHolder(View v) {
            super(v);
            ivItemImage = v.findViewById(R.id.ivItemImage);
            ivOwnerPhoto = v.findViewById(R.id.ivOwnerPhoto);
            ivVerifiedBadge = v.findViewById(R.id.ivVerifiedBadge);
            tvTitle = v.findViewById(R.id.tvItemTitle);
            tvPrice = v.findViewById(R.id.tvItemPrice);
            tvOwnerName = v.findViewById(R.id.tvOwnerName);
            tvRating = v.findViewById(R.id.tvRating);
            tvDistance = v.findViewById(R.id.tvItemDistance);
            btnRequest = v.findViewById(R.id.btnRequest);
        }
    }
}
