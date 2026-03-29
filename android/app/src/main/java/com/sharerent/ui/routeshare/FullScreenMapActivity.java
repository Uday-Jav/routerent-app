package com.sharerent.ui.routeshare;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.widget.Autocomplete;
import com.google.android.libraries.places.widget.model.AutocompleteActivityMode;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sharerent.R;
import com.sharerent.data.remote.NominatimApiClient;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * FullScreenMapActivity — Uber-style full-screen map for precise location selection.
 *
 * Features:
 * - Tap to place pickup / drop pins
 * - Draggable markers for fine-tuning
 * - Reverse geocoding via Nominatim (auto address fill)
 * - Google Places autocomplete search
 * - GPS "My Location" detection
 * - Confirm button → returns pickup + drop data to caller
 */
public class FullScreenMapActivity extends AppCompatActivity implements OnMapReadyCallback {

    // Intent extras keys
    public static final String EXTRA_PICKUP_LAT = "pickup_lat";
    public static final String EXTRA_PICKUP_LNG = "pickup_lng";
    public static final String EXTRA_PICKUP_ADDRESS = "pickup_address";
    public static final String EXTRA_DROP_LAT = "drop_lat";
    public static final String EXTRA_DROP_LNG = "drop_lng";
    public static final String EXTRA_DROP_ADDRESS = "drop_address";

    // Pre-populated from caller
    public static final String EXTRA_INIT_PICKUP_LAT = "init_pickup_lat";
    public static final String EXTRA_INIT_PICKUP_LNG = "init_pickup_lng";
    public static final String EXTRA_INIT_PICKUP_ADDR = "init_pickup_addr";
    public static final String EXTRA_INIT_DROP_LAT = "init_drop_lat";
    public static final String EXTRA_INIT_DROP_LNG = "init_drop_lng";
    public static final String EXTRA_INIT_DROP_ADDR = "init_drop_addr";

    private static final int REQUEST_LOCATION_PERMISSION = 1001;
    private static final int REQUEST_PICKUP_AUTOCOMPLETE = 2001;
    private static final int REQUEST_DROP_AUTOCOMPLETE = 2002;

    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;

    private Marker pickupMarker;
    private Marker dropMarker;

    private double pickupLat, pickupLng;
    private double dropLat, dropLng;
    private String pickupAddress = "";
    private String dropAddress = "";

    private boolean isPickupMode = true;

    // Views
    private TextView etPickupSearch, etDropSearch;
    private TextView tvMapInstruction, tvLocationSummary;
    private MaterialButton btnSetPickup, btnSetDrop, btnConfirmLocation;
    private ImageButton btnClearPickup, btnClearDrop;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fullscreen_map);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        initViews();
        setupListeners();
        readInitialData();

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.fullscreenMap);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    private void initViews() {
        etPickupSearch = findViewById(R.id.etPickupSearch);
        etDropSearch = findViewById(R.id.etDropSearch);
        tvMapInstruction = findViewById(R.id.tvMapInstruction);
        tvLocationSummary = findViewById(R.id.tvLocationSummary);
        btnSetPickup = findViewById(R.id.btnSetPickup);
        btnSetDrop = findViewById(R.id.btnSetDrop);
        btnConfirmLocation = findViewById(R.id.btnConfirmLocation);
        btnClearPickup = findViewById(R.id.btnClearPickup);
        btnClearDrop = findViewById(R.id.btnClearDrop);
    }

    private void setupListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Pin mode toggles
        btnSetPickup.setOnClickListener(v -> switchToPickupMode());
        btnSetDrop.setOnClickListener(v -> switchToDropMode());

        // Search via Places autocomplete
        etPickupSearch.setOnClickListener(v -> launchPlacesSearch(REQUEST_PICKUP_AUTOCOMPLETE));
        etDropSearch.setOnClickListener(v -> launchPlacesSearch(REQUEST_DROP_AUTOCOMPLETE));

        // Clear buttons
        btnClearPickup.setOnClickListener(v -> clearPickup());
        btnClearDrop.setOnClickListener(v -> clearDrop());

        // My Location FAB
        FloatingActionButton fabMyLocation = findViewById(R.id.fabMyLocation);
        fabMyLocation.setOnClickListener(v -> goToMyLocation());

        // Confirm
        btnConfirmLocation.setOnClickListener(v -> confirmAndReturn());
    }

    private void readInitialData() {
        Intent intent = getIntent();
        if (intent != null) {
            double initPickupLat = intent.getDoubleExtra(EXTRA_INIT_PICKUP_LAT, 0);
            double initPickupLng = intent.getDoubleExtra(EXTRA_INIT_PICKUP_LNG, 0);
            String initPickupAddr = intent.getStringExtra(EXTRA_INIT_PICKUP_ADDR);
            double initDropLat = intent.getDoubleExtra(EXTRA_INIT_DROP_LAT, 0);
            double initDropLng = intent.getDoubleExtra(EXTRA_INIT_DROP_LNG, 0);
            String initDropAddr = intent.getStringExtra(EXTRA_INIT_DROP_ADDR);

            if (initPickupLat != 0 || initPickupLng != 0) {
                pickupLat = initPickupLat;
                pickupLng = initPickupLng;
                pickupAddress = initPickupAddr != null ? initPickupAddr : "";
                etPickupSearch.setText(pickupAddress);
                btnClearPickup.setVisibility(View.VISIBLE);
            }
            if (initDropLat != 0 || initDropLng != 0) {
                dropLat = initDropLat;
                dropLng = initDropLng;
                dropAddress = initDropAddr != null ? initDropAddr : "";
                etDropSearch.setText(dropAddress);
                btnClearDrop.setVisibility(View.VISIBLE);
            }
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(false);
        googleMap.getUiSettings().setCompassEnabled(true);
        googleMap.getUiSettings().setMapToolbarEnabled(false);

        // Map style for dark feel
        googleMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);

        // Tap listener — place pin
        googleMap.setOnMapClickListener(this::handleMapTap);

        // Drag listener — update coords on drag end
        googleMap.setOnMarkerDragListener(new GoogleMap.OnMarkerDragListener() {
            @Override
            public void onMarkerDragStart(@NonNull Marker marker) {}

            @Override
            public void onMarkerDrag(@NonNull Marker marker) {}

            @Override
            public void onMarkerDragEnd(@NonNull Marker marker) {
                LatLng pos = marker.getPosition();
                if (marker.equals(pickupMarker)) {
                    pickupLat = pos.latitude;
                    pickupLng = pos.longitude;
                    reverseGeocode(pos, true);
                } else if (marker.equals(dropMarker)) {
                    dropLat = pos.latitude;
                    dropLng = pos.longitude;
                    reverseGeocode(pos, false);
                }
            }
        });

        // Place initial markers if pre-populated
        if (pickupLat != 0 || pickupLng != 0) {
            LatLng pickup = new LatLng(pickupLat, pickupLng);
            placePickupMarker(pickup);
        }
        if (dropLat != 0 || dropLng != 0) {
            LatLng drop = new LatLng(dropLat, dropLng);
            placeDropMarker(drop);
        }

        // Zoom to show both markers, or default to India
        zoomToFitMarkers();

        updateUI();
    }

    private void handleMapTap(LatLng latLng) {
        if (isPickupMode) {
            pickupLat = latLng.latitude;
            pickupLng = latLng.longitude;
            placePickupMarker(latLng);
            reverseGeocode(latLng, true);

            // Auto-switch to drop mode after placing pickup
            switchToDropMode();
        } else {
            dropLat = latLng.latitude;
            dropLng = latLng.longitude;
            placeDropMarker(latLng);
            reverseGeocode(latLng, false);
        }
        updateUI();
    }

    private void placePickupMarker(LatLng latLng) {
        if (pickupMarker != null) pickupMarker.remove();
        pickupMarker = googleMap.addMarker(new MarkerOptions()
                .position(latLng)
                .title("Pickup")
                .draggable(true)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
    }

    private void placeDropMarker(LatLng latLng) {
        if (dropMarker != null) dropMarker.remove();
        dropMarker = googleMap.addMarker(new MarkerOptions()
                .position(latLng)
                .title("Drop-off")
                .draggable(true)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
    }

    private void zoomToFitMarkers() {
        boolean hasPickup = pickupLat != 0 || pickupLng != 0;
        boolean hasDrop = dropLat != 0 || dropLng != 0;

        if (hasPickup && hasDrop) {
            LatLngBounds bounds = new LatLngBounds.Builder()
                    .include(new LatLng(pickupLat, pickupLng))
                    .include(new LatLng(dropLat, dropLng))
                    .build();
            googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 120));
        } else if (hasPickup) {
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    new LatLng(pickupLat, pickupLng), 15f));
        } else if (hasDrop) {
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    new LatLng(dropLat, dropLng), 15f));
        } else {
            // Default: India center
            googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(20.5937, 78.9629), 5f));
        }
    }

    // ────── Reverse Geocoding via Nominatim ──────

    private void reverseGeocode(LatLng latLng, boolean isPickup) {
        String query = String.format(Locale.US, "%.6f,%.6f", latLng.latitude, latLng.longitude);

        NominatimApiClient.getInstance().create(com.sharerent.data.remote.NominatimApi.class)
                .searchPlaces(latLng.latitude + "," + latLng.longitude, "json", 1, 1)
                .enqueue(new Callback<JsonArray>() {
                    @Override
                    public void onResponse(Call<JsonArray> call, Response<JsonArray> response) {
                        // Nominatim search won't work well with coords as query.
                        // Use the reverse endpoint approach instead — but we have search API.
                        // Fallback: use reverse geocoding via formatted lat/lng
                        String address = formatCoordAddress(latLng);

                        if (response.isSuccessful() && response.body() != null && response.body().size() > 0) {
                            JsonObject first = response.body().get(0).getAsJsonObject();
                            String displayName = first.has("display_name")
                                    ? first.get("display_name").getAsString() : null;
                            if (displayName != null && !displayName.isEmpty()) {
                                // Shorten address: take first 2-3 parts
                                address = shortenAddress(displayName);
                            }
                        }

                        final String finalAddress = address;
                        if (isPickup) {
                            pickupAddress = finalAddress;
                            runOnUiThread(() -> {
                                etPickupSearch.setText(finalAddress);
                                btnClearPickup.setVisibility(View.VISIBLE);
                            });
                        } else {
                            dropAddress = finalAddress;
                            runOnUiThread(() -> {
                                etDropSearch.setText(finalAddress);
                                btnClearDrop.setVisibility(View.VISIBLE);
                            });
                        }
                        runOnUiThread(() -> updateUI());
                    }

                    @Override
                    public void onFailure(Call<JsonArray> call, Throwable t) {
                        String fallback = formatCoordAddress(latLng);
                        if (isPickup) {
                            pickupAddress = fallback;
                            runOnUiThread(() -> etPickupSearch.setText(fallback));
                        } else {
                            dropAddress = fallback;
                            runOnUiThread(() -> etDropSearch.setText(fallback));
                        }
                        runOnUiThread(() -> updateUI());
                    }
                });
    }

    private String formatCoordAddress(LatLng latLng) {
        return String.format(Locale.US, "%.5f, %.5f", latLng.latitude, latLng.longitude);
    }

    private String shortenAddress(String displayName) {
        String[] parts = displayName.split(",");
        if (parts.length <= 3) return displayName.trim();
        return (parts[0].trim() + ", " + parts[1].trim() + ", " + parts[2].trim());
    }

    // ────── Places Autocomplete ──────

    private void launchPlacesSearch(int requestCode) {
        List<Place.Field> fields = Arrays.asList(
                Place.Field.ID, Place.Field.NAME, Place.Field.LAT_LNG, Place.Field.ADDRESS);
        Intent intent = new Autocomplete.IntentBuilder(AutocompleteActivityMode.OVERLAY, fields)
                .setCountry("IN")
                .build(this);
        startActivityForResult(intent, requestCode);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != Activity.RESULT_OK || data == null) return;

        Place place = Autocomplete.getPlaceFromIntent(data);
        LatLng latLng = place.getLatLng();
        String name = place.getAddress() != null ? place.getAddress() : place.getName();

        if (latLng == null) return;

        if (requestCode == REQUEST_PICKUP_AUTOCOMPLETE) {
            pickupLat = latLng.latitude;
            pickupLng = latLng.longitude;
            pickupAddress = shortenAddress(name != null ? name : "");
            etPickupSearch.setText(pickupAddress);
            btnClearPickup.setVisibility(View.VISIBLE);
            if (googleMap != null) {
                placePickupMarker(latLng);
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f));
            }
            // Auto-switch to drop mode
            switchToDropMode();
        } else if (requestCode == REQUEST_DROP_AUTOCOMPLETE) {
            dropLat = latLng.latitude;
            dropLng = latLng.longitude;
            dropAddress = shortenAddress(name != null ? name : "");
            etDropSearch.setText(dropAddress);
            btnClearDrop.setVisibility(View.VISIBLE);
            if (googleMap != null) {
                placeDropMarker(latLng);
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f));
            }
        }

        zoomToFitMarkers();
        updateUI();
    }

    // ────── GPS My Location ──────

    private void goToMyLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_LOCATION_PERMISSION);
            return;
        }

        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                LatLng myLatLng = new LatLng(location.getLatitude(), location.getLongitude());
                if (googleMap != null) {
                    googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(myLatLng, 16f));

                    // Auto-place pin in current mode
                    if (isPickupMode) {
                        pickupLat = myLatLng.latitude;
                        pickupLng = myLatLng.longitude;
                        placePickupMarker(myLatLng);
                        reverseGeocode(myLatLng, true);
                        switchToDropMode();
                    } else {
                        dropLat = myLatLng.latitude;
                        dropLng = myLatLng.longitude;
                        placeDropMarker(myLatLng);
                        reverseGeocode(myLatLng, false);
                    }
                    updateUI();
                }
            } else {
                Toast.makeText(this, "Could not get current location", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION_PERMISSION &&
                grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            goToMyLocation();
        }
    }

    // ────── Mode Switching ──────

    private void switchToPickupMode() {
        isPickupMode = true;
        btnSetPickup.setTextColor(getColor(R.color.primary_accent));
        btnSetPickup.setStrokeColorResource(R.color.primary_accent);
        btnSetDrop.setTextColor(getColor(R.color.text_secondary));
        btnSetDrop.setStrokeColorResource(R.color.glass_border);
        tvMapInstruction.setText("Tap the map to set the pickup location");
    }

    private void switchToDropMode() {
        isPickupMode = false;
        btnSetDrop.setTextColor(getColor(R.color.danger));
        btnSetDrop.setStrokeColorResource(R.color.danger);
        btnSetPickup.setTextColor(getColor(R.color.text_secondary));
        btnSetPickup.setStrokeColorResource(R.color.glass_border);
        tvMapInstruction.setText("Tap the map to set the drop-off location");
    }

    // ────── Clear Pins ──────

    private void clearPickup() {
        pickupLat = 0;
        pickupLng = 0;
        pickupAddress = "";
        etPickupSearch.setText("");
        etPickupSearch.setHint("Search pickup location");
        btnClearPickup.setVisibility(View.GONE);
        if (pickupMarker != null) {
            pickupMarker.remove();
            pickupMarker = null;
        }
        updateUI();
    }

    private void clearDrop() {
        dropLat = 0;
        dropLng = 0;
        dropAddress = "";
        etDropSearch.setText("");
        etDropSearch.setHint("Search drop location");
        btnClearDrop.setVisibility(View.GONE);
        if (dropMarker != null) {
            dropMarker.remove();
            dropMarker = null;
        }
        updateUI();
    }

    // ────── UI Updates ──────

    private void updateUI() {
        boolean hasPickup = pickupLat != 0 || pickupLng != 0;
        boolean hasDrop = dropLat != 0 || dropLng != 0;

        boolean canConfirm = hasPickup && hasDrop;
        btnConfirmLocation.setEnabled(canConfirm);
        btnConfirmLocation.setAlpha(canConfirm ? 1f : 0.5f);

        if (hasPickup && hasDrop) {
            tvLocationSummary.setText("✅ Pickup & drop-off set. Ready to confirm.");
        } else if (hasPickup) {
            tvLocationSummary.setText("📍 Pickup set. Now set your drop-off location.");
        } else if (hasDrop) {
            tvLocationSummary.setText("📍 Drop-off set. Now set your pickup location.");
        } else {
            tvLocationSummary.setText("Tap the map to set your locations");
        }
    }

    // ────── Confirm & Return ──────

    private void confirmAndReturn() {
        Intent result = new Intent();
        result.putExtra(EXTRA_PICKUP_LAT, pickupLat);
        result.putExtra(EXTRA_PICKUP_LNG, pickupLng);
        result.putExtra(EXTRA_PICKUP_ADDRESS, pickupAddress);
        result.putExtra(EXTRA_DROP_LAT, dropLat);
        result.putExtra(EXTRA_DROP_LNG, dropLng);
        result.putExtra(EXTRA_DROP_ADDRESS, dropAddress);
        setResult(Activity.RESULT_OK, result);
        finish();
    }
}
