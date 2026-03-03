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
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sharerent.R;
import com.sharerent.databinding.FragmentRouteShareBinding;
import com.sharerent.data.remote.NominatimApiClient;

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
public class RouteShareFragment extends Fragment {

    private FragmentRouteShareBinding binding;
    private RouteShareViewModel viewModel;
    private TripResultAdapter adapter;

    private double originLat, originLng;
    private double destLat, destLng;
    private MapView mapView;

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

        // Required setup for osmdroid
        Configuration.getInstance().load(requireContext(),
                requireActivity().getSharedPreferences("osmdroid", 0));

        mapView = binding.mapView;
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(5.0);
        mapView.getController().setCenter(new GeoPoint(20.5937, 78.9629)); // India Center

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
        // Origin tap → search dialog
        binding.etOrigin.setOnClickListener(v -> showNominatimSearchDialog(true));

        // Destination tap → search dialog
        binding.etDestination.setOnClickListener(v -> showNominatimSearchDialog(false));

        // Date tap → TODO: DatePicker
        binding.dateContainer.setOnClickListener(v -> {
            binding.tvDate.setText("Today");
        });

        // Search button
        binding.btnSearchTrips.setOnClickListener(v -> {
            String origin = binding.etOrigin.getText().toString().trim();
            String dest = binding.etDestination.getText().toString().trim();

            if (origin.isEmpty() || dest.isEmpty()) {
                Toast.makeText(requireContext(),
                        "Please select both origin and destination", Toast.LENGTH_SHORT).show();
                return;
            }

            viewModel.searchTrips(originLat, originLng, destLat, destLng);
        });
    }

    private void showNominatimSearchDialog(boolean isOrigin) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle(isOrigin ? "Search Origin" : "Search Destination");

        final EditText input = new EditText(requireContext());
        input.setHint("Type location name...");
        input.setPadding(32, 32, 32, 32);
        builder.setView(input);

        builder.setPositiveButton("Search", (dialog, which) -> {
            String q = input.getText().toString();
            searchPlaceWithNominatim(q, isOrigin);
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void searchPlaceWithNominatim(String query, boolean isOrigin) {
        NominatimApiClient.getApi().searchPlaces(query, "json", 1, 1).enqueue(new Callback<JsonArray>() {
            @Override
            public void onResponse(Call<JsonArray> call, Response<JsonArray> response) {
                if (response.isSuccessful() && response.body() != null && response.body().size() > 0) {
                    JsonObject place = response.body().get(0).getAsJsonObject();
                    String name = place.get("display_name").getAsString();
                    double lat = place.get("lat").getAsDouble();
                    double lon = place.get("lon").getAsDouble();

                    if (isOrigin) {
                        originLat = lat;
                        originLng = lon;
                        binding.etOrigin.setText(name);
                        updateMapMarker(lat, lon, "Origin: " + name, true);
                    } else {
                        destLat = lat;
                        destLng = lon;
                        binding.etDestination.setText(name);
                        updateMapMarker(lat, lon, "Destination: " + name, false);
                    }
                } else {
                    Toast.makeText(requireContext(), "Location not found", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<JsonArray> call, Throwable t) {
                Toast.makeText(requireContext(), "Search failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateMapMarker(double lat, double lon, String title, boolean isOrigin) {
        GeoPoint point = new GeoPoint(lat, lon);

        // Find existing marker of this type OR create new one
        Marker markerToUpdate = null;
        for (org.osmdroid.views.overlay.Overlay overlay : mapView.getOverlays()) {
            if (overlay instanceof Marker) {
                Marker m = (Marker) overlay;
                if ((isOrigin && m.getTitle().startsWith("Origin")) ||
                        (!isOrigin && m.getTitle().startsWith("Destination"))) {
                    markerToUpdate = m;
                    break;
                }
            }
        }

        if (markerToUpdate == null) {
            markerToUpdate = new Marker(mapView);
            mapView.getOverlays().add(markerToUpdate);
        }

        markerToUpdate.setPosition(point);
        markerToUpdate.setTitle(title);
        markerToUpdate.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

        mapView.getController().animateTo(point);
        mapView.getController().setZoom(12.0);
        mapView.invalidate();
    }

    private void observeData() {
        viewModel.getTrips().observe(getViewLifecycleOwner(), trips -> {
            adapter.submitList(trips);
            binding.tvResultsCount.setText(trips.size() + " routes found");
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
    public void onResume() {
        super.onResume();
        if (mapView != null)
            mapView.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mapView != null)
            mapView.onPause();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
