package com.sharerent.ui.wallet;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sharerent.data.model.PaymentOrderResponse;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class WalletViewModel extends ViewModel {

    private static final String TAG = "WalletViewModel";

    private final MutableLiveData<Double> balance = new MutableLiveData<>(0.0);
    private final MutableLiveData<Double> depositLocked = new MutableLiveData<>(0.0);
    private final MutableLiveData<List<TransactionAdapter.Transaction>> transactions = new MutableLiveData<>(
            new ArrayList<>());
    private final MutableLiveData<PaymentOrderResponse> paymentOrder = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<String> message = new MutableLiveData<>();

    private final List<TransactionAdapter.Transaction> allTransactions = new ArrayList<>();
    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    private String currentFilter = "all";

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
                        error.postValue("Unable to read wallet balance.");
                    }
                } else {
                    Log.w(TAG, "Balance API returned: " + response.code());
                    error.postValue("Unable to load wallet balance.");
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                loading.postValue(false);
                Log.w(TAG, "Balance API failed: " + t.getMessage());
                error.postValue("Network error while loading wallet balance.");
            }
        });
    }

    public void loadTransactions() {
        loading.setValue(true);
        api.getWalletHistory().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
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
        for (TransactionAdapter.Transaction transaction : allTransactions) {
            if ("all".equals(filter)) {
                filtered.add(transaction);
            } else if ("credits".equals(filter) && transaction.amount > 0) {
                filtered.add(transaction);
            } else if ("debits".equals(filter) && transaction.amount < 0) {
                filtered.add(transaction);
            }
        }
        transactions.setValue(filtered);
    }

    public void createTopUpOrder(double amount) {
        loading.setValue(true);
        error.setValue(null);

        Map<String, Object> body = new HashMap<>();
        body.put("amount", amount);
        api.createPaymentOrder(body).enqueue(new Callback<PaymentOrderResponse>() {
            @Override
            public void onResponse(Call<PaymentOrderResponse> call, Response<PaymentOrderResponse> response) {
                loading.postValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    paymentOrder.postValue(response.body());
                } else {
                    error.postValue(ApiClient.getErrorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<PaymentOrderResponse> call, Throwable t) {
                loading.postValue(false);
                error.postValue("Network error while starting payment.");
            }
        });
    }

    public void verifyPayment(String orderId, String paymentId, String signature) {
        loading.setValue(true);
        error.setValue(null);

        Map<String, String> body = new HashMap<>();
        body.put("razorpay_order_id", orderId);
        body.put("razorpay_payment_id", paymentId);
        body.put("razorpay_signature", signature);

        api.verifyPayment(body).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                loading.postValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    loadBalance();
                    loadTransactions();
                    Object serverMessage = response.body().get("message");
                    message.postValue(serverMessage != null ? serverMessage.toString() : "Wallet funded successfully.");
                } else {
                    error.postValue(ApiClient.getErrorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                loading.postValue(false);
                error.postValue("Network error while verifying payment.");
            }
        });
    }

    public void clearPendingOrder() {
        paymentOrder.setValue(null);
    }

    public void clearError() {
        error.setValue(null);
    }

    public void clearMessage() {
        message.setValue(null);
    }

    public String getWalletBalance() {
        Double bal = balance.getValue();
        return "Rs " + String.format("%.0f", bal != null ? bal : 0.0);
    }

    public String getDepositLockedDisplay() {
        Double locked = depositLocked.getValue();
        return "Rs " + String.format("%.0f", locked != null ? locked : 0.0);
    }

    public LiveData<List<TransactionAdapter.Transaction>> getTransactions() {
        return transactions;
    }

    public LiveData<PaymentOrderResponse> getPaymentOrder() {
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

    public LiveData<String> getMessage() {
        return message;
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
