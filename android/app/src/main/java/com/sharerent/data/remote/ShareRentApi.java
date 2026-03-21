package com.sharerent.data.remote;

import com.sharerent.data.model.AuthResponse;
import com.sharerent.data.model.AdTemplate;
import com.sharerent.data.model.Booking;
import com.sharerent.data.model.Item;
import com.sharerent.data.model.ChatMessage;
import com.sharerent.data.model.OtpSendResponse;
import com.sharerent.data.model.SendOtpRequest;
import com.sharerent.data.model.Trip;
import com.sharerent.data.model.User;
import com.sharerent.data.model.VerifyOtpRequest;
import com.sharerent.ui.home.MarketplaceItem;

import okhttp3.MultipartBody;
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
import retrofit2.http.Multipart;
import retrofit2.http.Part;

/**
 * Retrofit API interface — mirrors all backend REST endpoints.
 */
public interface ShareRentApi {

    // ── Auth ──────────────────────────────────────────────────────────

    @POST("api/v1/auth/otp/send")
    Call<OtpSendResponse> sendOtp(@Body SendOtpRequest request);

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

    @GET("api/v1/marketplace/items")
    Call<List<MarketplaceItem>> getMarketplaceItems(@Query("category") String category);

    @GET("api/v1/marketplace/search")
    Call<List<MarketplaceItem>> searchMarketplaceItems(@Query("q") String query);

    @GET("api/v1/marketplace/search")
    Call<List<MarketplaceItem>> searchMarketplaceItems(@Query("q") String query, @Query("limit") Integer limit);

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

    @PUT("api/v1/items/{id}")
    Call<Item> updateItem(@Path("id") String itemId, @Body Map<String, Object> request);

    @PUT("api/v1/items/{id}/status")
    Call<Item> updateItemStatus(@Path("id") String itemId, @Body Map<String, String> request);

    @DELETE("api/v1/items/{id}")
    Call<Map<String, String>> deleteItem(@Path("id") String itemId);

    @POST("api/v1/reviews")
    Call<Map<String, Object>> submitReview(@Body Map<String, Object> request);

    @GET("api/v1/reviews/items/{itemId}")
    Call<List<Map<String, Object>>> getItemReviews(@Path("itemId") String itemId);

    @GET("api/v1/reviews/users/{userId}")
    Call<List<Map<String, Object>>> getUserReviews(@Path("userId") String userId);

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
    Call<Booking> completeBooking(@Path("id") String id);

    @POST("api/v1/bookings/{id}/claim-deposit")
    Call<Booking> claimDeposit(@Path("id") String id, @Body Map<String, String> body);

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

    @GET("api/v1/wallet")
    Call<Map<String, Object>> getWalletBalance();

    @GET("api/v1/wallet/transactions")
    Call<Map<String, Object>> getWalletHistory();

    @POST("api/v1/wallet/add")
    Call<Map<String, Object>> addMoney(@Body Map<String, Object> body);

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

    @POST("api/v1/verification/aadhaar/send-otp")
    Call<Map<String, String>> sendAadhaarOtp(@Body Map<String, String> request);

    @POST("api/v1/verification/aadhaar/verify")
    Call<Map<String, Object>> verifyAadhaarOtp(@Body Map<String, String> request);

    @Multipart
    @POST("api/v1/verification/kyc/documents")
    Call<Map<String, String>> uploadKycDocuments(
            @Part MultipartBody.Part aadhaarFront,
            @Part MultipartBody.Part aadhaarBack,
            @Part MultipartBody.Part studentId,
            @Part MultipartBody.Part selfie);

    @Multipart
    @POST("api/v1/verification/aadhaar")
    Call<Map<String, String>> submitAadhaarKyc(
            @Part MultipartBody.Part aadhaarPhoto,
            @Part MultipartBody.Part videoFile);

    @POST("api/v1/verification/password/send-otp")
    Call<Map<String, String>> sendPasswordOtp(@Body Map<String, String> request);

    @POST("api/v1/verification/password/change")
    Call<Map<String, Object>> changePassword(@Body Map<String, String> request);

    // ── Notifications ─────────────────────────────────────────────────

    @GET("api/v1/notifications")
    Call<Map<String, Object>> getMyNotifications(@Query("page") int page, @Query("size") int size);

    @PUT("api/v1/notifications/{id}/read")
    Call<Map<String, String>> markNotificationRead(@Path("id") String notificationId);

    @DELETE("api/v1/notifications/{id}")
    Call<Map<String, String>> deleteNotification(@Path("id") String notificationId);

    // ── Profile ───────────────────────────────────────────────────────

    @GET("api/v1/users/me")
    Call<Map<String, Object>> getMyProfile();

    @GET("api/v1/users/me/stats")
    Call<Map<String, Object>> getMyStats();

    @PUT("api/v1/users/update")
    Call<Map<String, String>> updateProfile(@Body Map<String, String> body);

    @Multipart
    @POST("api/v1/users/me/photo")
    Call<Map<String, String>> uploadProfilePhoto(@Part MultipartBody.Part file);

    @PUT("api/v1/users/me/device-token")
    Call<Map<String, String>> updateDeviceToken(@Body Map<String, String> body);

    @DELETE("api/v1/users/me/device-token")
    Call<Map<String, String>> clearDeviceToken();

    // ── Admin ─────────────────────────────────────────────────────────

    @GET("api/v1/admin/dashboard")
    Call<Map<String, Object>> getAdminDashboard();

    @GET("api/v1/admin/kyc/pending")
    Call<List<Map<String, Object>>> getPendingKyc();

    @POST("api/v1/admin/kyc/{userId}/approve")
    Call<Map<String, String>> approveKyc(@Path("userId") String userId, @Body Map<String, String> body);

    @POST("api/v1/admin/kyc/{userId}/reject")
    Call<Map<String, String>> rejectKyc(@Path("userId") String userId, @Body Map<String, String> body);

    @POST("api/v1/admin/users/{userId}/block")
    Call<Map<String, String>> blockUser(@Path("userId") String userId, @Body Map<String, String> body);

    @GET("api/v1/admin/fraud/flags")
    Call<List<Map<String, Object>>> getOpenFlags();

    @POST("api/v1/admin/fraud/flags/{id}/resolve")
    Call<Map<String, String>> resolveFlag(@Path("id") String flagId);

    @GET("api/v1/admin/users/{id}")
    Call<Map<String, Object>> getAdminUserProfile(@Path("id") String userId);

    @GET("api/v1/admin/users/search")
    Call<Map<String, Object>> searchAdminUsers(@Query("q") String query, @Query("page") int page, @Query("size") int size);

    @GET("api/v1/admin/ads")
    Call<List<AdTemplate>> getAdminAds();

    @POST("api/v1/admin/ads")
    Call<AdTemplate> createAdminAd(@Body Map<String, Object> body);

    @PUT("api/v1/admin/ads/{id}")
    Call<AdTemplate> updateAdminAd(@Path("id") String adId, @Body Map<String, Object> body);

    @PUT("api/v1/admin/ads/{id}/active")
    Call<AdTemplate> setAdminAdActive(@Path("id") String adId, @Body Map<String, Boolean> body);

    @DELETE("api/v1/admin/ads/{id}")
    Call<Map<String, String>> deleteAdminAd(@Path("id") String adId);

    // ── Ads ───────────────────────────────────────────────────────────

    @GET("api/v1/ads/active")
    Call<List<AdTemplate>> getActiveAds();

    // ── Chat ──────────────────────────────────────────────────────────

    @POST("chat/send")
    Call<ChatMessage> sendChatMessage(@Body Map<String, Object> request);

    @GET("chat/{otherUserId}")
    Call<List<ChatMessage>> getChatConversation(
            @Path("otherUserId") String otherUserId,
            @Query("bookingId") String bookingId);
}
