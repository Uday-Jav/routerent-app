package com.sharerent.ui.home;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sharerent.data.model.Item;
import com.sharerent.data.repository.ListingRepository;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public class AddItemViewModel extends ViewModel {

    private final ListingRepository repository = new ListingRepository();
    private final MutableLiveData<Item> item = new MutableLiveData<>();
    private final MutableLiveData<SubmitState> submitState = new MutableLiveData<>(SubmitState.idle());
    private final MutableLiveData<String> error = new MutableLiveData<>();

    public LiveData<Item> getItem() {
        return item;
    }

    public LiveData<SubmitState> getSubmitState() {
        return submitState;
    }

    public LiveData<String> getError() {
        return error;
    }

    public void loadItem(String itemId) {
        repository.getItem(itemId, new ListingRepository.ResultCallback<>() {
            @Override
            public void onSuccess(Item data) {
                item.setValue(data);
            }

            @Override
            public void onError(String message) {
                error.setValue(message);
            }
        });
    }

    public void submitListing(
            String itemId,
            Map<String, Object> request,
            RequestBody multipartJson,
            List<MultipartBody.Part> photos) {
        submitState.setValue(SubmitState.submitting());
        repository.submitListing(itemId, request, multipartJson, photos, new ListingRepository.ResultCallback<>() {
            @Override
            public void onSuccess(Item data) {
                submitState.setValue(SubmitState.success(data));
            }

            @Override
            public void onError(String message) {
                submitState.setValue(SubmitState.error(message));
            }
        });
    }

    public static final class SubmitState {
        public final boolean submitting;
        public final Item item;
        public final String error;

        private SubmitState(boolean submitting, Item item, String error) {
            this.submitting = submitting;
            this.item = item;
            this.error = error;
        }

        public static SubmitState idle() {
            return new SubmitState(false, null, null);
        }

        public static SubmitState submitting() {
            return new SubmitState(true, null, null);
        }

        public static SubmitState success(Item item) {
            return new SubmitState(false, item, null);
        }

        public static SubmitState error(String error) {
            return new SubmitState(false, null, error);
        }
    }
}
