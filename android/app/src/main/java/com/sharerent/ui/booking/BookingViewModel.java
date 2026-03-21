package com.sharerent.ui.booking;

import androidx.lifecycle.ViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

import com.sharerent.data.model.Booking;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BookingViewModel extends ViewModel {
    private final MutableLiveData<List<Booking>> bookings = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final ShareRentApi api = ApiClient.createService(ShareRentApi.class);

    public void loadMyBookings() {
        loading.setValue(true);
        api.getMyBookings().enqueue(new Callback<List<Booking>>() {
            @Override
            public void onResponse(Call<List<Booking>> call, Response<List<Booking>> response) {
                loading.setValue(false);
                if (response.isSuccessful())
                    bookings.setValue(response.body());
                else
                    error.setValue(ApiClient.getErrorMessage(response));
            }

            @Override
            public void onFailure(Call<List<Booking>> call, Throwable t) {
                loading.setValue(false);
                error.setValue("Network error: " + t.getMessage());
            }
        });
    }

    public void loadOwnerBookings() {
        loading.setValue(true);
        api.getOwnerBookings().enqueue(new Callback<List<Booking>>() {
            @Override
            public void onResponse(Call<List<Booking>> call, Response<List<Booking>> response) {
                loading.setValue(false);
                if (response.isSuccessful())
                    bookings.setValue(response.body());
                else
                    error.setValue(ApiClient.getErrorMessage(response));
            }

            @Override
            public void onFailure(Call<List<Booking>> call, Throwable t) {
                loading.setValue(false);
                error.setValue("Network error: " + t.getMessage());
            }
        });
    }

    public void approveBooking(String id) {
        api.approveBooking(id).enqueue(new Callback<Booking>() {
            @Override
            public void onResponse(Call<Booking> call, Response<Booking> response) {
                loadOwnerBookings(); // Refresh
            }

            @Override
            public void onFailure(Call<Booking> call, Throwable t) {
            }
        });
    }

    public void rejectBooking(String id, String reason) {
        Map<String, String> body = new HashMap<>();
        body.put("reason", reason);
        api.rejectBooking(id, body).enqueue(new Callback<Booking>() {
            @Override
            public void onResponse(Call<Booking> call, Response<Booking> response) {
                loadOwnerBookings(); // Refresh
            }

            @Override
            public void onFailure(Call<Booking> call, Throwable t) {
            }
        });
    }

    public void verifyPickup(String id, String otp) {
        Map<String, String> body = new HashMap<>();
        body.put("otp", otp);
        api.verifyPickup(id, body).enqueue(new Callback<Booking>() {
            @Override
            public void onResponse(Call<Booking> call, Response<Booking> response) {
                if (response.isSuccessful())
                    loadOwnerBookings();
                else
                    error.setValue("Invalid OTP");
            }

            @Override
            public void onFailure(Call<Booking> call, Throwable t) {
            }
        });
    }

    public void completeBooking(String id) {
        api.completeBooking(id).enqueue(new Callback<Booking>() {
            @Override
            public void onResponse(Call<Booking> call, Response<Booking> response) {
                loadOwnerBookings();
            }

            @Override
            public void onFailure(Call<Booking> call, Throwable t) {
            }
        });
    }

    public void claimDeposit(String id, String reason) {
        Map<String, String> body = new HashMap<>();
        body.put("reason", reason);
        api.claimDeposit(id, body).enqueue(new Callback<Booking>() {
            @Override
            public void onResponse(Call<Booking> call, Response<Booking> response) {
                loadOwnerBookings();
            }

            @Override
            public void onFailure(Call<Booking> call, Throwable t) {
            }
        });
    }

    public LiveData<List<Booking>> getBookings() {
        return bookings;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<String> getError() {
        return error;
    }
}
