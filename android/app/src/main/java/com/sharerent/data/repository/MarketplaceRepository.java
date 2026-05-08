package com.sharerent.data.repository;

import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.ui.home.MarketplaceItem;
import com.sharerent.util.NetworkErrorUtil;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MarketplaceRepository {

    public interface ResultCallback<T> {
        void onSuccess(T data);

        void onError(String message, boolean offline);
    }

    private final ShareRentApi api;

    public MarketplaceRepository() {
        this(ApiClient.createService(ShareRentApi.class));
    }

    MarketplaceRepository(ShareRentApi api) {
        this.api = api;
    }

    public Call<Map<String, Object>> getItemsPaged(
            String category,
            int page,
            int size,
            ResultCallback<Map<String, Object>> callback) {
        Call<Map<String, Object>> call = api.getItemsPaged(category, page, size);
        enqueue(call, "We couldn't load the marketplace right now.", callback);
        return call;
    }

    public Call<List<MarketplaceItem>> searchMarketplaceItems(
            String query,
            int limit,
            ResultCallback<List<MarketplaceItem>> callback) {
        Call<List<MarketplaceItem>> call = api.searchMarketplaceItems(query, limit);
        enqueue(call, "We couldn't load this search right now.", callback);
        return call;
    }

    private <T> void enqueue(Call<T> call, String fallback, ResultCallback<T> callback) {
        call.enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<T> call, Response<T> response) {
                if (call.isCanceled()) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                    return;
                }
                String backendMessage = ApiClient.getErrorMessage(response);
                callback.onError(
                        "Unknown error occurred".equals(backendMessage) ? fallback : backendMessage,
                        false);
            }

            @Override
            public void onFailure(Call<T> call, Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(NetworkErrorUtil.toUserMessage(t), NetworkErrorUtil.isOffline(t));
            }
        });
    }
}
