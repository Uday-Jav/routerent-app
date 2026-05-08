package com.sharerent.ui.routeshare;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.android.gms.maps.model.LatLng;
import com.google.gson.JsonObject;
import com.sharerent.data.model.RideClusterResponse;
import com.sharerent.data.model.Trip;
import com.sharerent.data.model.TripBookingResponse;
import com.sharerent.data.model.TripRequestPayload;
import com.sharerent.data.model.TripRequestResponse;
import com.sharerent.data.remote.OsrmApiClient;
import com.sharerent.data.repository.RideRepository;
import com.sharerent.util.PolylineDecoder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RouteShareViewModel extends ViewModel {

    private final RideRepository repository = new RideRepository();
    private final MutableLiveData<List<Trip>> trips = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<TripBookingResponse>> passengerBookings =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<TripBookingResponse>> driverBookings =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<TripRequestResponse>> tripRequests =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<RideClusterResponse>> rideClusters =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<LatLng>> routePolyline = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<String> userMessage = new MutableLiveData<>();

    public void createTrip(Map<String, Object> request) {
        loading.setValue(true);
        repository.createTrip(request, new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(Trip data) {
                loading.setValue(false);
                userMessage.setValue("Route offered successfully!");
                searchTrips(0, 0, 0, 0);
            }

            @Override
            public void onError(String message) {
                loading.setValue(false);
                error.setValue(message);
            }
        });
    }

    public void searchTrips(double originLat, double originLng, double destLat, double destLng) {
        loading.setValue(true);
        error.setValue(null);
        repository.searchTrips(originLat, originLng, destLat, destLng, null, new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(List<Trip> data) {
                loading.setValue(false);
                trips.setValue(data != null ? data : new ArrayList<>());
            }

            @Override
            public void onError(String message) {
                loading.setValue(false);
                trips.setValue(new ArrayList<>());
                error.setValue(message);
            }
        });
    }

    public void requestRide(String tripId, int seatsRequested, String notes) {
        if (tripId == null || tripId.trim().isEmpty()) {
            error.setValue("Trip is not ready yet.");
            return;
        }
        loading.setValue(true);
        Map<String, Object> body = new HashMap<>();
        body.put("seatsRequested", Math.max(1, seatsRequested));
        body.put("notes", notes == null ? "" : notes.trim());
        repository.requestRide(tripId, body, new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(TripBookingResponse data) {
                loading.setValue(false);
                userMessage.setValue("Ride request sent. The driver can accept or reject it.");
                loadRideActivity();
            }

            @Override
            public void onError(String message) {
                loading.setValue(false);
                error.setValue(message);
            }
        });
    }

    public void acceptRide(String bookingId) {
        repository.acceptRide(bookingId, bookingActionCallback("Ride request accepted."));
    }

    public void rejectRide(String bookingId, String reason) {
        Map<String, String> body = new HashMap<>();
        body.put("reason", reason == null ? "" : reason);
        repository.rejectRide(bookingId, body, bookingActionCallback("Ride request rejected."));
    }

    public void createTripRequest(TripRequestPayload request) {
        loading.setValue(true);
        repository.createTripRequest(request, new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(TripRequestResponse data) {
                loading.setValue(false);
                userMessage.setValue("Shared ride request created. Matching groups will update as students join.");
                loadRideActivity();
            }

            @Override
            public void onError(String message) {
                loading.setValue(false);
                error.setValue(message);
            }
        });
    }

    public void loadRideActivity() {
        repository.getMyRideBookings(new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(List<TripBookingResponse> data) {
                passengerBookings.setValue(data != null ? data : Collections.emptyList());
            }

            @Override
            public void onError(String message) {
                error.setValue(message);
            }
        });
        repository.getDriverRideBookings(new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(List<TripBookingResponse> data) {
                driverBookings.setValue(data != null ? data : Collections.emptyList());
            }

            @Override
            public void onError(String message) {
                // Driver-side requests are optional on this screen.
            }
        });
        repository.getMyTripRequests(new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(List<TripRequestResponse> data) {
                tripRequests.setValue(data != null ? data : Collections.emptyList());
            }

            @Override
            public void onError(String message) {
                // Keep route search usable even when clustering state cannot load.
            }
        });
        repository.getMyRideClusters(new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(List<RideClusterResponse> data) {
                rideClusters.setValue(data != null ? data : Collections.emptyList());
            }

            @Override
            public void onError(String message) {
                // Cluster updates are non-blocking.
            }
        });
    }

    private RideRepository.ResultCallback<TripBookingResponse> bookingActionCallback(String successMessage) {
        return new RideRepository.ResultCallback<>() {
            @Override
            public void onSuccess(TripBookingResponse data) {
                userMessage.setValue(successMessage);
                loadRideActivity();
            }

            @Override
            public void onError(String message) {
                error.setValue(message);
            }
        };
    }

    public void fetchRoute(double originLat, double originLng, double destLat, double destLng) {
        String coordinates = originLng + "," + originLat + ";" + destLng + "," + destLat;

        OsrmApiClient.getApi()
                .getDirections(coordinates, "full", "polyline")
                .enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            try {
                                String points = response.body().getAsJsonArray("routes")
                                        .get(0).getAsJsonObject()
                                        .get("geometry").getAsString();
                                routePolyline.setValue(PolylineDecoder.decodePoly(points));
                            } catch (Exception e) {
                                error.setValue("Could not parse route: " + e.getMessage());
                            }
                        } else {
                            error.setValue("Failed to fetch route preview");
                        }
                    }

                    @Override
                    public void onFailure(Call<JsonObject> call, Throwable t) {
                        error.setValue("Failed to fetch route preview: " + t.getMessage());
                    }
                });
    }

    public LiveData<List<LatLng>> getRoutePolyline() {
        return routePolyline;
    }

    public LiveData<List<Trip>> getTrips() {
        return trips;
    }

    public LiveData<List<TripBookingResponse>> getPassengerBookings() {
        return passengerBookings;
    }

    public LiveData<List<TripBookingResponse>> getDriverBookings() {
        return driverBookings;
    }

    public LiveData<List<TripRequestResponse>> getTripRequests() {
        return tripRequests;
    }

    public LiveData<List<RideClusterResponse>> getRideClusters() {
        return rideClusters;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<String> getError() {
        return error;
    }

    public LiveData<String> getUserMessage() {
        return userMessage;
    }
}
