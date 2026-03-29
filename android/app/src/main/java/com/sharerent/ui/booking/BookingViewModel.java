package com.sharerent.ui.booking;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.sharerent.data.model.BookingModel;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BookingViewModel extends ViewModel {

    private enum BookingModelTab {
        MY,
        OWNER
    }

    private final MutableLiveData<List<BookingModel>> BookingModels = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<String> message = new MutableLiveData<>();
    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    private BookingModelTab activeTab = BookingModelTab.MY;

    public void loadMyBookings() {
        activeTab = BookingModelTab.MY;
        fetchBookings(api.getMyBookings(), "Unable to load your bookings.");
    }

    public void loadOwnerBookings() {
        activeTab = BookingModelTab.OWNER;
        fetchBookings(api.getOwnerBookings(), "Unable to load owner bookings.");
    }

    public void approveBooking(String id) {
        performBookingAction(
                api.approveBooking(id),
                "Booking approved. Waiting for renter payment.",
                "Unable to approve booking.");
    }

    public void rejectBooking(String id, String reason) {
        Map<String, String> body = new HashMap<>();
        body.put("reason", reason);
        performBookingAction(
                api.rejectBooking(id, body),
                "Booking request rejected.",
                "Unable to reject booking.");
    }

    public void verifyPickup(String id, String otp) {
        Map<String, String> body = new HashMap<>();
        body.put("otp", otp);
        performBookingAction(
                api.verifyPickup(id, body),
                "Pickup verified successfully.",
                "Unable to verify pickup. Check the OTP and try again.");
    }

    public void completeBooking(String id) {
        performBookingAction(
                api.completeBooking(id),
                "Booking marked as completed.",
                "Unable to complete booking.");
    }

    public void claimDeposit(String id, String reason) {
        Map<String, String> body = new HashMap<>();
        body.put("reason", reason);
        performBookingAction(
                api.claimDeposit(id, body),
                "Deposit claim submitted.",
                "Unable to claim deposit.");
    }

    public void clearError() {
        error.setValue(null);
    }

    public void clearMessage() {
        message.setValue(null);
    }

    public LiveData<List<BookingModel>> getBookings() {
        return BookingModels;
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

    private void fetchBookings(Call<List<BookingModel>> call, String fallbackError) {
        loading.setValue(true);
        error.setValue(null);

        call.enqueue(new Callback<List<BookingModel>>() {
            @Override
            public void onResponse(Call<List<BookingModel>> call, Response<List<BookingModel>> response) {
                loading.setValue(false);
                if (response.isSuccessful()) {
                    BookingModels.setValue(response.body());
                } else {
                    error.setValue(resolveError(response, fallbackError));
                }
            }

            @Override
            public void onFailure(Call<List<BookingModel>> call, Throwable t) {
                loading.setValue(false);
                error.setValue("Network error: " + safeMessage(t, fallbackError));
            }
        });
    }

    private void performBookingAction(Call<BookingModel> call, String successMessage, String fallbackError) {
        loading.setValue(true);
        error.setValue(null);

        call.enqueue(new Callback<BookingModel>() {
            @Override
            public void onResponse(Call<BookingModel> call, Response<BookingModel> response) {
                loading.setValue(false);
                if (response.isSuccessful()) {
                    message.setValue(successMessage);
                    refreshActiveTab();
                } else {
                    error.setValue(resolveError(response, fallbackError));
                }
            }

            @Override
            public void onFailure(Call<BookingModel> call, Throwable t) {
                loading.setValue(false);
                error.setValue("Network error: " + safeMessage(t, fallbackError));
            }
        });
    }

    private void refreshActiveTab() {
        if (activeTab == BookingModelTab.OWNER) {
            loadOwnerBookings();
        } else {
            loadMyBookings();
        }
    }

    private String resolveError(Response<?> response, String fallback) {
        String apiError = ApiClient.getErrorMessage(response);
        if (apiError == null || apiError.isBlank()) {
            return fallback;
        }
        return apiError;
    }

    private String safeMessage(Throwable throwable, String fallback) {
        if (throwable == null || throwable.getMessage() == null || throwable.getMessage().isBlank()) {
            return fallback;
        }
        return throwable.getMessage();
    }
}
