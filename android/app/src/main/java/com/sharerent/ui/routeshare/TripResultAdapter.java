package com.sharerent.ui.routeshare;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import android.view.ViewGroup;
import android.view.View;

public class TripResultAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public interface OnTripClickListener {
        void onClick(com.sharerent.data.model.Trip trip);
    }

    public TripResultAdapter(OnTripClickListener listener) {
    }

    public void submitList(java.util.List<com.sharerent.data.model.Trip> list) {
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RecyclerView.ViewHolder(new View(parent.getContext())) {
        };
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
    }

    @Override
    public int getItemCount() {
        return 0;
    }
}
