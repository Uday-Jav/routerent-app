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
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.sharerent.R;
import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.ui.camera.CameraFragment;
import com.sharerent.util.MultipartUploadUtil;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AddItemFragment extends Fragment {

    private static final int MAX_IMAGES = 5;

    private final List<Uri> selectedImages = new ArrayList<>();

    private ImageAdapter imageAdapter;
    private ShareRentApi api;
    private String editingItemId;
    private double selectedLat = Double.NaN;
    private double selectedLng = Double.NaN;
    private String selectedAddress = "";

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMedia = registerForActivityResult(
            new ActivityResultContracts.PickMultipleVisualMedia(MAX_IMAGES),
            uris -> {
                if (uris == null || uris.isEmpty()) {
                    return;
                }
                int remaining = MAX_IMAGES - selectedImages.size();
                for (int i = 0; i < Math.min(uris.size(), remaining); i++) {
                    selectedImages.add(uris.get(i));
                }
                imageAdapter.notifyDataSetChanged();
                if (uris.size() > remaining) {
                    Toast.makeText(requireContext(), "Max " + MAX_IMAGES + " photos allowed", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String[]> requestLocationLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), permissions -> {
            });

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            editingItemId = getArguments().getString("itemId");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_add_item, container, false);
        api = ApiClient.createService(ShareRentApi.class);

        setupImagePicker(view);
        setupCategorySpinner(view);
        setupSubmit(view);
        checkLocationPermissions();

        if (editingItemId != null && !editingItemId.trim().isEmpty()) {
            loadItemForEdit(view);
        }

        return view;
    }

    private void checkLocationPermissions() {
        if (ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.ACCESS_FINE_LOCATION)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if (shouldShowRequestPermissionRationale(android.Manifest.permission.ACCESS_FINE_LOCATION)) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Location Permission")
                        .setMessage("Location helps renters discover your listing nearby.")
                        .setPositiveButton("OK", (dialog, which) -> requestLocationLauncher.launch(new String[] {
                                android.Manifest.permission.ACCESS_FINE_LOCATION,
                                android.Manifest.permission.ACCESS_COARSE_LOCATION
                        }))
                        .setNegativeButton("No Thanks", null)
                        .show();
            } else {
                requestLocationLauncher.launch(new String[] {
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                });
            }
        }
    }

    private void setupImagePicker(View view) {
        RecyclerView rvImages = view.findViewById(R.id.rvImages);
        imageAdapter = new ImageAdapter();
        rvImages.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        rvImages.setAdapter(imageAdapter);

        view.findViewById(R.id.btnPickImages).setOnClickListener(click -> {
            if (selectedImages.size() >= MAX_IMAGES) {
                Toast.makeText(requireContext(), "Max " + MAX_IMAGES + " photos. Remove one to add more.", Toast.LENGTH_SHORT).show();
                return;
            }
            pickMedia.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });

        view.findViewById(R.id.btnTakePhotos).setOnClickListener(click -> {
            if (selectedImages.size() >= MAX_IMAGES) {
                Toast.makeText(requireContext(), "Max " + MAX_IMAGES + " photos. Remove one to add more.", Toast.LENGTH_SHORT).show();
                return;
            }
            Bundle args = new Bundle();
            args.putString(CameraFragment.KEY_MODE, "photo");
            NavHostFragment.findNavController(this).navigate(R.id.navigation_camera, args);
        });

        NavHostFragment.findNavController(this).getCurrentBackStackEntry()
                .getSavedStateHandle()
                .getLiveData(CameraFragment.KEY_RESULT_URI)
                .observe(getViewLifecycleOwner(), uriResult -> {
                    if (uriResult != null) {
                        selectedImages.add(Uri.parse((String) uriResult));
                        imageAdapter.notifyDataSetChanged();
                        NavHostFragment.findNavController(this).getCurrentBackStackEntry()
                                .getSavedStateHandle()
                                .remove(CameraFragment.KEY_RESULT_URI);
                    }
                });
    }

    private void setupCategorySpinner(View view) {
        Spinner spinner = view.findViewById(R.id.spinnerCategory);
        String[] categories = { "BIKE", "CAR", "SCOOTER", "ROOM", "LAPTOP", "CAMERA",
                "POWER_TOOL", "SPORTS_EQUIPMENT", "CAMPING_GEAR", "OTHER" };
        String[] displayNames = { "Bike", "Car", "Scooter", "Room", "Laptop", "Camera",
                "Power Tool", "Sports Equipment", "Camping Gear", "Other" };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, displayNames);
        spinner.setAdapter(adapter);
        spinner.setTag(categories);
    }

    private void setupSubmit(View view) {
        EditText etItemName = view.findViewById(R.id.etItemName);
        EditText etDescription = view.findViewById(R.id.etDescription);
        EditText etPrice = view.findViewById(R.id.etPrice);
        EditText etDeposit = view.findViewById(R.id.etDeposit);
        EditText etDuration = view.findViewById(R.id.etDuration);
        Spinner spinnerCategory = view.findViewById(R.id.spinnerCategory);
        Button btnSubmit = view.findViewById(R.id.btnSubmitRent);

        if (editingItemId != null && !editingItemId.trim().isEmpty()) {
            btnSubmit.setText("Save Listing");
        }

        btnSubmit.setOnClickListener(click -> {
            if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
                Toast.makeText(requireContext(), "You're offline. Reconnect before saving your listing.", Toast.LENGTH_SHORT).show();
                return;
            }

            String name = etItemName.getText().toString().trim();
            String description = etDescription.getText().toString().trim();
            String price = etPrice.getText().toString().trim();
            String deposit = etDeposit.getText().toString().trim();
            String duration = etDuration.getText().toString().trim();

            if (name.isEmpty() || price.isEmpty()) {
                Toast.makeText(requireContext(), "Please fill title and price", Toast.LENGTH_SHORT).show();
                return;
            }
            if (name.length() < 5) {
                Toast.makeText(requireContext(), "Title must be at least 5 characters", Toast.LENGTH_SHORT).show();
                return;
            }

            String[] categories = (String[]) spinnerCategory.getTag();
            String category = categories[spinnerCategory.getSelectedItemPosition()];

            Map<String, Object> request = new HashMap<>();
            request.put("title", name);
            request.put("description", description.isEmpty() ? name : description);
            request.put("category", category);
            request.put("pricePerDay", price);
            request.put("depositAmount", deposit.isEmpty() ? "0" : deposit);

            double lat = !Double.isNaN(selectedLat) ? selectedLat : 28.7041;
            double lng = !Double.isNaN(selectedLng) ? selectedLng : 77.1025;
            String address = !selectedAddress.isEmpty() ? selectedAddress : "New Delhi, Delhi, India";

            try {
                boolean hasLocation = requireContext().checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                        == android.content.pm.PackageManager.PERMISSION_GRANTED
                        || requireContext().checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                        == android.content.pm.PackageManager.PERMISSION_GRANTED;
                if (Double.isNaN(selectedLat) && hasLocation) {
                    android.location.LocationManager lm = (android.location.LocationManager) requireContext()
                            .getSystemService(android.content.Context.LOCATION_SERVICE);
                    android.location.Location loc = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                    if (loc == null) {
                        loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                    }
                    if (loc != null) {
                        lat = loc.getLatitude();
                        lng = loc.getLongitude();
                        address = "Current Location";
                    }
                }
            } catch (Exception ignored) {
            }

            selectedLat = lat;
            selectedLng = lng;
            selectedAddress = address;
            request.put("locationLat", lat);
            request.put("locationLng", lng);
            request.put("locationAddress", address);

            if (!duration.isEmpty()) {
                request.put("maxDuration", duration);
            }

            btnSubmit.setEnabled(false);
            btnSubmit.setText(editingItemId != null && !editingItemId.trim().isEmpty() ? "Saving..." : "Creating...");

            Call<Item> submitCall;
            if (editingItemId != null && !editingItemId.trim().isEmpty()) {
                if (selectedImages.isEmpty()) {
                    submitCall = api.updateItem(editingItemId, request);
                } else {
                    List<MultipartBody.Part> photoParts = buildSelectedImageParts();
                    if (photoParts == null) {
                        resetSubmitButton(btnSubmit);
                        Toast.makeText(requireContext(), "Could not read one or more selected photos", Toast.LENGTH_LONG).show();
                        return;
                    }
                    submitCall = api.updateItemWithPhotos(editingItemId, buildItemJsonPart(request), photoParts);
                }
            } else if (selectedImages.isEmpty()) {
                submitCall = api.createItemSimple(request);
            } else {
                List<MultipartBody.Part> photoParts = buildSelectedImageParts();
                if (photoParts == null) {
                    resetSubmitButton(btnSubmit);
                    Toast.makeText(requireContext(), "Could not read one or more selected photos", Toast.LENGTH_LONG).show();
                    return;
                }
                submitCall = api.createItemWithPhotos(buildItemJsonPart(request), photoParts);
            }

            submitCall.enqueue(new Callback<Item>() {
                @Override
                public void onResponse(Call<Item> call, Response<Item> response) {
                    if (getView() == null) {
                        return;
                    }
                    resetSubmitButton(btnSubmit);

                    if (response.isSuccessful() && response.body() != null) {
                        String successMessage = editingItemId != null && !editingItemId.trim().isEmpty()
                                ? "Listing updated successfully!"
                                : "Item \"" + name + "\" listed successfully!";
                        Toast.makeText(requireContext(), successMessage, Toast.LENGTH_LONG).show();
                        if (getActivity() != null) {
                            getActivity().onBackPressed();
                        }
                    } else {
                        Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onFailure(Call<Item> call, Throwable t) {
                    if (getView() == null) {
                        return;
                    }
                    resetSubmitButton(btnSubmit);
                    Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void resetSubmitButton(Button btnSubmit) {
        btnSubmit.setEnabled(true);
        btnSubmit.setText(editingItemId != null && !editingItemId.trim().isEmpty() ? "Save Listing" : "List Item");
    }

    private RequestBody buildItemJsonPart(Map<String, Object> request) {
        String json = new Gson().toJson(request);
        return RequestBody.create(json, MediaType.parse("application/json"));
    }

    @Nullable
    private List<MultipartBody.Part> buildSelectedImageParts() {
        List<MultipartBody.Part> photoParts = new ArrayList<>();
        for (int i = 0; i < selectedImages.size(); i++) {
            Uri uri = selectedImages.get(i);
            MultipartBody.Part part = MultipartUploadUtil.buildFilePart(
                    requireContext(),
                    "photos",
                    uri,
                    "item-photo-" + (i + 1),
                    "image/jpeg");
            if (part == null) {
                return null;
            }
            photoParts.add(part);
        }
        return photoParts;
    }

    private void loadItemForEdit(View view) {
        TextView tvRentTitle = view.findViewById(R.id.tvRentTitle);
        EditText etItemName = view.findViewById(R.id.etItemName);
        EditText etDescription = view.findViewById(R.id.etDescription);
        EditText etPrice = view.findViewById(R.id.etPrice);
        EditText etDeposit = view.findViewById(R.id.etDeposit);
        EditText etDuration = view.findViewById(R.id.etDuration);
        Spinner spinnerCategory = view.findViewById(R.id.spinnerCategory);

        tvRentTitle.setText("Edit Your Listing");

        api.getItem(editingItemId).enqueue(new Callback<Item>() {
            @Override
            public void onResponse(Call<Item> call, Response<Item> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null) {
                    return;
                }

                Item item = response.body();
                etItemName.setText(item.title);
                etDescription.setText(item.description);
                if (item.pricePerDay > 0) {
                    etPrice.setText(String.valueOf(item.pricePerDay));
                }
                if (item.depositAmount > 0) {
                    etDeposit.setText(String.valueOf(item.depositAmount));
                }
                if (item.maxDuration != null) {
                    etDuration.setText(item.maxDuration);
                }
                if (item.locationAddress != null) {
                    selectedAddress = item.locationAddress;
                }
                if (item.locationLat != 0 || item.locationLng != 0) {
                    selectedLat = item.locationLat;
                    selectedLng = item.locationLng;
                }

                String[] categories = (String[]) spinnerCategory.getTag();
                if (categories != null && item.category != null) {
                    for (int i = 0; i < categories.length; i++) {
                        if (categories[i].equalsIgnoreCase(item.category)) {
                            spinnerCategory.setSelection(i);
                            break;
                        }
                    }
                }
            }

            @Override
            public void onFailure(Call<Item> call, Throwable t) {
                if (getView() != null) {
                    Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private class ImageAdapter extends RecyclerView.Adapter<ImageAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_image_thumb, parent, false);
            return new VH(view);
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
            private final ImageView ivThumb;
            private final ImageButton btnRemove;

            VH(View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.ivThumb);
                btnRemove = itemView.findViewById(R.id.btnRemove);
            }
        }
    }
}
