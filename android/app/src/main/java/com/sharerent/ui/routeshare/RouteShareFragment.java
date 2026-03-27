package com.sharerent.ui.routeshare;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import android.app.AlertDialog;
import android.widget.EditText;
import android.app.Activity;
import android.content.Intent;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.widget.Autocomplete;
import com.google.android.libraries.places.widget.model.AutocompleteActivityMode;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sharerent.R;
import com.sharerent.data.remote.NominatimApiClient;
import com.sharerent.databinding.FragmentRouteShareBinding;
import com.sharerent.util.NetworkMonitor;

import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * RouteShareFragment — Uber/Ola-style route search interface
 *
 * Features:
 * - Earnings hero banner with average trip earnings
 * - From / To / Date route inputs with Google Places + Nominatim search
 * - Single-tap pin placement on embedded map
 * - Full-screen map expansion for precise selection
 * - Reverse geocoding (auto address fill)
 * - Search results showing traveler profiles with trust scores
 */
public class RouteShareFragment extends Fragment implements OnMapReadyCallback {

    private FragmentRouteShareBinding binding;
    private RouteShareViewModel viewModel;
    private TripResultAdapter adapter;

    private double originLat, originLng;
    private double destLat, destLng;
    private GoogleMap googleMap;
    private Marker originMarker;
    private Marker destMarker;
    private Polyline currentRoutePolyline;

    private boolean isSelectingOrigin = true;

    // Places autocomplete launcher
    private final ActivityResultLauncher<Intent> placesLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Place place = Autocomplete.getPlaceFromIntent(result.getData());
                    String name = place.getName();
                    LatLng latLng = place.getLatLng();

                    if (latLng != null) {
                        if (isSelectingOrigin) {
                            originLat = latLng.latitude;
                            originLng = latLng.longitude;
                            binding.etOrigin.setText(name);
                            updateMapMarker(latLng, "Origin: " + name, true);
                        } else {
                            destLat = latLng.latitude;
                            destLng = latLng.longitude;
                            binding.etDestination.setText(name);
                            updateMapMarker(latLng, "Destination: " + name, false);
                        }
                        updatePinnedSummary();
                    }
                }
            });

    // Full-screen map launcher — returns pickup + drop locations
    private final ActivityResultLauncher<Intent> fullScreenMapLauncher =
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
                        originLat = pLat;
                        originLng = pLng;
                        binding.etOrigin.setText(pAddr != null && !pAddr.isEmpty() ? pAddr : formatPinnedLabel("From", new LatLng(pLat, pLng)));
                        updateMapMarker(new LatLng(pLat, pLng), "Origin", true);
                    }
                    if (dLat != 0 || dLng != 0) {
                        destLat = dLat;
                        destLng = dLng;
                        binding.etDestination.setText(dAddr != null && !dAddr.isEmpty() ? dAddr : formatPinnedLabel("To", new LatLng(dLat, dLng)));
                        updateMapMarker(new LatLng(dLat, dLng), "Destination", false);
                    }
                    updatePinnedSummary();

                    // Auto-fetch route polyline if both are set
                    if ((pLat != 0 || pLng != 0) && (dLat != 0 || dLng != 0)) {
                        viewModel.fetchRoute(originLat, originLng, destLat, destLng);
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentRouteShareBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(RouteShareViewModel.class);

        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager()
                .findFragmentById(R.id.mapHostFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        setupResultsList();
        setupSearchInputs();
        setupOfferRideFab(view);
        observeData();

        // Expand map button → FullScreenMapActivity
        binding.btnExpandMap.setOnClickListener(v -> launchFullScreenMap());

        // Load default/recent trips on startup
        viewModel.searchTrips(0, 0, 0, 0);
    }

    private void setupOfferRideFab(View view) {
        View fabOfferRide = view.findViewById(R.id.fabOfferRide);
        if (fabOfferRide != null) {
            fabOfferRide.setOnClickListener(v -> {
                if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
                    Toast.makeText(requireContext(), "Reconnect to create a route.", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Navigate to the new clean card-based Offer Ride form
                Bundle args = new Bundle();
                if (originLat != 0 || originLng != 0) {
                    args.putDouble("pickupLat", originLat);
                    args.putDouble("pickupLng", originLng);
                    args.putString("pickupAddr", binding.etOrigin.getText().toString());
                }
                if (destLat != 0 || destLng != 0) {
                    args.putDouble("dropLat", destLat);
                    args.putDouble("dropLng", destLng);
                    args.putString("dropAddr", binding.etDestination.getText().toString());
                }

                androidx.navigation.Navigation.findNavController(view)
                        .navigate(R.id.action_route_to_offer_ride, args);
            });
        }
    }

    private void showCreateTripDialog(String originTitle, String destTitle) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Offer a Ride");

        android.widget.LinearLayout layout = new android.widget.LinearLayout(requireContext());
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(50, 20, 50, 20);

        final EditText etPrice = new EditText(requireContext());
        etPrice.setHint("Price per seat (e.g. 150)");
        etPrice.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        layout.addView(etPrice);

        final EditText etSeats = new EditText(requireContext());
        etSeats.setHint("Seats available (e.g. 3)");
        etSeats.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        layout.addView(etSeats);

        builder.setView(layout);

        builder.setPositiveButton("Create Route", (dialog, which) -> {
            String priceStr = etPrice.getText().toString().trim();
            String seatsStr = etSeats.getText().toString().trim();

            if (priceStr.isEmpty() || seatsStr.isEmpty()) {
                Toast.makeText(requireContext(), "Please enter price and seats", Toast.LENGTH_SHORT).show();
                return;
            }

            java.util.Map<String, Object> req = new java.util.HashMap<>();
            req.put("originAddress", originTitle);
            req.put("originLat", originLat);
            req.put("originLng", originLng);
            req.put("destAddress", destTitle);
            req.put("destLat", destLat);
            req.put("destLng", destLng);
            req.put("pricePerSeat", Double.parseDouble(priceStr));
            req.put("seatsAvailable", Integer.parseInt(seatsStr));

            // Default departure to 2 hours from now
            req.put("departureTime", java.time.LocalDateTime.now().plusHours(2).withNano(0).toString());

            viewModel.createTrip(req);
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void setupResultsList() {
        adapter = new TripResultAdapter(trip -> {
            Bundle args = new Bundle();
            args.putString("tripId", trip.id);
            // Navigate to trip detail
            try {
                androidx.navigation.Navigation.findNavController(requireView())
                        .navigate(R.id.navigation_trip_detail, args);
            } catch (Exception e) {
                // Fallback — navigation destination may not exist yet
                Toast.makeText(requireContext(), "Ride detail coming soon", Toast.LENGTH_SHORT).show();
            }
        });

        binding.rvTripResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvTripResults.setAdapter(adapter);
    }

    private void setupSearchInputs() {
        // Origin tap → Places search
        binding.etOrigin.setOnClickListener(v -> launchPlacesAutocomplete(true));

        // Destination tap → Places search
        binding.etDestination.setOnClickListener(v -> launchPlacesAutocomplete(false));
        binding.btnPinOrigin.setOnClickListener(v -> setPinMode(true));
        binding.btnPinDestination.setOnClickListener(v -> setPinMode(false));
        setPinMode(true);

        // Date tap → DatePicker
        binding.dateContainer.setOnClickListener(v -> {
            com.google.android.material.datepicker.MaterialDatePicker<Long> datePicker =
                    com.google.android.material.datepicker.MaterialDatePicker.Builder.datePicker()
                            .setTitleText("Select travel date")
                            .setSelection(com.google.android.material.datepicker.MaterialDatePicker.todayInUtcMilliseconds())
                            .build();
            datePicker.addOnPositiveButtonClickListener(selection -> {
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
                binding.tvDate.setText(sdf.format(new java.util.Date(selection)));
            });
            datePicker.show(getParentFragmentManager(), "DATE_PICKER");
        });

        // Search button
        binding.btnSearchTrips.setOnClickListener(v -> {
            if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
                Toast.makeText(requireContext(), "Reconnect to search routes.", Toast.LENGTH_SHORT).show();
                return;
            }
            String origin = binding.etOrigin.getText().toString().trim();
            String dest = binding.etDestination.getText().toString().trim();

            if (origin.isEmpty() || dest.isEmpty()) {
                Toast.makeText(requireContext(),
                        "Please select both origin and destination", Toast.LENGTH_SHORT).show();
                return;
            }

            viewModel.searchTrips(originLat, originLng, destLat, destLng);
            viewModel.fetchRoute(originLat, originLng, destLat, destLng);
        });
    }

    private void launchPlacesAutocomplete(boolean isOrigin) {
        this.isSelectingOrigin = isOrigin;
        java.util.List<Place.Field> fields = java.util.Arrays.asList(
                Place.Field.ID, Place.Field.NAME, Place.Field.LAT_LNG, Place.Field.ADDRESS);
        Intent intent = new Autocomplete.IntentBuilder(AutocompleteActivityMode.OVERLAY, fields)
                .setCountry("IN")
                .build(requireContext());
        placesLauncher.launch(intent);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);

        // Single-tap: place pin in current mode (Uber-style instant)
        googleMap.setOnMapClickListener(this::handleMapTap);

        // Long-press: backward compatibility
        googleMap.setOnMapLongClickListener(this::handleMapLongPress);

        // Default to India
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(20.5937, 78.9629), 5f));
    }

    /**
     * Single-tap on map — places a pin instantly (Uber-style).
     */
    private void handleMapTap(LatLng latLng) {
        if (isSelectingOrigin) {
            originLat = latLng.latitude;
            originLng = latLng.longitude;
            updateMapMarker(latLng, "Origin", true);
            reverseGeocodeAndFill(latLng, true);
        } else {
            destLat = latLng.latitude;
            destLng = latLng.longitude;
            updateMapMarker(latLng, "Destination", false);
            reverseGeocodeAndFill(latLng, false);
        }
        updatePinnedSummary();
    }

    /**
     * Launch full-screen map activity with current pin data.
     */
    private void launchFullScreenMap() {
        Intent intent = new Intent(requireContext(), FullScreenMapActivity.class);
        if (originLat != 0 || originLng != 0) {
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_PICKUP_LAT, originLat);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_PICKUP_LNG, originLng);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_PICKUP_ADDR, binding.etOrigin.getText().toString());
        }
        if (destLat != 0 || destLng != 0) {
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_DROP_LAT, destLat);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_DROP_LNG, destLng);
            intent.putExtra(FullScreenMapActivity.EXTRA_INIT_DROP_ADDR, binding.etDestination.getText().toString());
        }
        fullScreenMapLauncher.launch(intent);
    }

    /**
     * Reverse-geocode a location and fill the From/To text field.
     */
    private void reverseGeocodeAndFill(LatLng latLng, boolean isOrigin) {
        String coordLabel = formatPinnedLabel(isOrigin ? "From" : "To", latLng);
        if (isOrigin) {
            binding.etOrigin.setText(coordLabel);
        } else {
            binding.etDestination.setText(coordLabel);
        }

        NominatimApiClient.getApi()
                .searchPlaces(latLng.latitude + "," + latLng.longitude, "json", 1, 1)
                .enqueue(new Callback<JsonArray>() {
                    @Override
                    public void onResponse(Call<JsonArray> call, Response<JsonArray> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().size() > 0) {
                            JsonObject first = response.body().get(0).getAsJsonObject();
                            if (first.has("display_name")) {
                                String displayName = first.get("display_name").getAsString();
                                String shortAddr = shortenAddress(displayName);
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (isOrigin) {
                                            binding.etOrigin.setText(shortAddr);
                                        } else {
                                            binding.etDestination.setText(shortAddr);
                                        }
                                    });
                                }
                            }
                        }
                    }

                    @Override
                    public void onFailure(Call<JsonArray> call, Throwable t) {
                        // Keep coord label
                    }
                });
    }

    private String shortenAddress(String displayName) {
        String[] parts = displayName.split(",");
        if (parts.length <= 3) return displayName.trim();
        return (parts[0].trim() + ", " + parts[1].trim() + ", " + parts[2].trim());
    }

    private void setPinMode(boolean originMode) {
        isSelectingOrigin = originMode;
        binding.btnPinOrigin.setStrokeColorResource(originMode ? R.color.primary_accent : R.color.glass_border);
        binding.btnPinOrigin.setTextColor(requireContext().getColor(originMode ? R.color.primary_accent : R.color.text_primary));
        binding.btnPinDestination.setStrokeColorResource(originMode ? R.color.glass_border : R.color.primary_accent);
        binding.btnPinDestination.setTextColor(requireContext().getColor(originMode ? R.color.text_primary : R.color.primary_accent));
        binding.tvMapHint.setText(originMode
                ? "Tap map to set pickup · Long press for precision"
                : "Tap map to set destination · Long press for precision");
    }

    private void handleMapLongPress(LatLng latLng) {
        if (isSelectingOrigin) {
            originLat = latLng.latitude;
            originLng = latLng.longitude;
            binding.etOrigin.setText(formatPinnedLabel("From", latLng));
            updateMapMarker(latLng, "Origin pin", true);
        } else {
            destLat = latLng.latitude;
            destLng = latLng.longitude;
            binding.etDestination.setText(formatPinnedLabel("To", latLng));
            updateMapMarker(latLng, "Destination pin", false);
        }
        updatePinnedSummary();
        reverseGeocodeAndFill(latLng, isSelectingOrigin);
        Toast.makeText(requireContext(), isSelectingOrigin ? "Origin pin saved" : "Destination pin saved", Toast.LENGTH_SHORT).show();
    }

    private String formatPinnedLabel(String prefix, LatLng latLng) {
        return String.format(Locale.US, "%s: %.5f, %.5f", prefix, latLng.latitude, latLng.longitude);
    }

    private void updatePinnedSummary() {
        boolean hasOrigin = originLat != 0 || originLng != 0;
        boolean hasDestination = destLat != 0 || destLng != 0;
        if (!hasOrigin && !hasDestination) {
            binding.tvPinnedCoords.setText("No pinned coordinates yet");
            return;
        }

        StringBuilder builder = new StringBuilder();
        if (hasOrigin) {
            builder.append(String.format(Locale.US, "From %.5f, %.5f", originLat, originLng));
        }
        if (hasDestination) {
            if (builder.length() > 0) {
                builder.append("  |  ");
            }
            builder.append(String.format(Locale.US, "To %.5f, %.5f", destLat, destLng));
        }
        binding.tvPinnedCoords.setText(builder.toString());
    }

    private void updateMapMarker(LatLng latLng, String title, boolean isOrigin) {
        if (googleMap == null) return;

        if (isOrigin) {
            if (originMarker != null) originMarker.remove();
            originMarker = googleMap.addMarker(new MarkerOptions().position(latLng).title(title));
        } else {
            if (destMarker != null) destMarker.remove();
            destMarker = googleMap.addMarker(new MarkerOptions().position(latLng).title(title));
        }

        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 12f));
    }

    private void observeData() {
        viewModel.getTrips().observe(getViewLifecycleOwner(), trips -> {
            adapter.submitList(trips);
            if (trips.isEmpty()) {
                binding.tvResultsCount.setText("No routes found");
            } else {
                binding.tvResultsCount.setText(trips.size() + " routes found");
            }
        });

        viewModel.getRoutePolyline().observe(getViewLifecycleOwner(), latLngs -> {
            if (googleMap == null || latLngs == null || latLngs.isEmpty()) return;

            if (currentRoutePolyline != null) {
                currentRoutePolyline.remove();
            }

            PolylineOptions polylineOptions = new PolylineOptions()
                    .addAll(latLngs)
                    .color(requireContext().getColor(R.color.primary_accent))
                    .width(12f);

            currentRoutePolyline = googleMap.addPolyline(polylineOptions);
        });

        viewModel.isLoading().observe(getViewLifecycleOwner(), loading -> {
            if (loading) {
                binding.shimmerViewContainer.startShimmer();
                binding.shimmerViewContainer.setVisibility(View.VISIBLE);
                binding.rvTripResults.setVisibility(View.GONE);
            } else {
                binding.shimmerViewContainer.stopShimmer();
                binding.shimmerViewContainer.setVisibility(View.GONE);
                binding.rvTripResults.setVisibility(View.VISIBLE);
            }
            binding.btnSearchTrips.setEnabled(!loading);
        });

        viewModel.getError().observe(getViewLifecycleOwner(), error -> {
            if (error != null)
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
