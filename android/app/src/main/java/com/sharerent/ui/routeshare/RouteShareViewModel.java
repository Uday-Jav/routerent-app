package com.sharerent.ui.routeshare;

import androidx.lifecycle.ViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;

public class RouteShareViewModel extends ViewModel {
    private final MutableLiveData<java.util.List<com.sharerent.data.model.Trip>> trips = new MutableLiveData<>();
    private final MutableLiveData<java.util.List<com.google.android.gms.maps.model.LatLng>> routePolyline = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>();
    private final MutableLiveData<String> error = new MutableLiveData<>();

    public void createTrip(java.util.Map<String, Object> request) {
        loading.setValue(true);
        com.sharerent.data.remote.ApiClient.createService(com.sharerent.data.remote.ShareRentApi.class)
                .createTrip(request)
                .enqueue(new retrofit2.Callback<com.sharerent.data.model.Trip>() {
                    @Override
                    public void onResponse(retrofit2.Call<com.sharerent.data.model.Trip> call,
                            retrofit2.Response<com.sharerent.data.model.Trip> response) {
                        loading.setValue(false);
                        if (response.isSuccessful() && response.body() != null) {
                            error.setValue("Route offered successfully!");
                        } else {
                            String msg = "Failed to create trip";
                            try {
                                if (response.errorBody() != null) {
                                    msg += ": " + response.errorBody().string();
                                }
                            } catch (Exception ignored) {
                            }
                            error.setValue(msg);
                        }
                    }

                    @Override
                    public void onFailure(retrofit2.Call<com.sharerent.data.model.Trip> call, Throwable t) {
                        loading.setValue(false);
                        error.setValue("Network error: " + t.getMessage());
                    }
                });
    }

    public void searchTrips(double originLat, double originLng, double destLat, double destLng) {
        loading.setValue(true);
        error.setValue(null); // Clear previous errors
        com.sharerent.data.remote.ApiClient.createService(com.sharerent.data.remote.ShareRentApi.class)
                .searchTrips(originLat, originLng, destLat, destLng, null)
                .enqueue(new retrofit2.Callback<java.util.List<com.sharerent.data.model.Trip>>() {
                    @Override
                    public void onResponse(retrofit2.Call<java.util.List<com.sharerent.data.model.Trip>> call,
                            retrofit2.Response<java.util.List<com.sharerent.data.model.Trip>> response) {
                        loading.setValue(false);
                        if (response.isSuccessful() && response.body() != null) {
                            trips.setValue(response.body());
                        } else {
                            trips.setValue(new ArrayList<>());
                            String msg = "Could not load trips";
                            try {
                                if (response.errorBody() != null) {
                                    msg = response.errorBody().string();
                                } else {
                                    msg = msg + " (HTTP " + response.code() + ")";
                                }
                            } catch (Exception ignored) {
                            }
                            error.setValue(msg);
                        }
                    }

                    @Override
                    public void onFailure(retrofit2.Call<java.util.List<com.sharerent.data.model.Trip>> call,
                            Throwable t) {
                        loading.setValue(false);
                        trips.setValue(new ArrayList<>()); // Clear stale data
                        error.setValue("Could not load trips: " + t.getMessage());
                    }
                });
    }

    public void fetchRoute(double originLat, double originLng, double destLat, double destLng) {
        String coordinates = originLng + "," + originLat + ";" + destLng + "," + destLat;

        com.sharerent.data.remote.OsrmApiClient.getApi()
                .getDirections(coordinates, "full", "polyline")
                .enqueue(new retrofit2.Callback<com.google.gson.JsonObject>() {
                    @Override
                    public void onResponse(retrofit2.Call<com.google.gson.JsonObject> call,
                            retrofit2.Response<com.google.gson.JsonObject> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            try {
                                String points = response.body().getAsJsonArray("routes")
                                        .get(0).getAsJsonObject()
                                        .get("geometry").getAsString();
                                routePolyline.setValue(com.sharerent.util.PolylineDecoder.decodePoly(points));
                            } catch (Exception e) {
                                error.setValue("Could not parse OSRM route: " + e.getMessage());
                            }
                        } else {
                            error.setValue("Failed to fetch OSRM route");
                        }
                    }

                    @Override
                    public void onFailure(retrofit2.Call<com.google.gson.JsonObject> call, Throwable t) {
                        error.setValue("Failed to fetch OSRM route: " + t.getMessage());
                    }
                });
    }

    public LiveData<java.util.List<com.google.android.gms.maps.model.LatLng>> getRoutePolyline() {
        return routePolyline;
    }

    public LiveData<java.util.List<com.sharerent.data.model.Trip>> getTrips() {
        return trips;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<String> getError() {
        return error;
    }
}
