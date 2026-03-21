package com.sharerent.ui.home;

import android.content.Context;
import android.util.Log;

import androidx.lifecycle.ViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeViewModel extends ViewModel {

    private static final String TAG = "HomeViewModel";
    private final MutableLiveData<List<NearbyItem>> nearbyItems = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);

    public void loadNearbyItems(Context ctx) {
        error.setValue(null);
        loading.setValue(true);
        if (!NetworkMonitor.getInstance(ctx).isCurrentlyConnected()) {
            loading.setValue(false);
            showEmpty("You're offline. Reconnect and retry to load trending listings.");
            return;
        }

        // Try real API first — use getItemsPaged for Spring Page response support
        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.getItemsPaged(null, 0, 20).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                loading.setValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        Object content = response.body().get("content");
                        Gson gson = new Gson();
                        String json = gson.toJson(content);
                        Type listType = new TypeToken<List<Item>>() {
                        }.getType();
                        List<Item> itemList = gson.fromJson(json, listType);

                        if (itemList != null && !itemList.isEmpty()) {
                            List<NearbyItem> items = new ArrayList<>();
                            for (Item item : itemList) {
                                items.add(new NearbyItem(item));
                            }
                            nearbyItems.setValue(items);
                        } else {
                            showEmpty(null);
                        }
                    } catch (Exception e) {
                        showEmpty("Data parsing error");
                    }
                } else {
                    showEmpty(ApiClient.getErrorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                Log.w(TAG, "API call failed: " + t.getMessage());
                loading.setValue(false);
                showEmpty(NetworkErrorUtil.toUserMessage(t));
            }
        });
    }

    private void showEmpty(String reason) {
        nearbyItems.postValue(new ArrayList<>());
        if (reason != null) {
            error.postValue(reason);
        }
    }

    public LiveData<List<NearbyItem>> getNearbyItems() {
        return nearbyItems;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<String> getError() {
        return error;
    }
}
