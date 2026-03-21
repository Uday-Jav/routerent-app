package com.sharerent.ui.routeshare;

import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.sharerent.R;
import com.sharerent.data.model.Trip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TripResultAdapter extends RecyclerView.Adapter<TripResultAdapter.TripViewHolder> {

    public interface OnTripClickListener {
        void onClick(Trip trip);
    }

    private final OnTripClickListener listener;
    private final List<Trip> trips = new ArrayList<>();

    public TripResultAdapter(OnTripClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Trip> list) {
        trips.clear();
        if (list != null) {
            trips.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TripViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_route_result, parent, false);
        return new TripViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TripViewHolder holder, int position) {
        Trip trip = trips.get(position);

        String name = "Student Rider";
        double rating = 0.0;
        String photoUrl = null;
        if (trip.driver != null) {
            if (trip.driver.fullName != null && !trip.driver.fullName.trim().isEmpty()) {
                name = trip.driver.fullName;
            }
            rating = trip.driver.rating;
            photoUrl = trip.driver.profilePhotoUrl;
        }

        holder.tvTravelerName.setText(name);
        holder.tvTrustScore.setText(String.format(Locale.US, "%.1f", rating));
        holder.tvFrom.setText(trip.originAddress != null ? trip.originAddress : "Unknown origin");
        holder.tvTo.setText(trip.destAddress != null ? trip.destAddress : "Unknown destination");
        holder.tvReward.setText("₹" + String.format(Locale.US, "%.0f", trip.pricePerSeat));
        holder.tvItemsCount.setText(trip.seatsAvailable + " seats available");
        holder.tvCollege.setText(trip.departureTime != null ? "Departure: " + trip.departureTime : "Upcoming trip");

        if (photoUrl != null && !photoUrl.isEmpty()) {
            Glide.with(holder.itemView)
                    .load(photoUrl)
                    .placeholder(R.drawable.ic_nav_profile)
                    .error(R.drawable.ic_nav_profile)
                    .into(holder.ivTravelerPhoto);
        } else {
            holder.ivTravelerPhoto.setImageResource(R.drawable.ic_nav_profile);
        }

        holder.btnCallDriver.setOnClickListener(v -> {
            if (trip.driver != null && trip.driver.phone != null) {
                Intent intent = new Intent(Intent.ACTION_DIAL);
                intent.setData(Uri.parse("tel:" + trip.driver.phone));
                holder.itemView.getContext().startActivity(intent);
            } else {
                Toast.makeText(holder.itemView.getContext(), "Phone number not available", Toast.LENGTH_SHORT).show();
            }
        });

        holder.itemView.setOnClickListener(v -> listener.onClick(trip));
    }

    @Override
    public int getItemCount() {
        return trips.size();
    }

    static class TripViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivTravelerPhoto;
        private final TextView tvTravelerName;
        private final TextView tvCollege;
        private final TextView tvTrustScore;
        private final TextView tvFrom;
        private final TextView tvTo;
        private final TextView tvReward;
        private final TextView tvItemsCount;
        private final ImageButton btnCallDriver;

        TripViewHolder(@NonNull View itemView) {
            super(itemView);
            ivTravelerPhoto = itemView.findViewById(R.id.ivTravelerPhoto);
            tvTravelerName = itemView.findViewById(R.id.tvTravelerName);
            tvCollege = itemView.findViewById(R.id.tvCollege);
            tvTrustScore = itemView.findViewById(R.id.tvTrustScore);
            tvFrom = itemView.findViewById(R.id.tvFrom);
            tvTo = itemView.findViewById(R.id.tvTo);
            tvReward = itemView.findViewById(R.id.tvReward);
            tvItemsCount = itemView.findViewById(R.id.tvItemsCount);
            btnCallDriver = itemView.findViewById(R.id.btnCallDriver);
        }
    }
}
