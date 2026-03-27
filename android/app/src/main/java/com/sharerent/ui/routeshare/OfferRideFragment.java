package com.sharerent.ui.routeshare;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.sharerent.R;
import com.sharerent.databinding.FragmentOfferRideBinding;
import com.sharerent.util.NetworkMonitor;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * OfferRideFragment — Clean card-based form for drivers to offer rides.
 *
 * Fields: Pickup / Drop (via map or search), Date, Time, Seats, Price, Vehicle Type, Notes.
 */
public class OfferRideFragment extends Fragment {

    private FragmentOfferRideBinding binding;
    private RouteShareViewModel viewModel;

    private double pickupLat, pickupLng;
    private double dropLat, dropLng;
    private String pickupAddress = "";
    private String dropAddress = "";
    private int seatsAvailable = 3;
    private LocalDate selectedDate;
    private LocalTime selectedTime;
    private String vehicleType = "Car";

    // Full-screen map launcher
    private final ActivityResultLauncher<Intent> mapLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Intent data = result.getData();

                    double pLat = data.getDoubleExtra(FullScreenMapActivity.EXTRA_PICKUP_LAT, 0);
                    double pLng = data.getDoubleExtra(FullScreenMapActivity.EXTRA_PICKUP_LNG, 0);
                    String pAddr = data.getStringExtra(FullScreenMapActivity.EXTRA_PICKUP_ADDRESS);
                    double dLat = data.getDoubleExtra(FullScreenMapActivity.EXTRA_DROP_LAT, 0);
                    double dLng = data.getDoubleExtra(FullScreenMapActivity.EXTRA_DROP_LNG, 0);
                    String dAddr = data.getStringExtra(FullScreenMapActivity.EXTRA_DROP_ADDRESS);

                    if (pLat != 0 || pLng != 0) {
                        pickupLat = pLat;
                        pickupLng = pLng;
                        pickupAddress = pAddr != null ? pAddr : "";
                        binding.tvPickupLocation.setText(pickupAddress.isEmpty()
                                ? String.format(Locale.US, "%.5f, %.5f", pLat, pLng) : pickupAddress);
                    }
                    if (dLat != 0 || dLng != 0) {
                        dropLat = dLat;
                        dropLng = dLng;
                        dropAddress = dAddr != null ? dAddr : "";
                        binding.tvDropLocation.setText(dropAddress.isEmpty()
                                ? String.format(Locale.US, "%.5f, %.5f", dLat, dLng) : dropAddress);
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOfferRideBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(RouteShareViewModel.class);

        // Read initial data from arguments (if navigated from RouteShareFragment with pre-set pins)
        Bundle args = getArguments();
        if (args != null) {
            pickupLat = args.getDouble("pickupLat", 0);
            pickupLng = args.getDouble("pickupLng", 0);
            pickupAddress = args.getString("pickupAddr", "");
            dropLat = args.getDouble("dropLat", 0);
            dropLng = args.getDouble("dropLng", 0);
            dropAddress = args.getString("dropAddr", "");

            if (!pickupAddress.isEmpty()) binding.tvPickupLocation.setText(pickupAddress);
            if (!dropAddress.isEmpty()) binding.tvDropLocation.setText(dropAddress);
        }

        setupListeners();
        observeViewModel();
    }

    private void setupListeners() {
        // Back button
        binding.btnBack.setOnClickListener(v -> {
            if (getActivity() != null) getActivity().onBackPressed();
        });

        // Location fields → open full-screen map
        binding.pickupContainer.setOnClickListener(v -> openMap());
        binding.dropContainer.setOnClickListener(v -> openMap());
        binding.btnOpenMap.setOnClickListener(v -> openMap());

        // Date picker
        binding.datePickerContainer.setOnClickListener(v -> showDatePicker());

        // Time picker
        binding.timePickerContainer.setOnClickListener(v -> showTimePicker());

        // Seats counter
        binding.tvSeatsCount.setText(String.valueOf(seatsAvailable));
        binding.btnSeatsMinus.setOnClickListener(v -> {
            if (seatsAvailable > 1) {
                seatsAvailable--;
                binding.tvSeatsCount.setText(String.valueOf(seatsAvailable));
            }
        });
        binding.btnSeatsPlus.setOnClickListener(v -> {
            if (seatsAvailable < 6) {
                seatsAvailable++;
                binding.tvSeatsCount.setText(String.valueOf(seatsAvailable));
            }
        });

        // Vehicle type chips
        binding.chipGroupVehicle.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipBike) vehicleType = "Bike";
            else if (id == R.id.chipAuto) vehicleType = "Auto";
            else if (id == R.id.chipCar) vehicleType = "Car";
            else if (id == R.id.chipSuv) vehicleType = "SUV";
        });

        // Offer Ride CTA
        binding.btnOfferRide.setOnClickListener(v -> submitRide());
    }

    private void openMap() {
        Intent intent = new Intent(requireContext(), FullScreenMapActivity.class);
        if (pickupLat != 0 || pickupLng != 0) {
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_PICKUP_LAT, pickupLat);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_PICKUP_LNG, pickupLng);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_PICKUP_ADDR, pickupAddress);
        }
        if (dropLat != 0 || dropLng != 0) {
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_DROP_LAT, dropLat);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_DROP_LNG, dropLng);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_DROP_ADDR, dropAddress);
        }
        mapLauncher.launch(intent);
    }

    private void showDatePicker() {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Select travel date")
                .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
                .build();
        datePicker.addOnPositiveButtonClickListener(selection -> {
            selectedDate = java.time.Instant.ofEpochMilli(selection)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate();
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
            binding.tvDate.setText(sdf.format(new Date(selection)));
        });
        datePicker.show(getParentFragmentManager(), "DATE_PICKER");
    }

    private void showTimePicker() {
        int hour = selectedTime != null ? selectedTime.getHour() : 9;
        int minute = selectedTime != null ? selectedTime.getMinute() : 0;

        MaterialTimePicker timePicker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(hour)
                .setMinute(minute)
                .setTitleText("Select departure time")
                .build();
        timePicker.addOnPositiveButtonClickListener(v -> {
            selectedTime = LocalTime.of(timePicker.getHour(), timePicker.getMinute());
            binding.tvTime.setText(selectedTime.format(DateTimeFormatter.ofPattern("hh:mm a")));
        });
        timePicker.show(getParentFragmentManager(), "TIME_PICKER");
    }

    private void submitRide() {
        if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
            Toast.makeText(requireContext(), "Reconnect to offer a ride.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Validate
        if (pickupLat == 0 && pickupLng == 0) {
            Toast.makeText(requireContext(), "Please select a pickup location", Toast.LENGTH_SHORT).show();
            return;
        }
        if (dropLat == 0 && dropLng == 0) {
            Toast.makeText(requireContext(), "Please select a drop location", Toast.LENGTH_SHORT).show();
            return;
        }

        String priceStr = binding.etPricePerSeat.getText().toString().trim();
        if (priceStr.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter price per seat", Toast.LENGTH_SHORT).show();
            return;
        }

        // Build departure time
        LocalDateTime departureTime;
        if (selectedDate != null && selectedTime != null) {
            departureTime = LocalDateTime.of(selectedDate, selectedTime);
        } else if (selectedDate != null) {
            departureTime = selectedDate.atTime(9, 0);
        } else {
            departureTime = LocalDateTime.now().plusHours(2).withNano(0);
        }

        // Build request
        Map<String, Object> req = new HashMap<>();
        req.put("originAddress", pickupAddress.isEmpty()
                ? String.format(Locale.US, "%.5f, %.5f", pickupLat, pickupLng) : pickupAddress);
        req.put("originLat", pickupLat);
        req.put("originLng", pickupLng);
        req.put("destAddress", dropAddress.isEmpty()
                ? String.format(Locale.US, "%.5f, %.5f", dropLat, dropLng) : dropAddress);
        req.put("destLat", dropLat);
        req.put("destLng", dropLng);
        req.put("pricePerSeat", Double.parseDouble(priceStr));
        req.put("seatsAvailable", seatsAvailable);
        req.put("departureTime", departureTime.withNano(0).toString());
        req.put("vehicleType", vehicleType);

        String notes = binding.etNotes.getText().toString().trim();
        if (!notes.isEmpty()) {
            req.put("notes", notes);
        }

        binding.btnOfferRide.setEnabled(false);
        binding.progressBar.setVisibility(View.VISIBLE);

        viewModel.createTrip(req);
    }

    private void observeViewModel() {
        viewModel.isLoading().observe(getViewLifecycleOwner(), loading -> {
            binding.btnOfferRide.setEnabled(!loading);
            binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        });

        viewModel.getError().observe(getViewLifecycleOwner(), msg -> {
            if (msg != null) {
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                if (msg.contains("successfully")) {
                    // Navigate back on success
                    if (getActivity() != null) getActivity().onBackPressed();
                }
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
