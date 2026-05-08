package com.sharerent.data.repository;

import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.NetworkErrorUtil;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ListingRepository {

    public interface ResultCallback<T> {
        void onSuccess(T data);

        void onError(String message);
    }

    private final ShareRentApi api;

    public ListingRepository() {
        this(ApiClient.createService(ShareRentApi.class));
    }

    ListingRepository(ShareRentApi api) {
        this.api = api;
    }

    public void getItem(String itemId, ResultCallback<Item> callback) {
        enqueue(api.getItem(itemId), "Unable to load this listing.", callback);
    }

    public void submitListing(
            String itemId,
            Map<String, Object> request,
            RequestBody multipartJson,
            List<MultipartBody.Part> photos,
            ResultCallback<Item> callback) {
        boolean editing = itemId != null && !itemId.trim().isEmpty();
        boolean hasPhotos = photos != null && !photos.isEmpty();

        Call<Item> call;
        if (editing && hasPhotos) {
            call = api.updateItemWithPhotos(itemId, multipartJson, photos);
        } else if (editing) {
            call = api.updateItem(itemId, request);
        } else if (hasPhotos) {
            call = api.createItemWithPhotos(multipartJson, photos);
        } else {
            call = api.createItemSimple(request);
        }
        enqueue(call, editing ? "Unable to update listing." : "Unable to create listing.", callback);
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
                callback.onError("Unknown error occurred".equals(backendMessage) ? fallback : backendMessage);
            }

            @Override
            public void onFailure(Call<T> call, Throwable t) {
                if (call.isCanceled()) {
                    return;
                }
                callback.onError(NetworkErrorUtil.toUserMessage(t));
            }
        });
    }
}
