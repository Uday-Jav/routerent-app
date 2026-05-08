package com.sharerent.ui.chat;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.sharerent.data.model.ChatParticipantResponse;
import com.sharerent.data.model.ChatRoomResponse;
import com.sharerent.databinding.ActivityChatBinding;
import com.sharerent.notification.NotificationIntents;
import com.sharerent.util.SessionManager;

public class ChatActivity extends AppCompatActivity {

    private ActivityChatBinding binding;
    private ChatViewModel viewModel;
    private ChatAdapter adapter;

    private String currentUserId;
    private String otherUserName;
    private String bookingId;
    private String bookingType;
    private String chatId;
    private boolean focusComposerOnOpen;
    private int lastMessageCount;

    private final Handler pollingHandler = new Handler(Looper.getMainLooper());
    private Runnable pollingRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        applyIntent(getIntent());

        setupToolbar();
        setupRecycler();

        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        SessionManager sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();
        adapter.setCurrentUserId(currentUserId);
        viewModel.setCurrentUserId(currentUserId);
        observeMessages();
        binding.etMessage.setEnabled(false);
        binding.btnSend.setEnabled(false);

        if (isBlank(bookingId) && isBlank(chatId)) {
            Toast.makeText(this, "Chat is available from an active booking", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        viewModel.openChat(bookingId, chatId, bookingType);
        binding.btnSend.setOnClickListener(v -> sendMessage());
        setupPolling();
        focusComposerIfRequested();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyIntent(intent);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(!isBlank(otherUserName) ? otherUserName : "Chat");
        }

        if (isBlank(bookingId) && isBlank(chatId)) {
            Toast.makeText(this, "Chat is available from an active booking", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (viewModel != null) {
            viewModel.openChat(bookingId, chatId, bookingType);
        }
        focusComposerIfRequested();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pollingRunnable != null) {
            pollingHandler.post(pollingRunnable);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        pollingHandler.removeCallbacksAndMessages(null);
    }

    @Override
    protected void onDestroy() {
        pollingHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(!isBlank(otherUserName) ? otherUserName : "Chat");
        }
        binding.toolbar.setNavigationOnClickListener(v -> onBackPressed());
    }

    private void setupRecycler() {
        adapter = new ChatAdapter();
        LinearLayoutManager llm = new LinearLayoutManager(this);
        llm.setStackFromEnd(true);
        binding.rvMessages.setLayoutManager(llm);
        binding.rvMessages.setAdapter(adapter);
        binding.rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@androidx.annotation.NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (dy < 0 && !recyclerView.canScrollVertically(-1)) {
                    viewModel.loadOlderMessages();
                }
            }
        });
    }

    private void setupPolling() {
        pollingRunnable = new Runnable() {
            @Override
            public void run() {
                viewModel.pollForUpdates();
                pollingHandler.postDelayed(this, 3000);
            }
        };
    }

    private void observeMessages() {
        viewModel.getChatRoom().observe(this, this::bindRoom);

        viewModel.getMessages().observe(this, messages -> {
            boolean shouldScroll = isNearBottom() || lastMessageCount == 0
                    || (messages != null && messages.size() > lastMessageCount && isLastMessageMine(messages));
            adapter.submitList(messages);
            lastMessageCount = messages != null ? messages.size() : 0;
            binding.tvEmpty.setVisibility(lastMessageCount == 0 ? View.VISIBLE : View.GONE);
            if (shouldScroll && messages != null && !messages.isEmpty()) {
                binding.rvMessages.scrollToPosition(messages.size() - 1);
            }
        });

        viewModel.isLoading().observe(this, loading ->
                binding.progressLoading.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE));

        viewModel.isLoadingOlder().observe(this, loading ->
                binding.progressOlder.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE));

        viewModel.getConnectionStatus().observe(this, status -> {
            boolean visible = status != null && !status.trim().isEmpty();
            binding.tvConnectionStatus.setVisibility(visible ? View.VISIBLE : View.GONE);
            binding.tvConnectionStatus.setText(visible ? status : "");
        });

        viewModel.getError().observe(this, error -> {
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindRoom(ChatRoomResponse room) {
        if (room == null) {
            return;
        }
        chatId = room.id;
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(resolveChatTitle(room));
        }

        boolean writable = !room.readOnly;
        binding.etMessage.setEnabled(writable);
        binding.btnSend.setEnabled(writable);
        binding.etMessage.setHint(writable
                ? "Type a message"
                : "Chat unlocks after the booking is accepted");
    }

    private void sendMessage() {
        String text = binding.etMessage.getText().toString().trim();
        if (TextUtils.isEmpty(text)) {
            return;
        }

        viewModel.sendMessage(text);
        binding.etMessage.setText("");
    }

    private boolean isNearBottom() {
        return binding == null || !binding.rvMessages.canScrollVertically(1);
    }

    private boolean isLastMessageMine(java.util.List<com.sharerent.data.model.ChatMessageResponse> messages) {
        if (messages == null || messages.isEmpty() || currentUserId == null) {
            return false;
        }
        com.sharerent.data.model.ChatMessageResponse lastMessage = messages.get(messages.size() - 1);
        return lastMessage != null && currentUserId.equals(lastMessage.senderId);
    }

    private String resolveChatTitle(ChatRoomResponse room) {
        if (isMeaningfulParticipantName(otherUserName)) {
            return otherUserName;
        }

        ChatParticipantResponse otherParticipant = room.requester;
        if (otherParticipant != null && currentUserId != null && currentUserId.equals(otherParticipant.id)) {
            otherParticipant = room.provider;
        } else if (room.provider != null && currentUserId != null && currentUserId.equals(room.provider.id)) {
            otherParticipant = room.requester;
        }

        if (otherParticipant != null && !isBlank(otherParticipant.fullName)) {
            return otherParticipant.fullName;
        }
        return "Chat";
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private boolean isMeaningfulParticipantName(String value) {
        if (isBlank(value)) {
            return false;
        }

        String normalized = value.trim().toLowerCase();
        return !"user".equals(normalized)
                && !"student".equals(normalized)
                && !"chat".equals(normalized);
    }

    private void applyIntent(Intent intent) {
        if (intent == null) {
            return;
        }

        otherUserName = firstNonBlank(
                intent.getStringExtra(NotificationIntents.EXTRA_USER_NAME),
                intent.getStringExtra("userName"));
        bookingId = firstNonBlank(
                intent.getStringExtra(NotificationIntents.EXTRA_BOOKING_ID),
                intent.getStringExtra("bookingId"));
        bookingType = firstNonBlank(
                intent.getStringExtra(NotificationIntents.EXTRA_BOOKING_TYPE),
                intent.getStringExtra("bookingType"),
                intent.getStringExtra("booking_type"));
        chatId = firstNonBlank(
                intent.getStringExtra(NotificationIntents.EXTRA_CHAT_ID),
                intent.getStringExtra("chatId"));
        focusComposerOnOpen = intent.getBooleanExtra(NotificationIntents.EXTRA_FOCUS_COMPOSER, false)
                || intent.getBooleanExtra("focusComposer", false);
    }

    private void focusComposerIfRequested() {
        if (!focusComposerOnOpen || binding == null) {
            return;
        }

        binding.etMessage.post(() -> {
            binding.etMessage.requestFocus();
            binding.etMessage.setSelection(binding.etMessage.getText().length());
        });
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (!isBlank(value)) {
                return value;
            }
        }
        return null;
    }
}
