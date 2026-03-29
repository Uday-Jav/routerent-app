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
import com.sharerent.data.model.BookingModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.BookingViewHolder> {

    public interface BookingActions {
        void onApprove(String bookingId);
        void onReject(String bookingId);
        void onVerifyPickup(String bookingId);
        void onComplete(String bookingId);
        void onClaimDeposit(String bookingId);
        void onOpenChat(String bookingId, String otherUserName);
    }

    private final BookingActions actions;
    private final String currentUserId;
    private List<BookingModel> bookings = new ArrayList<>();

    public BookingAdapter(String currentUserId, BookingActions actions) {
        this.currentUserId = currentUserId;
        this.actions = actions;
    }

    public void submitList(List<BookingModel> list) {
        bookings = list != null ? list : new ArrayList<>();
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
        holder.bind(bookings.get(position), actions, currentUserId);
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
        private final TextView tvOwnerName;
        private final TextView tvPriceInfo;
        private final View layoutActions;
        private final MaterialButton btnPrimary;
        private final MaterialButton btnSecondary;

        BookingViewHolder(@NonNull View itemView) {
            super(itemView);
            ivItemImage = itemView.findViewById(R.id.ivItemImage);
            tvItemTitle = itemView.findViewById(R.id.tvItemTitle);
            tvBookingDates = itemView.findViewById(R.id.tvBookingDates);
            tvOwnerName = itemView.findViewById(R.id.tvOwnerName);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvPriceInfo = itemView.findViewById(R.id.tvPriceInfo);
            layoutActions = itemView.findViewById(R.id.layoutActions);
            btnPrimary = itemView.findViewById(R.id.btnPrimary);
            btnSecondary = itemView.findViewById(R.id.btnSecondary);
        }

        void bind(BookingModel booking, BookingActions actions, String currentUserId) {
            tvItemTitle.setText(booking.item != null ? booking.item.title : "Unknown Item");
            tvBookingDates.setText(formatDateRange(booking.startDate, booking.endDate));

            String status = booking.status != null ? booking.status : "PENDING";
            tvStatus.setText(formatStatus(status));
            tvPriceInfo.setText(buildPriceSummary(booking));

            boolean isOwner = false;
            if (booking.item != null && booking.item.owner != null && currentUserId != null) {
                isOwner = currentUserId.equals(booking.item.owner.id);
            }

            String otherName = "Chat";
            if (isOwner) {
                otherName = resolveUserName(booking.renter, "Renter");
            } else {
                otherName = booking.item != null ? resolveOwnerName(booking.item.owner, "Owner") : "Owner";
            }
            final String finalOtherName = otherName;
            itemView.setOnClickListener(v -> actions.onOpenChat(booking.id, finalOtherName));

            if (isOwner && booking.renter != null) {
                tvOwnerName.setText("Renter: " + resolveUserName(booking.renter, "Renter"));
                tvOwnerName.setVisibility(View.VISIBLE);
            } else if (booking.item != null && booking.item.owner != null) {
                tvOwnerName.setText("Owner: " + resolveOwnerName(booking.item.owner, "Owner"));
                tvOwnerName.setVisibility(View.VISIBLE);
            } else {
                tvOwnerName.setVisibility(View.GONE);
            }

            if (booking.item != null && booking.item.photoUrls != null && !booking.item.photoUrls.isEmpty()) {
                Glide.with(itemView).load(booking.item.photoUrls.get(0)).into(ivItemImage);
            } else {
                ivItemImage.setImageResource(android.R.color.transparent);
            }

            layoutActions.setVisibility(View.GONE);
            btnPrimary.setVisibility(View.GONE);
            btnSecondary.setVisibility(View.GONE);
            btnPrimary.setEnabled(true);
            btnSecondary.setEnabled(true);
            btnPrimary.setOnClickListener(null);
            btnSecondary.setOnClickListener(null);

            switch (status) {
                case "REQUESTED":
                case "PENDING":
                    layoutActions.setVisibility(View.VISIBLE);
                    if (isOwner) {
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText("Approve");
                        btnPrimary.setOnClickListener(v -> actions.onApprove(booking.id));
                        btnSecondary.setVisibility(View.VISIBLE);
                        btnSecondary.setText("Reject");
                        btnSecondary.setOnClickListener(v -> actions.onReject(booking.id));
                    } else {
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText("Request Pending");
                        btnPrimary.setEnabled(false);
                    }
                    break;
                case "ACCEPTED":
                case "APPROVED":
                    layoutActions.setVisibility(View.VISIBLE);
                    btnPrimary.setVisibility(View.VISIBLE);
                    btnPrimary.setText("Awaiting Payment");
                    btnPrimary.setEnabled(false);
                    break;
                case "PAYMENT_DONE":
                    layoutActions.setVisibility(View.VISIBLE);
                    if (isOwner) {
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText("Verify Pickup");
                        btnPrimary.setOnClickListener(v -> actions.onVerifyPickup(booking.id));
                    } else {
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText("Wait for Verification");
                        btnPrimary.setEnabled(false);
                    }
                    break;
                case "ACTIVE":
                    layoutActions.setVisibility(View.VISIBLE);
                    if (!isOwner) {
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText("Complete Return");
                        btnPrimary.setOnClickListener(v -> actions.onComplete(booking.id));
                    } else {
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText("Awaiting Return");
                        btnPrimary.setEnabled(false);
                        btnSecondary.setVisibility(View.VISIBLE);
                        btnSecondary.setText("Claim");
                        btnSecondary.setOnClickListener(v -> actions.onClaimDeposit(booking.id));
                    }
                    break;
                default:
                    break;
            }
        }

        private String formatDateRange(String startDate, String endDate) {
            String start = startDate == null || startDate.isBlank() ? "TBD" : startDate;
            String end = endDate == null || endDate.isBlank() ? "TBD" : endDate;
            return start + " to " + end;
        }

        private String formatStatus(String status) {
            return status.replace("_", " ");
        }

        private String buildPriceSummary(BookingModel booking) {
            int total = (int) booking.totalAmount;
            int deposit = (int) booking.depositAmount;
            String paymentStatus = booking.paymentStatus == null || booking.paymentStatus.isBlank()
                    ? "PENDING"
                    : booking.paymentStatus.replace("_", " ");
            return String.format(
                    Locale.getDefault(),
                    "Total ₹%d • Deposit ₹%d • Payment %s",
                    total,
                    deposit,
                    paymentStatus);
        }

        private String resolveUserName(com.sharerent.data.model.User user, String fallback) {
            if (user == null) {
                return fallback;
            }

            String fullName = safeText(user.fullName);
            if (!fullName.isEmpty() && !isPlaceholderName(fullName)) {
                return fullName;
            }

            String phone = safeText(user.phone).replaceAll("\\D", "");
            if (phone.length() >= 4) {
                return fallback + " " + phone.substring(phone.length() - 4);
            }
            return fullName.isEmpty() ? fallback : fullName;
        }

        private String resolveOwnerName(com.sharerent.data.model.Item.OwnerInfo owner, String fallback) {
            if (owner == null) {
                return fallback;
            }

            String fullName = safeText(owner.fullName);
            if (!fullName.isEmpty() && !isPlaceholderName(fullName)) {
                return fullName;
            }

            String phone = safeText(owner.phone).replaceAll("\\D", "");
            if (phone.length() >= 4) {
                return fallback + " " + phone.substring(phone.length() - 4);
            }
            return fullName.isEmpty() ? fallback : fullName;
        }

        private boolean isPlaceholderName(String value) {
            String normalized = value.trim().toLowerCase(Locale.US);
            return "user".equals(normalized) || "student".equals(normalized);
        }

        private String safeText(String value) {
            return value == null ? "" : value.trim();
        }
    }
}
