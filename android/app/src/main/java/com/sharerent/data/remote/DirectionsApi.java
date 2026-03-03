package com.sharerent.data.remote;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;
import com.google.gson.JsonObject;

public interface DirectionsApi {
    @GET("maps/api/directions/json")
    Call<JsonObject> getDirections(
            @Query("origin") String originLatLng,
            @Query("destination") String destLatLng,
            @Query("key") String apiKey);
}
