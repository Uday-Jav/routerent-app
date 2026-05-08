package com.sharerent.ui.booking;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.sharerent.R;
import com.sharerent.databinding.FragmentBookingBinding;
import com.sharerent.ui.chat.ChatActivity;
import com.sharerent.util.ActivityLauncher;
import com.sharerent.util.SessionManager;
import com.sharerent.util.UiFeedback;

public class BookingFragment extends Fragment {

    private FragmentBookingBinding binding;
    private BookingViewModel viewModel;
    private BookingAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBookingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(BookingViewModel.class);

        setupRecycler();
        setupTabs();
        observeData();

        android.widget.Button btnEmpty = binding.layoutEmpty.findViewById(R.id.btnEmptyCta);
        if (btnEmpty != null) {
            btnEmpty.setText("Refresh");
            btnEmpty.setOnClickListener(v -> {
                if (binding.tabLayout.getSelectedTabPosition() == 0) {
                    viewModel.loadMyBookings();
                } else {
                    viewModel.loadOwnerBookings();
                }
            });
        }

        viewModel.loadMyBookings();
    }

    private void setupRecycler() {
        SessionManager sessionManager = new SessionManager(requireContext());
        String currentUserId = sessionManager.getUserId();

        adapter = new BookingAdapter(currentUserId, new BookingAdapter.BookingActions() {
            @Override
            public void onApprove(String bookingId) {
                viewModel.approveBooking(bookingId);
            }

            @Override
            public void onReject(String bookingId) {
                viewModel.rejectBooking(bookingId, "Request declined");
            }

            @Override
            public void onVerifyPickup(String bookingId) {
                showPickupOtpDialog(bookingId);
            }

            @Override
            public void onComplete(String bookingId) {
                viewModel.completeBooking(bookingId);
            }

            @Override
            public void onClaimDeposit(String bookingId) {
                showClaimDepositDialog(bookingId);
            }

            @Override
            public void onOpenChat(String bookingId, String otherUserName) {
                if (bookingId == null || bookingId.trim().isEmpty()) {
                    UiFeedback.showMessage(BookingFragment.this, binding.getRoot(), "Chat is available after a booking is created.");
                    return;
                }
                Intent intent = new Intent(requireContext(), ChatActivity.class);
                intent.putExtra("bookingId", bookingId);
                intent.putExtra("bookingType", "RENTAL");
                intent.putExtra("userName", otherUserName);
                ActivityLauncher.safeStartActivity(BookingFragment.this, intent, "Booking chat", "We couldn't open chat right now.");
            }
        });

        binding.rvBookings.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvBookings.setAdapter(adapter);
    }

    private void setupTabs() {
        binding.tabLayout
                .addOnTabSelectedListener(new com.google.android.material.tabs.TabLayout.OnTabSelectedListener() {
                    @Override
                    public void onTabSelected(com.google.android.material.tabs.TabLayout.Tab tab) {
                        if (tab.getPosition() == 0) {
                            viewModel.loadMyBookings();
                        } else {
                            viewModel.loadOwnerBookings();
                        }
                    }

                    @Override
                    public void onTabUnselected(com.google.android.material.tabs.TabLayout.Tab tab) {
                    }

                    @Override
                    public void onTabReselected(com.google.android.material.tabs.TabLayout.Tab tab) {
                    }
                });
    }

    private void observeData() {
        viewModel.getBookings().observe(getViewLifecycleOwner(), bookings -> {
            adapter.submitList(bookings);
            if (bookings == null || bookings.isEmpty()) {
                binding.layoutEmpty.setVisibility(View.VISIBLE);
                android.widget.TextView tvTitle = binding.layoutEmpty.findViewById(R.id.tvEmptyTitle);
                android.widget.TextView tvSubtitle = binding.layoutEmpty.findViewById(R.id.tvEmptySubtitle);
                if (tvTitle != null) tvTitle.setText("No bookings found");
                if (tvSubtitle != null) tvSubtitle.setText("Check back later or explore new items.");

                binding.rvBookings.setVisibility(View.GONE);
            } else {
                binding.layoutEmpty.setVisibility(View.GONE);
                binding.rvBookings.setVisibility(View.VISIBLE);
            }
        });

        viewModel.isLoading().observe(getViewLifecycleOwner(),
                loading -> binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE));

        viewModel.getError().observe(getViewLifecycleOwner(), error -> {
            if (error != null && !error.isBlank()) {
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });

        viewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isBlank()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                viewModel.clearMessage();
            }
        });
    }

    private void showPickupOtpDialog(String bookingId) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        builder.setTitle("Enter Pickup OTP");

        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setHint("4-digit OTP from renter");
        builder.setView(input);

        builder.setPositiveButton("Verify", (dialog, which) -> {
            String otp = input.getText().toString().trim();
            if (otp.length() == 4) {
                viewModel.verifyPickup(bookingId, otp);
            } else {
                Toast.makeText(requireContext(), "Enter a valid OTP", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showClaimDepositDialog(String bookingId) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        builder.setTitle("Claim Security Deposit");
        builder.setMessage("Please provide a reason for claiming the deposit (e.g., damage, late return).");

        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setHint("Reason for claim");
        builder.setView(input);

        builder.setPositiveButton("Claim", (dialog, which) -> {
            String reason = input.getText().toString().trim();
            if (!reason.isEmpty()) {
                viewModel.claimDeposit(bookingId, reason);
            } else {
                Toast.makeText(requireContext(), "Reason is required to claim", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
