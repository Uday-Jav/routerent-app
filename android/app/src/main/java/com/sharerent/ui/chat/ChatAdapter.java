package com.sharerent.ui.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.sharerent.R;
import com.sharerent.data.model.ChatMessageResponse;

import java.util.ArrayList;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;

    private final List<ChatMessageResponse> messages = new ArrayList<>();
    private String currentUserId;

    public void submitList(List<ChatMessageResponse> list) {
        messages.clear();
        if (list != null) {
            messages.addAll(list);
        }
        notifyDataSetChanged();
    }

    public void setCurrentUserId(String userId) {
        this.currentUserId = userId;
    }

    @Override
    public int getItemViewType(int position) {
        ChatMessageResponse msg = messages.get(position);
        if (msg.senderId != null && msg.senderId.equals(currentUserId)) {
            return TYPE_SENT;
        }
        return TYPE_RECEIVED;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_SENT) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_sent, parent, false);
            return new SentViewHolder(view);
        }
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_received, parent, false);
        return new ReceivedViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessageResponse msg = messages.get(position);
        if (holder instanceof SentViewHolder) {
            ((SentViewHolder) holder).bind(msg);
        } else {
            ((ReceivedViewHolder) holder).bind(msg);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class SentViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage;
        TextView tvTime;

        SentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
        }

        void bind(ChatMessageResponse msg) {
            tvMessage.setText(resolveMessageText(msg));
            if (msg.createdAt != null && msg.createdAt.length() > 16) {
                tvTime.setText(msg.createdAt.substring(11, 16));
            } else {
                tvTime.setText(msg.createdAt);
            }
        }
    }

    static class ReceivedViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage;
        TextView tvTime;

        ReceivedViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
        }

        void bind(ChatMessageResponse msg) {
            tvMessage.setText(resolveMessageText(msg));
            if (msg.createdAt != null && msg.createdAt.length() > 16) {
                tvTime.setText(msg.createdAt.substring(11, 16));
            } else {
                tvTime.setText(msg.createdAt);
            }
        }
    }

    private static String resolveMessageText(ChatMessageResponse msg) {
        if (msg.message != null && !msg.message.trim().isEmpty()) {
            return msg.message;
        }
        if (msg.imageUrl != null && !msg.imageUrl.trim().isEmpty()) {
            return "Image";
        }
        return "";
    }
}
