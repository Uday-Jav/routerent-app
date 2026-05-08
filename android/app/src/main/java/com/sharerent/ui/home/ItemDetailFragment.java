package com.sharerent.ui.home;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.net.Uri;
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

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.model.BookingModel;
import com.sharerent.data.model.CreateBookingModelRequest;
import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.util.ActivityLauncher;
import com.sharerent.util.NavigationHelper;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.UiFeedback;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ItemDetailFragment extends Fragment {

    private static final String INR_SYMBOL = "\u20B9";
    private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US);

    private String itemId;
    private ShareRentApi api;
    private Item currentItem;
    private LocalDate selectedStartDate;
    private LocalDate selectedEndDate;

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
    private TextView tvStartDateValue;
    private TextView tvEndDateValue;
    private TextView tvBookingDateHint;
    private MaterialButton btnRequestRental;
    private MaterialButton btnCallOwner;
    private MaterialButton btnChatOwner;
    private View cardStartDate;
    private View cardEndDate;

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
        updateBookingDateUi();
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
        tvStartDateValue = view.findViewById(R.id.tvStartDateValue);
        tvEndDateValue = view.findViewById(R.id.tvEndDateValue);
        tvBookingDateHint = view.findViewById(R.id.tvBookingDateHint);
        btnRequestRental = view.findViewById(R.id.btnRequestRental);
        btnCallOwner = view.findViewById(R.id.btnCallOwner);
        btnChatOwner = view.findViewById(R.id.btnChatOwner);
        cardStartDate = view.findViewById(R.id.cardStartDate);
        cardEndDate = view.findViewById(R.id.cardEndDate);
    }

    private void bindInteractions(@NonNull View view) {
        view.findViewById(R.id.btnBack).setOnClickListener(v -> requireActivity().onBackPressed());

        cardStartDate.setOnClickListener(v -> openDatePicker(true));
        cardEndDate.setOnClickListener(v -> {
            if (selectedStartDate == null) {
                Toast.makeText(requireContext(), "Select a start date first", Toast.LENGTH_SHORT).show();
                return;
            }
            openDatePicker(false);
        });

        btnRequestRental.setOnClickListener(v -> {
            if (currentItem == null) {
                Toast.makeText(requireContext(), "Item data still loading", Toast.LENGTH_SHORT).show();
                return;
            }
            if (isOwnItem(currentItem)) {
                Toast.makeText(requireContext(), "This is your own listed item", Toast.LENGTH_SHORT).show();
                return;
            }

            String validationError = getBookingDateValidationError();
            if (validationError != null) {
                Toast.makeText(requireContext(), validationError, Toast.LENGTH_SHORT).show();
                return;
            }

            showRequestRentalDialog();
        });

        btnCallOwner.setOnClickListener(v -> {
            if (currentItem != null && currentItem.owner != null && currentItem.owner.phone != null) {
                Intent intent = new Intent(Intent.ACTION_DIAL);
                intent.setData(Uri.parse("tel:" + currentItem.owner.phone));
                ActivityLauncher.safeStartActivity(this, intent, "Item detail -> call owner", "We couldn't open the dialer right now.");
            } else {
                UiFeedback.showMessage(this, view, "Phone number not available yet.");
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
            openExistingChatForItem();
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

        updateBookingDateUi();
    }

    private void showRequestRentalDialog() {
        long billedDays = ChronoUnit.DAYS.between(selectedStartDate, selectedEndDate) + 1;
        String message = "Request this item from "
                + formatDisplayDate(selectedStartDate)
                + " to "
                + formatDisplayDate(selectedEndDate)
                + "?\n\n"
                + billedDays
                + " billed days will be sent to the owner for approval.";

        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("Request Rental")
                .setMessage(message)
                .setPositiveButton("Confirm Request", (dialog, which) ->
                        createBookingRequest(selectedStartDate, selectedEndDate))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void createBookingRequest(@NonNull LocalDate startDate, @NonNull LocalDate endDate) {
        btnRequestRental.setEnabled(false);
        btnRequestRental.setText("Requesting...");

        CreateBookingModelRequest request = new CreateBookingModelRequest(
                currentItem.id,
                startDate.toString(),
                endDate.toString());

        api.createBooking(request).enqueue(new Callback<BookingModel>() {
            @Override
            public void onResponse(Call<BookingModel> call, Response<BookingModel> response) {
                if (getView() == null) {
                    return;
                }

                if (response.isSuccessful()) {
                    UiFeedback.showMessage(ItemDetailFragment.this, getView(), "Rental request sent successfully!");
                    boolean navigated = NavigationHelper.safeNavigate(ItemDetailFragment.this, R.id.navigation_booking, null, "Item detail booking success");
                    if (!navigated) {
                        UiFeedback.showMessage(ItemDetailFragment.this, getView(), "Your request was sent. Open Bookings to track it.");
                    }
                } else {
                    updateRequestButtonState(currentItem);
                    UiFeedback.showMessage(ItemDetailFragment.this, getView(), ApiClient.getErrorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<BookingModel> call, Throwable t) {
                if (getView() == null) {
                    return;
                }
                updateRequestButtonState(currentItem);
                UiFeedback.showRetry(ItemDetailFragment.this, getView(), NetworkErrorUtil.toUserMessage(t),
                        () -> createBookingRequest(startDate, endDate));
            }
        });
    }

    private void openExistingChatForItem() {
        if (currentItem == null || currentItem.id == null) {
            Toast.makeText(requireContext(), "Item data still loading", Toast.LENGTH_SHORT).show();
            return;
        }

        api.getMyBookings().enqueue(new Callback<java.util.List<BookingModel>>() {
            @Override
            public void onResponse(Call<java.util.List<BookingModel>> call, Response<java.util.List<BookingModel>> response) {
                if (getView() == null) {
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(requireContext(), "Unable to open chat right now", Toast.LENGTH_SHORT).show();
                    return;
                }

                BookingModel matchingBooking = null;
                for (BookingModel booking : response.body()) {
                    if (booking == null || booking.item == null || booking.item.id == null) {
                        continue;
                    }
                    if (!currentItem.id.equals(booking.item.id)) {
                        continue;
                    }
                    if ("REJECTED".equalsIgnoreCase(booking.status) || "CANCELLED".equalsIgnoreCase(booking.status)) {
                        continue;
                    }
                    matchingBooking = booking;
                    break;
                }

                if (matchingBooking == null) {
                    Toast.makeText(
                            requireContext(),
                            "Request this item first to start chat with the owner",
                            Toast.LENGTH_SHORT).show();
                    return;
                }

                Intent intent = new Intent(requireContext(), com.sharerent.ui.chat.ChatActivity.class);
                intent.putExtra("bookingId", matchingBooking.id);
                intent.putExtra("bookingType", "RENTAL");
                intent.putExtra("userName", resolveOwnerDisplayName());
                ActivityLauncher.safeStartActivity(ItemDetailFragment.this, intent, "Item detail -> chat owner", "We couldn't open chat right now.");
            }

            @Override
            public void onFailure(Call<java.util.List<BookingModel>> call, Throwable t) {
                if (getView() != null) {
                    UiFeedback.showRetry(ItemDetailFragment.this, getView(), NetworkErrorUtil.toUserMessage(t), ItemDetailFragment.this::openExistingChatForItem);
                }
            }
        });
    }

    private void openDatePicker(boolean selectingStartDate) {
        LocalDate today = LocalDate.now();
        LocalDate minDate = selectingStartDate
                ? today
                : (selectedStartDate != null ? selectedStartDate.plusDays(1) : today.plusDays(1));
        LocalDate initialDate = selectingStartDate
                ? (selectedStartDate != null ? selectedStartDate : minDate)
                : (selectedEndDate != null ? selectedEndDate : minDate);

        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> onDateSelected(
                        selectingStartDate,
                        LocalDate.of(year, month + 1, dayOfMonth)),
                initialDate.getYear(),
                initialDate.getMonthValue() - 1,
                initialDate.getDayOfMonth());
        dialog.getDatePicker().setMinDate(toPickerMillis(minDate));
        dialog.show();
    }

    private void onDateSelected(boolean selectingStartDate, @NonNull LocalDate pickedDate) {
        if (selectingStartDate) {
            selectedStartDate = pickedDate;
            if (selectedEndDate == null || !selectedStartDate.isBefore(selectedEndDate)) {
                selectedEndDate = pickedDate.plusDays(1);
            }
        } else {
            selectedEndDate = pickedDate;
        }

        updateBookingDateUi();
    }

    private void updateBookingDateUi() {
        tvStartDateValue.setText(selectedStartDate != null ? formatDisplayDate(selectedStartDate) : "Select");
        tvEndDateValue.setText(selectedEndDate != null ? formatDisplayDate(selectedEndDate) : "Select");

        String validationError = getBookingDateValidationError();
        if (validationError != null) {
            tvBookingDateHint.setText(validationError);
        } else {
            long billedDays = ChronoUnit.DAYS.between(selectedStartDate, selectedEndDate) + 1;
            tvBookingDateHint.setText(billedDays + " billed days selected");
        }

        updateRequestButtonState(currentItem);
    }

    private void updateRequestButtonState(@Nullable Item item) {
        if (item == null) {
            btnRequestRental.setEnabled(false);
            return;
        }
        if (isOwnItem(item)) {
            btnRequestRental.setEnabled(false);
            btnRequestRental.setText("Your Listed Item");
            return;
        }

        String validationError = getBookingDateValidationError();
        if (validationError != null) {
            btnRequestRental.setEnabled(false);
            btnRequestRental.setText("Select Booking Dates");
            return;
        }

        btnRequestRental.setEnabled(true);
        btnRequestRental.setText(R.string.btn_request_rental);
    }

    @Nullable
    private String getBookingDateValidationError() {
        if (selectedStartDate == null || selectedEndDate == null) {
            return "Select both booking dates to continue.";
        }

        LocalDate today = LocalDate.now();
        if (selectedStartDate.isBefore(today) || selectedEndDate.isBefore(today)) {
            return "Booking dates cannot be in the past.";
        }
        if (!selectedStartDate.isBefore(selectedEndDate)) {
            return "End date must be after the start date.";
        }
        return null;
    }

    private void showUnavailableState(@NonNull String reason) {
        currentItem = null;
        selectedStartDate = null;
        selectedEndDate = null;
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
        tvStartDateValue.setText("Select");
        tvEndDateValue.setText("Select");
        tvBookingDateHint.setText("Select a start and end date to request this item.");
        btnRequestRental.setEnabled(false);
        btnRequestRental.setText("Unavailable");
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

    private String resolveOwnerDisplayName() {
        if (currentItem == null || currentItem.owner == null) {
            return "Owner";
        }

        String fullName = currentItem.owner.fullName != null ? currentItem.owner.fullName.trim() : "";
        if (!fullName.isEmpty()
                && !"user".equalsIgnoreCase(fullName)
                && !"student".equalsIgnoreCase(fullName)) {
            return fullName;
        }

        String phone = currentItem.owner.phone != null ? currentItem.owner.phone.replaceAll("\\D", "") : "";
        if (phone.length() >= 4) {
            return "Owner " + phone.substring(phone.length() - 4);
        }
        return fullName.isEmpty() ? "Owner" : fullName;
    }

    private String formatAmount(double amount) {
        if (Math.abs(amount - Math.round(amount)) < 0.01) {
            return INR_SYMBOL + (long) Math.round(amount);
        }
        return INR_SYMBOL + String.format(Locale.US, "%.2f", amount);
    }

    private String formatDisplayDate(@NonNull LocalDate date) {
        return DISPLAY_DATE_FORMAT.format(date);
    }

    private long toPickerMillis(@NonNull LocalDate date) {
        return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
