package com.sharerent.ui.wallet;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.razorpay.Checkout;
import com.razorpay.PaymentData;
import com.sharerent.BuildConfig;
import com.sharerent.R;
import com.sharerent.data.model.PaymentOrderResponse;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * WalletFragment - Wallet screen with Razorpay top-ups.
 */
public class WalletFragment extends Fragment {

    private WalletViewModel viewModel;
    private TransactionAdapter transactionAdapter;
    private TextView tvBalance;
    private TextView tvDepositLocked;
    private View emptyTransactions;
    private RecyclerView rvTransactions;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_wallet, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(WalletViewModel.class);

        Checkout.preload(requireContext());

        tvBalance = view.findViewById(R.id.tvBalance);
        tvDepositLocked = view.findViewById(R.id.tvDepositLocked);
        emptyTransactions = view.findViewById(R.id.emptyTransactions);
        rvTransactions = view.findViewById(R.id.rvTransactions);

        transactionAdapter = new TransactionAdapter();
        rvTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvTransactions.setAdapter(transactionAdapter);

        view.findViewById(R.id.btnAddMoney).setOnClickListener(v -> viewModel.createTopUpOrder(500));
        view.findViewById(R.id.btnWithdraw).setOnClickListener(v ->
                Toast.makeText(requireContext(), "Enter UPI ID to withdraw earnings", Toast.LENGTH_SHORT).show());
        view.findViewById(R.id.btnDepositLock).setOnClickListener(v ->
                Toast.makeText(requireContext(), "Deposits are locked during active rentals", Toast.LENGTH_SHORT).show());

        view.findViewById(R.id.chipAdd100).setOnClickListener(v -> viewModel.createTopUpOrder(100));
        view.findViewById(R.id.chipAdd250).setOnClickListener(v -> viewModel.createTopUpOrder(250));
        view.findViewById(R.id.chipAdd500).setOnClickListener(v -> viewModel.createTopUpOrder(500));

        MaterialButtonToggleGroup toggleFilter = view.findViewById(R.id.toggleFilter);
        toggleFilter.check(R.id.btnFilterAll);
        toggleFilter.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            if (checkedId == R.id.btnFilterAll) {
                viewModel.filterTransactions("all");
            } else if (checkedId == R.id.btnFilterCredits) {
                viewModel.filterTransactions("credits");
            } else if (checkedId == R.id.btnFilterDebits) {
                viewModel.filterTransactions("debits");
            }
        });

        viewModel.getBalance().observe(getViewLifecycleOwner(), balance -> {
            tvBalance.setText(viewModel.getWalletBalance());
            tvDepositLocked.setText(viewModel.getDepositLockedDisplay());
        });

        viewModel.getTransactions().observe(getViewLifecycleOwner(), txns -> {
            if (txns == null || txns.isEmpty()) {
                emptyTransactions.setVisibility(View.VISIBLE);
                rvTransactions.setVisibility(View.GONE);
            } else {
                emptyTransactions.setVisibility(View.GONE);
                rvTransactions.setVisibility(View.VISIBLE);
                transactionAdapter.submitList(txns);
            }
        });

        viewModel.getPaymentOrder().observe(getViewLifecycleOwner(), order -> {
            if (order == null) {
                return;
            }
            viewModel.clearPendingOrder();
            startRazorpayCheckout(order);
        });

        viewModel.getError().observe(getViewLifecycleOwner(), error -> {
            if (error == null || error.isBlank()) {
                return;
            }
            Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            viewModel.clearError();
        });

        viewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message == null || message.isBlank()) {
                return;
            }
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            viewModel.clearMessage();
        });

        viewModel.loadBalance();
        viewModel.loadTransactions();
    }

    private void startRazorpayCheckout(PaymentOrderResponse order) {
        if (BuildConfig.RAZORPAY_KEY_ID == null
                || BuildConfig.RAZORPAY_KEY_ID.trim().isEmpty()
                || BuildConfig.RAZORPAY_KEY_ID.contains("your_key")) {
            Toast.makeText(requireContext(), "Razorpay key is not configured in the app.", Toast.LENGTH_SHORT).show();
            return;
        }

        Checkout checkout = new Checkout();
        checkout.setKeyID(BuildConfig.RAZORPAY_KEY_ID);

        try {
            JSONObject options = new JSONObject();
            options.put("name", "ShareRent");
            options.put("description", "Wallet top-up");
            options.put("order_id", order.orderId);
            options.put("currency", order.currency != null ? order.currency : "INR");
            options.put("amount", order.amountPaise > 0 ? order.amountPaise : Math.round(order.amount * 100));
            options.put("theme.color", "#10B981");

            JSONObject blocks = new JSONObject();
            blocks.put("utib", new JSONObject()
                    .put("name", "Pay with UPI")
                    .put("instruments", new JSONArray()
                            .put(new JSONObject().put("method", "upi"))));

            JSONObject display = new JSONObject();
            display.put("blocks", blocks);
            display.put("sequence", new JSONArray().put("block.utib").put("block.other"));

            JSONObject config = new JSONObject();
            config.put("display", display);
            options.put("config", config);

            checkout.open(requireActivity(), options);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Unable to open payment checkout.", Toast.LENGTH_SHORT).show();
        }
    }

    public void handlePaymentSuccess(String razorpayPaymentId, PaymentData paymentData) {
        if (paymentData == null
                || paymentData.getOrderId() == null
                || paymentData.getSignature() == null) {
            Toast.makeText(requireContext(), "Payment completed but verification data was missing.", Toast.LENGTH_SHORT).show();
            return;
        }
        viewModel.verifyPayment(paymentData.getOrderId(), razorpayPaymentId, paymentData.getSignature());
    }

    public void handlePaymentError(int code, String response, PaymentData paymentData) {
        Toast.makeText(requireContext(), "Payment failed. Please try again.", Toast.LENGTH_SHORT).show();
    }
}
