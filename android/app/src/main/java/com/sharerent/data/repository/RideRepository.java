package com.sharerent.data.repository;

import com.sharerent.data.model.RideClusterResponse;
import com.sharerent.data.model.Trip;
import com.sharerent.data.model.TripBookingResponse;
import com.sharerent.data.model.TripRequestPayload;
import com.sharerent.data.model.TripRequestResponse;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.NetworkErrorUtil;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RideRepository {

    public interface ResultCallback<T> {
        void onSuccess(T data);

        void onError(String message);
    }

    private final ShareRentApi api;

    public RideRepository() {
        this(ApiClient.createService(ShareRentApi.class));
    }

    RideRepository(ShareRentApi api) {
        this.api = api;
    }

    public void createTrip(Map<String, Object> request, ResultCallback<Trip> callback) {
        enqueue(api.createTrip(request), "Failed to create trip", callback);
    }

    public void searchTrips(
            double originLat,
            double originLng,
            double destLat,
            double destLng,
            String after,
            ResultCallback<List<Trip>> callback) {
        enqueue(api.searchTrips(originLat, originLng, destLat, destLng, after), "Could not load trips", callback);
    }

    public void requestRide(String tripId, Map<String, Object> body, ResultCallback<TripBookingResponse> callback) {
        enqueue(api.requestRide(tripId, body), "Unable to request this ride", callback);
    }

    public void acceptRide(String bookingId, ResultCallback<TripBookingResponse> callback) {
        enqueue(api.acceptRide(bookingId), "Unable to accept this ride request", callback);
    }

    public void rejectRide(String bookingId, Map<String, String> body, ResultCallback<TripBookingResponse> callback) {
        enqueue(api.rejectRide(bookingId, body), "Unable to reject this ride request", callback);
    }

    public void getMyRideBookings(ResultCallback<List<TripBookingResponse>> callback) {
        enqueue(api.getMyRideBookings(), "Unable to load ride requests", callback);
    }

    public void getDriverRideBookings(ResultCallback<List<TripBookingResponse>> callback) {
        enqueue(api.getDriverRideBookings(), "Unable to load driver ride requests", callback);
    }

    public void createTripRequest(TripRequestPayload request, ResultCallback<TripRequestResponse> callback) {
        enqueue(api.createTripRequest(request), "Unable to create shared ride request", callback);
    }

    public void getMyTripRequests(ResultCallback<List<TripRequestResponse>> callback) {
        enqueue(api.getMyTripRequests(), "Unable to load shared ride requests", callback);
    }

    public void getMyRideClusters(ResultCallback<List<RideClusterResponse>> callback) {
        enqueue(api.getMyRideClusters(), "Unable to load ride groups", callback);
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
