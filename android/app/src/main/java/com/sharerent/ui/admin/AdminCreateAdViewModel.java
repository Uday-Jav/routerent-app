package com.sharerent.ui.admin;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sharerent.data.model.AdTemplate;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminCreateAdViewModel extends ViewModel {

    private final MutableLiveData<String> title = new MutableLiveData<>("");
    private final MutableLiveData<String> subtitle = new MutableLiveData<>("");
    private final MutableLiveData<String> ctaText = new MutableLiveData<>("");
    private final MutableLiveData<String> targetUrl = new MutableLiveData<>("");
    private final MutableLiveData<String> imageUrl = new MutableLiveData<>("");
    private final MutableLiveData<String> backgroundColor = new MutableLiveData<>("#0EA5E9");
    private final MutableLiveData<Integer> priority = new MutableLiveData<>(50);
    
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> success = new MutableLiveData<>(false);

    private final ShareRentApi api;

    public AdminCreateAdViewModel() {
        this.api = ApiClient.createService(ShareRentApi.class);
    }

    public LiveData<String> getTitle() { return title; }
    public void setTitle(String val) { title.setValue(val); }

    public LiveData<String> getSubtitle() { return subtitle; }
    public void setSubtitle(String val) { subtitle.setValue(val); }

    public LiveData<String> getCtaText() { return ctaText; }
    public void setCtaText(String val) { ctaText.setValue(val); }

    public LiveData<String> getTargetUrl() { return targetUrl; }
    public void setTargetUrl(String val) { targetUrl.setValue(val); }

    public LiveData<String> getImageUrl() { return imageUrl; }
    public void setImageUrl(String val) { imageUrl.setValue(val); }

    public LiveData<String> getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String val) { backgroundColor.setValue(val); }

    public LiveData<Integer> getPriority() { return priority; }
    public void setPriority(Integer val) { priority.setValue(val); }

    public LiveData<Boolean> getIsLoading() { return isLoading; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
    public LiveData<Boolean> getSuccess() { return success; }

    public void saveAd() {
        if (title.getValue() == null || title.getValue().isEmpty()) {
            errorMessage.setValue("Title is required");
            return;
        }

        isLoading.setValue(true);
        Map<String, Object> body = new HashMap<>();
        body.put("title", title.getValue());
        body.put("subtitle", subtitle.getValue());
        body.put("ctaText", ctaText.getValue());
        body.put("targetUrl", targetUrl.getValue());
        body.put("imageUrl", imageUrl.getValue());
        body.put("backgroundColor", backgroundColor.getValue());
        body.put("priority", priority.getValue());
        body.put("active", true);

        api.createAdminAd(body).enqueue(new Callback<AdTemplate>() {
            @Override
            public void onResponse(Call<AdTemplate> call, Response<AdTemplate> response) {
                isLoading.setValue(false);
                if (response.isSuccessful()) {
                    success.setValue(true);
                } else {
                    errorMessage.setValue("Failed to save ad: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<AdTemplate> call, Throwable t) {
                isLoading.setValue(false);
                errorMessage.setValue("Network error: " + t.getMessage());
            }
        });
    }
}
