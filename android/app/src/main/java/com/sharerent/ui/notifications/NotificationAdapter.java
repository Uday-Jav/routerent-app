package com.sharerent.ui.notifications;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.sharerent.R;
import com.sharerent.data.model.Notification;

public class NotificationAdapter extends ListAdapter<Notification, NotificationAdapter.ViewHolder> {

    private final OnNotificationClickListener listener;

    public interface OnNotificationClickListener {
        void onClick(Notification notification);
    }

    public NotificationAdapter(OnNotificationClickListener listener) {
        super(new DiffUtil.ItemCallback<Notification>() {
            @Override
            public boolean areItemsTheSame(@NonNull Notification oldItem, @NonNull Notification newItem) {
                return oldItem.id.equals(newItem.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Notification oldItem, @NonNull Notification newItem) {
                return oldItem.isRead == newItem.isRead;
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Notification notification = getItem(position);
        holder.bind(notification, listener);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvMessage, tvTime;
        ImageView ivIcon;
        View vUnreadDot;
        View root;

        ViewHolder(View itemView) {
            super(itemView);
            root = itemView;
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            ivIcon = itemView.findViewById(R.id.ivIcon);
            vUnreadDot = itemView.findViewById(R.id.vUnreadDot);
        }

        void bind(Notification notification, OnNotificationClickListener listener) {
            tvTitle.setText(notification.title);
            tvMessage.setText(notification.message);

            if (notification.price != null && !notification.price.isEmpty()) {
                tvMessage.append("\nPrice: ₹" + notification.price);
            }
            if (notification.offererName != null && !notification.offererName.isEmpty()) {
                tvMessage.append("\nFrom: " + notification.offererName);
            }

            // Format time nicely if possible, fallback to raw string
            if (notification.createdAt != null && notification.createdAt.length() >= 16) {
                tvTime.setText(
                        notification.createdAt.substring(0, 10) + " " + notification.createdAt.substring(11, 16));
            } else {
                tvTime.setText("Just now");
            }

            vUnreadDot.setVisibility(notification.isRead ? View.GONE : View.VISIBLE);

            // Determine icon and color based on type
            int iconRes = android.R.drawable.ic_dialog_info;
            String colorHex = "#4ECCA3"; // Primary

            if ("NEW_ITEM".equals(notification.type)) {
                colorHex = "#3B82F6"; // Blue
            } else if ("NEW_RIDE".equals(notification.type)) {
                colorHex = "#F59E0B"; // Amber
            } else if ("REQUEST".equals(notification.type) || "BOOKING_REQUEST".equals(notification.type)) {
                colorHex = "#FF6B6B"; // Coral
            }

            if (notification.imageUrl != null && !notification.imageUrl.isEmpty()) {
                ivIcon.setBackground(null);
                ivIcon.setImageTintList(null);
                ivIcon.setPadding(0, 0, 0, 0);
                Glide.with(ivIcon.getContext())
                        .load(notification.imageUrl)
                        .placeholder(iconRes)
                        .centerCrop()
                        .circleCrop()
                        .into(ivIcon);
            } else {
                ivIcon.setBackgroundResource(R.drawable.bg_circle_green_light);
                ivIcon.setImageTintList(ColorStateList.valueOf(Color.parseColor(colorHex)));
                int padding = (int) (12 * ivIcon.getContext().getResources().getDisplayMetrics().density);
                ivIcon.setPadding(padding, padding, padding, padding);
                ivIcon.setImageResource(iconRes);
            }

            root.setOnClickListener(v -> listener.onClick(notification));
        }
    }
}
