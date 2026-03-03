package com.sharerent.ui.wallet;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.razorpay.Checkout;
import com.razorpay.PaymentResultListener;
import com.sharerent.BuildConfig;
import com.sharerent.R;

import org.json.JSONObject;

/**
 * WalletFragment — Full wallet with:
 * - Balance display with deposit lock
 * - Add Money (via Razorpay UPI)
 * - Withdraw earnings
 * - Transaction history with filter tabs
 */
public class WalletFragment extends Fragment implements PaymentResultListener {

    private WalletViewModel viewModel;
    private TransactionAdapter transactionAdapter;
    private TextView tvBalance, tvDepositLocked;
    private View emptyTransactions;
    private RecyclerView rvTransactions;

    @Override
    public void onResume() {
        super.onResume();
        if (getActivity() != null) {
            getActivity().getWindow().setFlags(
                    WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (getActivity() != null) {
            getActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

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

        // Pre-warm Razorpay SDK
        Checkout.preload(requireContext());

        tvBalance = view.findViewById(R.id.tvBalance);
        tvDepositLocked = view.findViewById(R.id.tvDepositLocked);
        emptyTransactions = view.findViewById(R.id.emptyTransactions);
        rvTransactions = view.findViewById(R.id.rvTransactions);

        // Transaction list
        transactionAdapter = new TransactionAdapter();
        rvTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvTransactions.setAdapter(transactionAdapter);

        // ── Action Buttons ──
        view.findViewById(R.id.btnAddMoney).setOnClickListener(v -> {
            startRazorpayCheckout(null, 500, null);
        });

        view.findViewById(R.id.btnWithdraw).setOnClickListener(v -> {
            Toast.makeText(requireContext(), "Enter UPI ID to withdraw earnings", Toast.LENGTH_SHORT).show();
        });

        view.findViewById(R.id.btnDepositLock).setOnClickListener(v -> {
            Toast.makeText(requireContext(), "Deposits are locked during active rentals", Toast.LENGTH_SHORT).show();
        });

        // ── Quick Add Chips ──
        view.findViewById(R.id.chipAdd100).setOnClickListener(v -> {
            viewModel.addMoney(100);
            Toast.makeText(requireContext(), "₹100 added!", Toast.LENGTH_SHORT).show();
        });
        view.findViewById(R.id.chipAdd250).setOnClickListener(v -> {
            viewModel.addMoney(250);
            Toast.makeText(requireContext(), "₹250 added!", Toast.LENGTH_SHORT).show();
        });
        view.findViewById(R.id.chipAdd500).setOnClickListener(v -> {
            viewModel.addMoney(500);
            Toast.makeText(requireContext(), "₹500 added!", Toast.LENGTH_SHORT).show();
        });

        // ── Filter Toggle ──
        MaterialButtonToggleGroup toggleFilter = view.findViewById(R.id.toggleFilter);
        toggleFilter.check(R.id.btnFilterAll);
        toggleFilter.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                if (checkedId == R.id.btnFilterAll)
                    viewModel.filterTransactions("all");
                else if (checkedId == R.id.btnFilterCredits)
                    viewModel.filterTransactions("credits");
                else if (checkedId == R.id.btnFilterDebits)
                    viewModel.filterTransactions("debits");
            }
        });

        // ── Observe Data ──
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

        viewModel.loadBalance();
        viewModel.loadTransactions();
    }

    private void startRazorpayCheckout(String bookingId, double amountRupees, String razorpayOrderId) {
        Checkout checkout = new Checkout();
        checkout.setKeyID(BuildConfig.RAZORPAY_KEY_ID);

        try {
            JSONObject options = new JSONObject();
            options.put("name", "RouteRent");
            options.put("description", "Add Money to Wallet");
            if (razorpayOrderId != null)
                options.put("order_id", razorpayOrderId);
            options.put("currency", "INR");
            options.put("amount", (int) (amountRupees * 100));
            options.put("theme.color", "#10B981");

            JSONObject config = new JSONObject();
            config.put("display", new JSONObject()
                    .put("blocks", new JSONObject()
                            .put("utib", new JSONObject()
                                    .put("name", "Pay with UPI")
                                    .put("instruments", new org.json.JSONArray()
                                            .put(new JSONObject().put("method", "upi")))))
                    .put("sequence", new org.json.JSONArray().put("block.utib").put("block.other")));
            options.put("config", config);

            checkout.open(requireActivity(), options);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Payment error. Please retry.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPaymentSuccess(String razorpayPaymentId) {
        viewModel.onPaymentSuccess(razorpayPaymentId);
        Toast.makeText(requireContext(), "Payment successful! ✓", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onPaymentError(int code, String response) {
        Toast.makeText(requireContext(), "Payment failed. Please try again.", Toast.LENGTH_SHORT).show();
    }
}
