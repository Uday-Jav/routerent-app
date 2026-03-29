package com.sharerent.ui.chat;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.sharerent.data.model.ChatParticipantResponse;
import com.sharerent.data.model.ChatRoomResponse;
import com.sharerent.databinding.ActivityChatBinding;
import com.sharerent.util.SessionManager;

public class ChatActivity extends AppCompatActivity {

    private ActivityChatBinding binding;
    private ChatViewModel viewModel;
    private ChatAdapter adapter;

    private String currentUserId;
    private String otherUserName;
    private String bookingId;
    private String chatId;

    private final Handler pollingHandler = new Handler(Looper.getMainLooper());
    private Runnable pollingRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        otherUserName = getIntent().getStringExtra("userName");
        bookingId = getIntent().getStringExtra("bookingId");
        chatId = getIntent().getStringExtra("chatId");

        setupToolbar();
        setupRecycler();

        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        SessionManager sessionManager = new SessionManager(this);
        currentUserId = sessionManager.getUserId();
        adapter.setCurrentUserId(currentUserId);
        observeMessages();
        binding.etMessage.setEnabled(false);
        binding.btnSend.setEnabled(false);

        if (isBlank(bookingId) && isBlank(chatId)) {
            Toast.makeText(this, "Chat is available from an active booking", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        viewModel.openChat(bookingId, chatId);
        binding.btnSend.setOnClickListener(v -> sendMessage());
        setupPolling();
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
    }

    private void setupPolling() {
        pollingRunnable = new Runnable() {
            @Override
            public void run() {
                viewModel.refreshChat();
                pollingHandler.postDelayed(this, 5000);
            }
        };
    }

    private void observeMessages() {
        viewModel.getChatRoom().observe(this, this::bindRoom);

        viewModel.getMessages().observe(this, messages -> {
            adapter.submitList(messages);
            if (messages != null && !messages.isEmpty()) {
                binding.rvMessages.scrollToPosition(messages.size() - 1);
            }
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
}
