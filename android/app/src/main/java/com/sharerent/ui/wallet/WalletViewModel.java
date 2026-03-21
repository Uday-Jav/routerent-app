package com.sharerent.ui.wallet;

import android.util.Log;

import androidx.lifecycle.ViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class WalletViewModel extends ViewModel {

    private static final String TAG = "WalletViewModel";

    public static class PaymentOrder {
        public String bookingId;
        public String id;
        public double amount;
        public String currency;
        public String razorpayOrderId;
    }

    private final MutableLiveData<Double> balance = new MutableLiveData<>(0.0);
    private final MutableLiveData<Double> depositLocked = new MutableLiveData<>(0.0);
    private final MutableLiveData<List<TransactionAdapter.Transaction>> transactions = new MutableLiveData<>(
            new ArrayList<>());
    private final MutableLiveData<PaymentOrder> paymentOrder = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private String currentFilter = "all";

    private final List<TransactionAdapter.Transaction> allTransactions = new ArrayList<>();
    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    /**
     * Load wallet balance from backend API.
     */
    public void loadBalance() {
        loading.setValue(true);
        api.getWalletBalance().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                loading.postValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        Map<String, Object> body = response.body();
                        Object bal = body.get("available") != null ? body.get("available") : body.get("balance");
                        Object locked = body.get("locked") != null ? body.get("locked") : body.get("depositLocked");
                        if (bal != null) {
                            balance.postValue(((Number) bal).doubleValue());
                        }
                        if (locked != null) {
                            depositLocked.postValue(((Number) locked).doubleValue());
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to parse balance", e);
                    }
                } else {
                    Log.w(TAG, "Balance API returned: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                loading.postValue(false);
                Log.w(TAG, "Balance API failed: " + t.getMessage());
            }
        });
    }

    /**
     * Load transaction history from backend API.
     */
    public void loadTransactions() {
        loading.setValue(true);
        api.getWalletHistory().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call,
                    Response<Map<String, Object>> response) {
                loading.postValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    allTransactions.clear();
                    Object contentObj = response.body().get("content");
                    List<Map<String, Object>> rows = contentObj instanceof List
                            ? (List<Map<String, Object>>) contentObj
                            : Collections.emptyList();

                    for (Map<String, Object> item : rows) {
                        String desc = String.valueOf(item.getOrDefault("description", "Transaction"));
                        String time = String.valueOf(item.getOrDefault("createdAt",
                                item.getOrDefault("timestamp", "")));
                        double amount = 0;
                        Object amtObj = item.get("amount");
                        if (amtObj != null) {
                            amount = ((Number) amtObj).doubleValue();
                        }
                        String type = String.valueOf(item.getOrDefault("type", "ADD_MONEY"));
                        if (isDebitType(type)) {
                            amount = -Math.abs(amount);
                        } else {
                            amount = Math.abs(amount);
                        }
                        allTransactions.add(new TransactionAdapter.Transaction(desc, time, amount, type));
                    }
                    filterTransactions(currentFilter);
                } else {
                    // Show empty if API returns error
                    allTransactions.clear();
                    transactions.postValue(new ArrayList<>());
                    Log.w(TAG, "History API returned: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                loading.postValue(false);
                allTransactions.clear();
                transactions.postValue(new ArrayList<>());
                Log.w(TAG, "History API failed: " + t.getMessage());
            }
        });
    }

    public void filterTransactions(String filter) {
        currentFilter = filter;
        List<TransactionAdapter.Transaction> filtered = new ArrayList<>();
        for (TransactionAdapter.Transaction t : allTransactions) {
            if ("all".equals(filter)) {
                filtered.add(t);
            } else if ("credits".equals(filter) && t.amount > 0) {
                filtered.add(t);
            } else if ("debits".equals(filter) && t.amount < 0) {
                filtered.add(t);
            }
        }
        transactions.setValue(filtered);
    }

    public void addMoney(double amount) {
        loading.setValue(true);
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("amount", amount);
        api.addMoney(body).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                loading.postValue(false);
                if (response.isSuccessful()) {
                    // Reload balance and transactions from server
                    loadBalance();
                    loadTransactions();
                } else {
                    error.postValue("Failed to add money");
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                loading.postValue(false);
                error.postValue("Network error: " + t.getMessage());
            }
        });
    }

    public String getWalletBalance() {
        Double bal = balance.getValue();
        return "₹" + String.format("%.0f", bal != null ? bal : 0.0);
    }

    public String getDepositLockedDisplay() {
        Double locked = depositLocked.getValue();
        return "₹" + String.format("%.0f", locked != null ? locked : 0.0);
    }

    public LiveData<List<TransactionAdapter.Transaction>> getTransactions() {
        return transactions;
    }

    public LiveData<PaymentOrder> getPaymentOrder() {
        return paymentOrder;
    }

    public LiveData<Double> getBalance() {
        return balance;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<String> getError() {
        return error;
    }

    public void onPaymentSuccess(String id) {
        // Reload from server after payment
        loadBalance();
        loadTransactions();
    }

    private boolean isDebitType(String type) {
        if (type == null) {
            return false;
        }
        switch (type) {
            case "WITHDRAWAL":
            case "DEPOSIT_LOCK":
            case "RENTAL_PAYMENT":
            case "DISPUTE_FREEZE":
                return true;
            default:
                return false;
        }
    }
}
