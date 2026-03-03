package com.sharerent.data.remote;

import com.google.gson.JsonObject;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface OsrmApi {
    /**
     * @param coordinates Format: {longitude},{latitude};{longitude},{latitude}
     * @param overview    "simplified" or "full"
     * @param geometries  "polyline" or "geojson"
     */
    @GET("route/v1/driving/{coordinates}")
    Call<JsonObject> getDirections(
            @Path("coordinates") String coordinates,
            @Query("overview") String overview,
            @Query("geometries") String geometries);
}
