package com.sharerent.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import android.content.Intent;
import android.net.Uri;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.ui.chat.ChatActivity;

import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * ItemDetailFragment - Full item detail screen loaded from backend item data.
 */
public class ItemDetailFragment extends Fragment {

    private static final String INR_SYMBOL = "\u20B9";

    private String itemId;
    private View selectedDeliveryOption = null;
    private ShareRentApi api;
    private Item currentItem;

    private androidx.viewpager2.widget.ViewPager2 vpItemImages;
    private TextView tvImageCounter;
    private ImageView ivOwnerPhoto;
    private TextView tvTitle;
    private TextView tvDescription;
    private TextView tvPrice;
    private TextView tvDeposit;
    private TextView tvRating;
    private TextView tvOwnerName;
    private TextView tvCollegeName;
    private TextView tvStudentUid;
    private MaterialButton btnRequestRental;
    private MaterialButton btnCallOwner;
    private MaterialButton btnChatOwner;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            itemId = getArguments().getString("itemId", "Unknown");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_item_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        api = ApiClient.createService(ShareRentApi.class);
        bindViews(view);
        bindInteractions(view);
        loadItemDetails();
    }

    private void bindViews(@NonNull View view) {
        vpItemImages = view.findViewById(R.id.vpItemImages);
        tvImageCounter = view.findViewById(R.id.tvImageCounter);
        ivOwnerPhoto = view.findViewById(R.id.ivOwnerPhoto);
        tvTitle = view.findViewById(R.id.tvItemTitle);
        tvDescription = view.findViewById(R.id.tvItemDescription);
        tvPrice = view.findViewById(R.id.tvPrice);
        tvDeposit = view.findViewById(R.id.tvDeposit);
        tvRating = view.findViewById(R.id.tvRating);
        tvOwnerName = view.findViewById(R.id.tvOwnerName);
        tvCollegeName = view.findViewById(R.id.tvCollegeName);
        tvStudentUid = view.findViewById(R.id.tvStudentUid);
        btnRequestRental = view.findViewById(R.id.btnRequestRental);
        btnCallOwner = view.findViewById(R.id.btnCallOwner);
        btnChatOwner = view.findViewById(R.id.btnChatOwner);
    }

    private void bindInteractions(@NonNull View view) {
        view.findViewById(R.id.btnBack).setOnClickListener(v -> requireActivity().onBackPressed());

        View optionPickup = view.findViewById(R.id.optionSelfPickup);
        View optionCarrier = view.findViewById(R.id.optionStudentCarrier);

        optionPickup.setOnClickListener(v -> selectDeliveryOption(v, optionCarrier));
        optionCarrier.setOnClickListener(v -> selectDeliveryOption(v, optionPickup));
        selectDeliveryOption(optionPickup, optionCarrier);

        btnRequestRental.setOnClickListener(v -> {
            if (currentItem == null) {
                Toast.makeText(requireContext(), "Item data still loading", Toast.LENGTH_SHORT).show();
                return;
            }
            if (isOwnItem(currentItem)) {
                Toast.makeText(requireContext(), "This is your own listed item", Toast.LENGTH_SHORT).show();
                return;
            }
            showRequestRentalDialog();
        });

        btnCallOwner.setOnClickListener(v -> {
            if (currentItem != null && currentItem.owner != null && currentItem.owner.phone != null) {
                Intent intent = new Intent(Intent.ACTION_DIAL);
                intent.setData(Uri.parse("tel:" + currentItem.owner.phone));
                startActivity(intent);
            } else {
                Toast.makeText(requireContext(), "Phone number not available", Toast.LENGTH_SHORT).show();
            }
        });

        btnChatOwner.setOnClickListener(v -> {
            if (currentItem == null || currentItem.owner == null || currentItem.owner.id == null) {
                Toast.makeText(requireContext(), "Owner chat is not available yet", Toast.LENGTH_SHORT).show();
                return;
            }
            if (isOwnItem(currentItem)) {
                Toast.makeText(requireContext(), "You cannot chat on your own listing", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(requireContext(), ChatActivity.class);
            intent.putExtra("userId", currentItem.owner.id);
            intent.putExtra("userName", currentItem.owner.fullName);
            startActivity(intent);
        });
    }

    private void loadItemDetails() {
        if (itemId == null || itemId.trim().isEmpty() || "Unknown".equalsIgnoreCase(itemId)) {
            showUnavailableState("Invalid item ID");
            return;
        }

        api.getItem(itemId).enqueue(new Callback<Item>() {
            @Override
            public void onResponse(@NonNull Call<Item> call, @NonNull Response<Item> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    currentItem = response.body();
                    bindItem(currentItem);
                    return;
                }
                showUnavailableState("Could not load item details");
                Toast.makeText(requireContext(), "Failed to load item details", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(@NonNull Call<Item> call, @NonNull Throwable t) {
                if (getView() == null) {
                    return;
                }
                showUnavailableState("Network error while loading item");
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindItem(@NonNull Item item) {
        tvTitle.setText(safeText(item.title, "Item #" + itemId));
        tvDescription.setText(safeText(item.description, "No description provided."));
        tvPrice.setText(formatAmount(item.pricePerDay));

        if (item.depositAmount > 0) {
            tvDeposit.setText(formatAmount(item.depositAmount));
        } else {
            tvDeposit.setText("No deposit");
        }

        double rating = item.rating > 0 ? item.rating : (item.owner != null ? item.owner.rating : 0);
        tvRating.setText(rating > 0 ? String.format(Locale.US, "%.1f", rating) : "New");

        if (item.owner != null) {
            tvOwnerName.setText(safeText(item.owner.fullName, "Student"));
            tvCollegeName.setText(safeText(item.owner.collegeName, "College Name"));
            tvStudentUid.setText("UID: " + safeText(item.owner.studentUid, "---"));
        } else {
            tvOwnerName.setText("Student");
            tvCollegeName.setText("College Name");
            tvStudentUid.setText("UID: ---");
        }

        java.util.List<String> images = item.photoUrls;
        if (images == null || images.isEmpty()) {
            images = java.util.Collections.singletonList("");
        }
        ImagePagerAdapter imageAdapter = new ImagePagerAdapter(images);
        vpItemImages.setAdapter(imageAdapter);

        if (images.size() > 1) {
            tvImageCounter.setVisibility(View.VISIBLE);
            tvImageCounter.setText("1/" + images.size());
            java.util.List<String> finalImages = images;
            vpItemImages.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
                @Override
                public void onPageSelected(int position) {
                    tvImageCounter.setText((position + 1) + "/" + finalImages.size());
                }
            });
        } else {
            tvImageCounter.setVisibility(View.GONE);
        }

        if (item.owner != null && item.owner.profilePhotoUrl != null && !item.owner.profilePhotoUrl.isEmpty()) {
            Glide.with(this)
                    .load(item.owner.profilePhotoUrl)
                    .placeholder(android.R.drawable.ic_menu_camera)
                    .error(android.R.drawable.ic_menu_camera)
                    .centerCrop()
                    .into(ivOwnerPhoto);
        } else {
            ivOwnerPhoto.setImageResource(android.R.drawable.ic_menu_camera);
        }

        setRequestButtonState(item);
    }

    private void showRequestRentalDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        builder.setTitle("Request Rental");
        builder.setMessage("Are you sure you want to request this item? The owner will be notified for approval.");

        builder.setPositiveButton("Confirm Request", (dialog, which) -> {
            createBookingRequest();
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void createBookingRequest() {
        btnRequestRental.setEnabled(false);
        btnRequestRental.setText("Requesting...");

        java.util.Map<String, Object> request = new java.util.HashMap<>();
        request.put("itemId", currentItem.id);
        request.put("deliveryOption", selectedDeliveryOption.getId() == R.id.optionSelfPickup ? "PICKUP" : "CARRIER");

        api.createBooking(request).enqueue(new Callback<com.sharerent.data.model.Booking>() {
            @Override
            public void onResponse(Call<com.sharerent.data.model.Booking> call, Response<com.sharerent.data.model.Booking> response) {
                if (getView() == null) return;
                btnRequestRental.setEnabled(true);
                btnRequestRental.setText(R.string.btn_request_rental);

                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "Rental request sent successfully!", Toast.LENGTH_LONG).show();
                    Navigation.findNavController(requireView()).navigate(R.id.navigation_booking);
                } else {
                    Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<com.sharerent.data.model.Booking> call, Throwable t) {
                if (getView() == null) return;
                btnRequestRental.setEnabled(true);
                btnRequestRental.setText(R.string.btn_request_rental);
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showUnavailableState(@NonNull String reason) {
        currentItem = null;
        tvTitle.setText("Item unavailable");
        tvDescription.setText(reason);
        tvPrice.setText(INR_SYMBOL + "0");
        tvDeposit.setText(INR_SYMBOL + "0");
        tvRating.setText("New");
        tvOwnerName.setText("Student");
        tvCollegeName.setText("Campus Area");
        tvStudentUid.setText("UID: ---");
        vpItemImages.setAdapter(new ImagePagerAdapter(java.util.Collections.singletonList("")));
        tvImageCounter.setVisibility(View.GONE);
        ivOwnerPhoto.setImageResource(android.R.drawable.ic_menu_camera);
        btnRequestRental.setEnabled(false);
        btnRequestRental.setText("Unavailable");
    }

    private void setRequestButtonState(@NonNull Item item) {
        if (isOwnItem(item)) {
            btnRequestRental.setEnabled(false);
            btnRequestRental.setText("Your Listed Item");
        } else {
            btnRequestRental.setEnabled(true);
            btnRequestRental.setText(R.string.btn_request_rental);
        }
    }

    private boolean isOwnItem(@NonNull Item item) {
        String currentUserId = ShareRentApp.getInstance().getSessionManager().getUserId();
        return currentUserId != null && item.owner != null && currentUserId.equals(item.owner.id);
    }

    private String safeText(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        return value.trim();
    }

    private String formatAmount(double amount) {
        if (Math.abs(amount - Math.round(amount)) < 0.01) {
            return INR_SYMBOL + (long) Math.round(amount);
        }
        return INR_SYMBOL + String.format(Locale.US, "%.2f", amount);
    }

    private void selectDeliveryOption(View selected, View other) {
        selected.setSelected(true);
        other.setSelected(false);
        selectedDeliveryOption = selected;
    }
}
