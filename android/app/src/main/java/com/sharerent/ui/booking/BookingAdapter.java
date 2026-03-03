package com.sharerent.ui.booking;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import android.view.ViewGroup;
import android.view.View;

public class BookingAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public interface BookingActions {
        void onApprove(String bookingId);

        void onReject(String bookingId);

        void onVerifyPickup(String bookingId);

        void onComplete(String bookingId);
    }

    public BookingAdapter(BookingActions actions) {
    }

    private java.util.List<com.sharerent.data.model.Booking> bookings = new java.util.ArrayList<>();

    public void submitList(java.util.List<com.sharerent.data.model.Booking> list) {
        this.bookings = list;
        notifyDataSetChanged();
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
        return bookings != null ? bookings.size() : 0;
    }
}
