package com.sharerent.ui.chat;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.sharerent.databinding.ActivityChatBinding;
import com.sharerent.util.SessionManager;

import android.os.Handler;
import android.os.Looper;

/**
 * ChatActivity — real-time encrypted chat between renter and owner.
 *
 * Security:
 * - All messages AES-256-GCM encrypted before sending
 * - FLAG_SECURE prevents screenshots of sensitive conversations
 */
public class ChatActivity extends AppCompatActivity {

    private ActivityChatBinding binding;
    private ChatViewModel viewModel;
    private ChatAdapter adapter;

    private String otherUserId;
    private String otherUserName;
    private String bookingId;
    
    private Handler pollingHandler = new Handler(Looper.getMainLooper());
    private Runnable pollingRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Block screenshots in chat (sensitive user data)
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE);

        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        otherUserId = getIntent().getStringExtra("userId");
        otherUserName = getIntent().getStringExtra("userName");
        bookingId = getIntent().getStringExtra("bookingId");

        setupToolbar();
        setupRecycler();

        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        observeMessages();
        
        SessionManager sessionManager = new SessionManager(this);
        adapter.setCurrentUserId(sessionManager.getUserId());
        
        viewModel.loadMessages(otherUserId, bookingId);

        binding.btnSend.setOnClickListener(v -> sendMessage());
        
        setupPolling();
    }

    private void setupPolling() {
        pollingRunnable = new Runnable() {
            @Override
            public void run() {
                viewModel.loadMessages(otherUserId, bookingId);
                pollingHandler.postDelayed(this, 5000); // Poll every 5 seconds
            }
        };
    }

    @Override
    protected void onResume() {
        super.onResume();
        pollingHandler.post(pollingRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pollingHandler.removeCallbacks(pollingRunnable);
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(otherUserName != null ? otherUserName : "Chat");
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

    private void observeMessages() {
        viewModel.getMessages().observe(this, messages -> {
            adapter.submitList(messages);
            if (messages != null && !messages.isEmpty()) {
                binding.rvMessages.scrollToPosition(messages.size() - 1);
            }
        });

        viewModel.getError().observe(this, error -> {
            if (error != null)
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
        });
    }

    private void sendMessage() {
        String text = binding.etMessage.getText().toString().trim();
        if (TextUtils.isEmpty(text))
            return;

        viewModel.sendMessage(otherUserId, bookingId, text);
        binding.etMessage.setText("");
    }
}
