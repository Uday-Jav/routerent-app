package com.sharerent.ui.booking;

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
import com.sharerent.data.model.Booking;

import java.util.ArrayList;
import java.util.List;

public class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.BookingViewHolder> {

    public interface BookingActions {
        void onApprove(String bookingId);
        void onReject(String bookingId);
        void onVerifyPickup(String bookingId);
        void onComplete(String bookingId);
        void onClaimDeposit(String bookingId);
    }

    private final BookingActions actions;
    private List<Booking> bookings = new ArrayList<>();

    public BookingAdapter(BookingActions actions) {
        this.actions = actions;
    }

    public void submitList(List<Booking> list) {
        this.bookings = list;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BookingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_booking, parent, false);
        return new BookingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BookingViewHolder holder, int position) {
        Booking booking = bookings.get(position);
        holder.bind(booking, actions);
    }

    @Override
    public int getItemCount() {
        return bookings != null ? bookings.size() : 0;
    }

    static class BookingViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivItemImage;
        private final TextView tvItemTitle;
        private final TextView tvBookingDates;
        private final TextView tvStatus;
        private final TextView tvPriceInfo;
        private final View layoutActions;
        private final MaterialButton btnPrimary;
        private final MaterialButton btnSecondary;

        BookingViewHolder(@NonNull View itemView) {
            super(itemView);
            ivItemImage = itemView.findViewById(R.id.ivItemImage);
            tvItemTitle = itemView.findViewById(R.id.tvItemTitle);
            tvBookingDates = itemView.findViewById(R.id.tvBookingDates);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvPriceInfo = itemView.findViewById(R.id.tvPriceInfo);
            layoutActions = itemView.findViewById(R.id.layoutActions);
            btnPrimary = itemView.findViewById(R.id.btnPrimary);
            btnSecondary = itemView.findViewById(R.id.btnSecondary);
        }

        void bind(Booking booking, BookingActions actions) {
            tvItemTitle.setText(booking.item != null ? booking.item.title : "Unknown Item");
            tvBookingDates.setText(booking.startDate + " to " + booking.endDate);
            tvStatus.setText(booking.status);
            tvPriceInfo.setText("Total: ₹" + (int)booking.totalAmount + " + ₹" + (int)booking.depositAmount + " dep");

            if (booking.item != null && booking.item.photoUrls != null && !booking.item.photoUrls.isEmpty()) {
                Glide.with(itemView).load(booking.item.photoUrls.get(0)).into(ivItemImage);
            }

            // Reset visibility
            layoutActions.setVisibility(View.GONE);
            btnPrimary.setVisibility(View.GONE);
            btnSecondary.setVisibility(View.GONE);

            // Action Logic (Simplified: assume we are the owner for these buttons)
            // In a real app, we'd check if we are the owner or renter.
            String status = booking.status != null ? booking.status : "PENDING";
            
            switch (status) {
                case "PENDING":
                    layoutActions.setVisibility(View.VISIBLE);
                    btnPrimary.setVisibility(View.VISIBLE);
                    btnPrimary.setText("Approve");
                    btnPrimary.setOnClickListener(v -> actions.onApprove(booking.id));
                    btnSecondary.setVisibility(View.VISIBLE);
                    btnSecondary.setText("Reject");
                    btnSecondary.setOnClickListener(v -> actions.onReject(booking.id));
                    break;
                case "PAYMENT_DONE":
                    layoutActions.setVisibility(View.VISIBLE);
                    btnPrimary.setVisibility(View.VISIBLE);
                    btnPrimary.setText("Verify Pickup");
                    btnPrimary.setOnClickListener(v -> actions.onVerifyPickup(booking.id));
                    break;
                case "ACTIVE":
                    layoutActions.setVisibility(View.VISIBLE);
                    btnPrimary.setVisibility(View.VISIBLE);
                    btnPrimary.setText("Complete");
                    btnPrimary.setOnClickListener(v -> actions.onComplete(booking.id));
                    btnSecondary.setVisibility(View.VISIBLE);
                    btnSecondary.setText("Claim");
                    btnSecondary.setOnClickListener(v -> actions.onClaimDeposit(booking.id));
                    break;
            }
        }
    }
}

