package com.sharerent.ui.notifications;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.sharerent.data.model.Notification;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NotificationsViewModel extends ViewModel {

    private final MutableLiveData<List<Notification>> notifications = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();

    public LiveData<List<Notification>> getNotifications() {
        return notifications;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<String> getError() {
        return error;
    }

    public void fetchNotifications() {
        loading.setValue(true);
        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.getMyNotifications(0, 50).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                loading.setValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        Object content = response.body().get("content");
                        Gson gson = new Gson();
                        String json = gson.toJson(content);
                        Type listType = new TypeToken<List<Notification>>() {
                        }.getType();
                        List<Notification> list = gson.fromJson(json, listType);
                        notifications.setValue(list);
                    } catch (Exception e) {
                        error.setValue("Error parsing notifications");
                    }
                } else {
                    error.setValue("Failed to load notifications");
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                loading.setValue(false);
                error.setValue("Network error: " + t.getMessage());
            }
        });
    }

    public void markAsRead(String notificationId) {
        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.markNotificationRead(notificationId).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                // Success, update local list if needed
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
            }
        });
    }

    public void deleteNotification(String notificationId) {
        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.deleteNotification(notificationId).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (response.isSuccessful()) {
                    List<Notification> currentList = notifications.getValue();
                    if (currentList != null) {
                        java.util.List<Notification> updatedList = new java.util.ArrayList<>(currentList);
                        updatedList.removeIf(n -> n.id.equals(notificationId));
                        notifications.setValue(updatedList);
                    }
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                // handle failure softly
            }
        });
    }
}
