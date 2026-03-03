package com.sharerent.data.remote;

import com.sharerent.data.model.AuthResponse;
import com.sharerent.data.model.Booking;
import com.sharerent.data.model.Item;
import com.sharerent.data.model.SendOtpRequest;
import com.sharerent.data.model.Trip;
import com.sharerent.data.model.VerifyOtpRequest;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Retrofit API interface — mirrors all backend REST endpoints.
 */
public interface ShareRentApi {

        // ── Auth ──────────────────────────────────────────────────────────

        @POST("api/v1/auth/otp/send")
        Call<Map<String, String>> sendOtp(@Body SendOtpRequest request);

        @POST("api/v1/auth/otp/verify")
        Call<AuthResponse> verifyOtp(@Body VerifyOtpRequest request);

        @POST("api/v1/auth/refresh")
        Call<AuthResponse> refreshToken(@Header("X-Refresh-Token") String refreshToken);

        @POST("api/v1/auth/logout")
        Call<Map<String, String>> logout();

        @POST("api/v1/auth/admin/login")
        Call<AuthResponse> adminLogin(@Body Map<String, String> credentials);

        @POST("api/v1/auth/forgot-password/send")
        Call<Map<String, String>> sendForgotPasswordOtp(@Body Map<String, String> body);

        @POST("api/v1/auth/forgot-password/verify")
        Call<Map<String, String>> verifyForgotPasswordOtp(@Body Map<String, String> body);

        // ── Items (Marketplace) ───────────────────────────────────────────

        @GET("api/v1/items")
        Call<Map<String, Object>> getItemsPaged(
                        @Query("category") String category,
                        @Query("page") int page,
                        @Query("size") int size);

        @GET("api/v1/items/{id}")
        Call<Item> getItem(@Path("id") String itemId);

        @GET("api/v1/items/nearby")
        Call<List<Item>> getNearbyItems(
                        @Query("lat") double lat,
                        @Query("lng") double lng,
                        @Query("radiusKm") double radiusKm);

        @GET("api/v1/items/my")
        Call<List<Item>> getMyItems();

        @POST("api/v1/items/simple")
        Call<Item> createItem(@Body Map<String, Object> request);

        @DELETE("api/v1/items/{id}")
        Call<Map<String, String>> deactivateItem(@Path("id") String itemId);

        // ── Bookings ──────────────────────────────────────────────────────

        @POST("api/v1/bookings")
        Call<Booking> createBooking(@Body Map<String, Object> request);

        @POST("api/v1/bookings/{id}/approve")
        Call<Booking> approveBooking(@Path("id") String bookingId);

        @POST("api/v1/bookings/{id}/reject")
        Call<Booking> rejectBooking(@Path("id") String bookingId, @Body Map<String, String> reason);

        @POST("api/v1/bookings/{id}/pickup-verify")
        Call<Booking> verifyPickup(@Path("id") String bookingId, @Body Map<String, String> otp);

        @POST("api/v1/bookings/{id}/complete")
        Call<Booking> completeBooking(@Path("id") String bookingId);

        @GET("api/v1/bookings/my")
        Call<List<Booking>> getMyBookings();

        @GET("api/v1/bookings/owner")
        Call<List<Booking>> getOwnerBookings();

        // ── Trips (Route Share) ───────────────────────────────────────────

        @POST("api/v1/trips")
        Call<Trip> createTrip(@Body Map<String, Object> request);

        @GET("api/v1/trips/search")
        Call<List<Trip>> searchTrips(
                        @Query("originLat") double originLat,
                        @Query("originLng") double originLng,
                        @Query("destLat") double destLat,
                        @Query("destLng") double destLng,
                        @Query("after") String after);

        @GET("api/v1/trips/my")
        Call<List<Trip>> getMyTrips();

        @DELETE("api/v1/trips/{id}")
        Call<Map<String, String>> cancelTrip(@Path("id") String tripId);

        // ── Payment ───────────────────────────────────────────────────────

        @POST("api/v1/payments/verify")
        Call<Map<String, Object>> verifyPayment(@Body Map<String, String> paymentData);

        // ── Tracking ──────────────────────────────────────────────────────

        @POST("api/v1/tracking/location")
        Call<Void> sendLocation(@Body Map<String, Object> locationData);

        @POST("api/v1/tracking/sos")
        Call<Void> triggerSos(@Body Map<String, Object> sosData);

        // ── Verification ──────────────────────────────────────────────

        @POST("api/v1/verification/email/send")
        Call<Map<String, String>> sendVerificationEmail(@Body Map<String, String> request);

        @POST("api/v1/verification/email/verify")
        Call<Map<String, Object>> verifyEmailOtp(@Body Map<String, String> request);

        @POST("api/v1/verification/aadhaar")
        Call<Map<String, Object>> submitAadhaarKyc(@Body Map<String, Object> request);

        @POST("api/v1/verification/password/send-otp")
        Call<Map<String, String>> sendPasswordOtp(@Body Map<String, String> request);

        @POST("api/v1/verification/password/change")
        Call<Map<String, Object>> changePassword(@Body Map<String, String> request);

        // ── Profile ───────────────────────────────────────────────────────

        @GET("api/v1/users/me")
        Call<Map<String, Object>> getMyProfile();

        @PUT("api/v1/users/me")
        Call<Map<String, String>> updateProfile(@Body Map<String, String> body);

        @retrofit2.http.Multipart
        @POST("api/v1/users/me/photo")
        Call<Map<String, String>> uploadProfilePhoto(@retrofit2.http.Part okhttp3.MultipartBody.Part file);

        // ── Admin ─────────────────────────────────────────────────────────

        @GET("api/v1/admin/dashboard")
        Call<Map<String, Object>> getAdminDashboard();

        @GET("api/v1/admin/kyc/pending")
        Call<List<Map<String, Object>>> getPendingKyc();

        @POST("api/v1/admin/kyc/{userId}/approve")
        Call<Map<String, String>> approveKyc(@Path("userId") String userId, @Body Map<String, String> body);

        @POST("api/v1/admin/kyc/{userId}/reject")
        Call<Map<String, String>> rejectKyc(@Path("userId") String userId, @Body Map<String, String> body);

        @POST("api/v1/admin/users/{id}/block")
        Call<Map<String, String>> blockUser(@Path("id") String userId, @Body Map<String, String> body);

        @POST("api/v1/admin/users/{id}/unblock")
        Call<Map<String, String>> unblockUser(@Path("id") String userId);

        @GET("api/v1/admin/flags")
        Call<List<Map<String, Object>>> getOpenFlags();

        @POST("api/v1/admin/flags/{id}/resolve")
        Call<Map<String, String>> resolveFlag(@Path("id") String flagId);

        @GET("api/v1/admin/items/pending")
        Call<Map<String, Object>> getPendingItems(@Query("page") int page);

        @POST("api/v1/admin/items/{id}/approve")
        Call<Map<String, String>> approveItem(@Path("id") String itemId);

        @POST("api/v1/admin/items/{id}/reject")
        Call<Map<String, String>> rejectItem(@Path("id") String itemId, @Body Map<String, String> body);

        // ── Campus ────────────────────────────────────────────────────────

        @GET("api/v1/campus/feed")
        Call<List<Item>> getCampusFeed();

        @GET("api/v1/campus/{id}")
        Call<Map<String, Object>> getCampusDetails(@Path("id") String campusId);

        // ── Wallet ────────────────────────────────────────────────────────

        @GET("api/v1/wallet/balance")
        Call<Map<String, Object>> getWalletBalance();

        @POST("api/v1/wallet/add")
        Call<Map<String, Object>> addMoney(@Body Map<String, Object> request);

        // ── Disputes ──────────────────────────────────────────────────────
        @POST("api/v1/disputes")
        Call<Map<String, Object>> fileDispute(@Body Map<String, Object> request);

        // ── Notifications ─────────────────────────────────────────────────
        @GET("api/v1/notifications")
        Call<Map<String, Object>> getMyNotifications(
                        @Query("page") int page,
                        @Query("size") int size);

        @PUT("api/v1/notifications/{id}/read")
        Call<Map<String, String>> markNotificationRead(@Path("id") String notificationId);

        @PUT("api/v1/notifications/read-all")
        Call<Map<String, String>> markAllNotificationsRead();

        @GET("api/v1/wallet/history")
        Call<List<Map<String, Object>>> getWalletHistory();

        // ── Trust & Safety ────────────────────────────────────────────────

        @GET("api/v1/trust/breakdown")
        Call<Map<String, Object>> getTrustBreakdown();

        // ── Delivery Mesh ─────────────────────────────────────────────────

        @POST("api/v1/delivery/match")
        Call<Map<String, Object>> matchDeliveryRoute(@Body Map<String, Object> request);

        @GET("api/v1/delivery/my-requests")
        Call<List<Map<String, Object>>> getMyDeliveryRequests();

        @GET("api/v1/delivery/my-deliveries")
        Call<List<Map<String, Object>>> getMyDeliveries();

        @PUT("api/v1/delivery/{id}/status")
        Call<Map<String, Object>> updateDeliveryStatus(@Path("id") String routeId, @Query("status") String status);
}
