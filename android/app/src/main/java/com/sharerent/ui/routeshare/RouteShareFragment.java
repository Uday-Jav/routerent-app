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
 * RouteShareFragment — Clean route search interface
 *
 * Features:
 * - Earnings hero banner with average trip earnings
 * - From / To / Date route inputs with Nominatim search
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
                String origin = binding.etOrigin.getText().toString().trim();
                String dest = binding.etDestination.getText().toString().trim();

                if (origin.isEmpty() || dest.isEmpty()) {
                    Toast.makeText(requireContext(), "Please select Origin and Destination first", Toast.LENGTH_SHORT)
                            .show();
                    return;
                }

                showCreateTripDialog(origin, dest);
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
            // navigate to trip detail / booking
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

        // Date tap → TODO: DatePicker
        binding.dateContainer.setOnClickListener(v -> {
            binding.tvDate.setText("Today");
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
        googleMap.setOnMapLongClickListener(this::handleMapLongPress);
        // Default to India
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(20.5937, 78.9629), 5f));
    }

    private void setPinMode(boolean originMode) {
        isSelectingOrigin = originMode;
        binding.btnPinOrigin.setStrokeColorResource(originMode ? R.color.primary_accent : R.color.glass_border);
        binding.btnPinOrigin.setTextColor(requireContext().getColor(originMode ? R.color.primary_accent : R.color.text_primary));
        binding.btnPinDestination.setStrokeColorResource(originMode ? R.color.glass_border : R.color.primary_accent);
        binding.btnPinDestination.setTextColor(requireContext().getColor(originMode ? R.color.text_primary : R.color.primary_accent));
        binding.tvMapHint.setText(originMode
                ? "Long press the map to set the pickup pin."
                : "Long press the map to set the destination pin.");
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
            binding.tvResultsCount.setText(trips.size() + " routes found");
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
