package com.sharerent.ui.home;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.sharerent.R;
import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * AddItemFragment — List an item for rent.
 * Calls POST /api/v1/items/simple to create the item on the backend.
 */
public class AddItemFragment extends Fragment {

    private final List<Uri> selectedImages = new ArrayList<>();
    private ImageAdapter imageAdapter;

    private static final int MAX_IMAGES = 5;

    // Modern PhotoPicker (no permission needed on Android 13+)
    private final ActivityResultLauncher<PickVisualMediaRequest> pickMedia = registerForActivityResult(
            new ActivityResultContracts.PickMultipleVisualMedia(MAX_IMAGES),
            uris -> {
                if (uris != null && !uris.isEmpty()) {
                    int remaining = MAX_IMAGES - selectedImages.size();
                    for (int i = 0; i < Math.min(uris.size(), remaining); i++) {
                        selectedImages.add(uris.get(i));
                    }
                    imageAdapter.notifyDataSetChanged();
                    if (uris.size() > remaining) {
                        Toast.makeText(requireContext(),
                                "Max " + MAX_IMAGES + " photos allowed",
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_add_item, container, false);

        setupImagePicker(v);
        setupCategorySpinner(v);
        setupSubmit(v);

        return v;
    }

    private void setupImagePicker(View v) {
        RecyclerView rvImages = v.findViewById(R.id.rvImages);
        imageAdapter = new ImageAdapter();
        rvImages.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        rvImages.setAdapter(imageAdapter);

        v.findViewById(R.id.btnPickImages).setOnClickListener(click -> {
            if (selectedImages.size() >= MAX_IMAGES) {
                Toast.makeText(requireContext(),
                        "Max " + MAX_IMAGES + " photos. Remove one to add more.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            pickMedia.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });
    }

    private void setupCategorySpinner(View v) {
        Spinner spinner = v.findViewById(R.id.spinnerCategory);
        String[] categories = { "BIKE", "CAR", "SCOOTER", "ROOM", "LAPTOP", "CAMERA",
                "TOOL", "SPORTS_EQUIPMENT", "ELECTRONICS", "OTHER" };
        String[] displayNames = { "Bike", "Car", "Scooter", "Room", "Laptop", "Camera",
                "Tools", "Sports Equipment", "Electronics", "Other" };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, displayNames);
        spinner.setAdapter(adapter);
        spinner.setTag(categories); // store enum values for lookup
    }

    private void setupSubmit(View v) {
        EditText etItemName = v.findViewById(R.id.etItemName);
        EditText etDescription = v.findViewById(R.id.etDescription);
        EditText etPrice = v.findViewById(R.id.etPrice);
        EditText etDeposit = v.findViewById(R.id.etDeposit);
        EditText etDuration = v.findViewById(R.id.etDuration);
        Spinner spinnerCategory = v.findViewById(R.id.spinnerCategory);
        Button btnSubmit = v.findViewById(R.id.btnSubmitRent);

        btnSubmit.setOnClickListener(click -> {
            String name = etItemName.getText().toString().trim();
            String description = etDescription.getText().toString().trim();
            String price = etPrice.getText().toString().trim();
            String deposit = etDeposit.getText().toString().trim();
            String duration = etDuration.getText().toString().trim();

            if (name.isEmpty() || price.isEmpty()) {
                Toast.makeText(requireContext(), "Please fill title and price",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            if (name.length() < 5) {
                Toast.makeText(requireContext(), "Title must be at least 5 characters",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            // Get category enum value
            String[] categories = (String[]) spinnerCategory.getTag();
            String category = categories[spinnerCategory.getSelectedItemPosition()];

            // Build request body
            Map<String, Object> request = new HashMap<>();
            request.put("title", name);
            request.put("description", description.isEmpty() ? name : description);
            request.put("category", category);
            request.put("pricePerDay", price);
            request.put("depositAmount", deposit.isEmpty() ? "0" : deposit);
            // Fetch actual location if permission granted, otherwise fallback to Delhi
            double lat = 28.7041;
            double lng = 77.1025;
            String address = "New Delhi, Delhi, India";

            try {
                if (requireContext().checkSelfPermission(
                        android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        ||
                        requireContext().checkSelfPermission(
                                android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    android.location.LocationManager lm = (android.location.LocationManager) requireContext()
                            .getSystemService(android.content.Context.LOCATION_SERVICE);
                    android.location.Location loc = lm
                            .getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                    if (loc == null) {
                        loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                    }
                    if (loc != null) {
                        lat = loc.getLatitude();
                        lng = loc.getLongitude();
                        address = "Current Location"; // Or reverse geocode if needed
                    }
                }
            } catch (Exception e) {
                // ignore and use fallback
            }

            request.put("locationLat", lat);
            request.put("locationLng", lng);
            request.put("locationAddress", address);

            if (!duration.isEmpty()) {
                request.put("maxDuration", duration);
            }

            // Disable button to prevent double submit
            btnSubmit.setEnabled(false);
            btnSubmit.setText("Creating...");

            // Call backend API
            ShareRentApi api = ApiClient.createService(ShareRentApi.class);
            api.createItem(request).enqueue(new Callback<Item>() {
                @Override
                public void onResponse(Call<Item> call, Response<Item> response) {
                    if (getView() == null)
                        return;
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("SUBMIT FOR RENT");

                    if (response.isSuccessful() && response.body() != null) {
                        Toast.makeText(requireContext(),
                                "✅ Item \"" + name + "\" listed successfully!",
                                Toast.LENGTH_LONG).show();
                        // Navigate back
                        if (getActivity() != null) {
                            getActivity().onBackPressed();
                        }
                    } else {
                        String error = "Failed to create item";
                        try {
                            if (response.errorBody() != null) {
                                error = response.errorBody().string();
                            }
                        } catch (Exception ignored) {
                        }
                        Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(Call<Item> call, Throwable t) {
                    if (getView() == null)
                        return;
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("SUBMIT FOR RENT");
                    Toast.makeText(requireContext(),
                            "Network error: " + t.getMessage(),
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    // ── Inner adapter for image thumbnails ──────────────────────────────────────

    private class ImageAdapter extends RecyclerView.Adapter<ImageAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_image_thumb, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Uri uri = selectedImages.get(position);
            holder.ivThumb.setImageURI(uri);
            holder.btnRemove.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    selectedImages.remove(pos);
                    notifyItemRemoved(pos);
                }
            });
        }

        @Override
        public int getItemCount() {
            return selectedImages.size();
        }

        class VH extends RecyclerView.ViewHolder {
            ImageView ivThumb;
            ImageButton btnRemove;

            VH(View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.ivThumb);
                btnRemove = itemView.findViewById(R.id.btnRemove);
            }
        }
    }
}
