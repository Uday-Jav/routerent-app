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
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.sharerent.R;
import com.sharerent.data.model.Item;
import com.sharerent.ui.camera.CameraFragment;
import com.sharerent.util.MultipartUploadUtil;
import com.sharerent.util.NavigationHelper;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;
import com.sharerent.util.UiFeedback;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
public class AddItemFragment extends Fragment {

    private static final int MAX_IMAGES = 5;

    private final List<Uri> selectedImages = new ArrayList<>();

    private ImageAdapter imageAdapter;
    private AddItemViewModel viewModel;
    private String editingItemId;
    private double selectedLat = Double.NaN;
    private double selectedLng = Double.NaN;
    private String selectedAddress = "";
    private Button submitButton;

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
        viewModel = new ViewModelProvider(this).get(AddItemViewModel.class);

        setupImagePicker(view);
        setupCategorySpinner(view);
        setupSubmit(view);
        observeViewModel(view);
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
            boolean navigated = NavigationHelper.safeNavigate(this, R.id.navigation_camera, args, "Add item camera");
            if (!navigated) {
                UiFeedback.showMessage(this, view, "We couldn't open the camera right now.");
            }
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
        submitButton = btnSubmit;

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

            String validationError = validateListingForm(name, description, price, deposit, duration);
            if (validationError != null) {
                Toast.makeText(requireContext(), validationError, Toast.LENGTH_SHORT).show();
                return;
            }

            String[] categories = (String[]) spinnerCategory.getTag();
            String category = categories[spinnerCategory.getSelectedItemPosition()];

            Map<String, Object> request = new HashMap<>();
            request.put("title", name);
            request.put("description", description.isEmpty() ? name : description);
            request.put("category", category);
            request.put("pricePerDay", parseAmount(price));
            request.put("depositAmount", deposit.isEmpty() ? 0 : parseAmount(deposit));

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

            List<MultipartBody.Part> photoParts = null;
            if (!selectedImages.isEmpty()) {
                photoParts = buildSelectedImageParts();
                if (photoParts == null) {
                    Toast.makeText(requireContext(), "Could not read one or more selected photos", Toast.LENGTH_LONG).show();
                    return;
                }
            }

            viewModel.submitListing(editingItemId, request, buildItemJsonPart(request), photoParts);
        });
    }

    private void observeViewModel(View view) {
        viewModel.getSubmitState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || submitButton == null) {
                return;
            }
            submitButton.setEnabled(!state.submitting);
            submitButton.setText(state.submitting
                    ? (isEditing() ? "Saving..." : "Creating...")
                    : (isEditing() ? "Save Listing" : "List Item"));

            if (state.item != null) {
                String successMessage = isEditing()
                        ? "Listing updated successfully!"
                        : "Item \"" + state.item.title + "\" listed successfully!";
                Toast.makeText(requireContext(), successMessage, Toast.LENGTH_LONG).show();
                if (getActivity() != null) {
                    getActivity().onBackPressed();
                }
            } else if (state.error != null) {
                Toast.makeText(requireContext(), state.error, Toast.LENGTH_LONG).show();
            }
        });

        viewModel.getItem().observe(getViewLifecycleOwner(), item -> bindItemForEdit(view, item));
        viewModel.getError().observe(getViewLifecycleOwner(), message -> {
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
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
        viewModel.loadItem(editingItemId);
    }

    private void bindItemForEdit(View view, Item item) {
        if (view == null || item == null) {
            return;
        }
        TextView tvRentTitle = view.findViewById(R.id.tvRentTitle);
        EditText etItemName = view.findViewById(R.id.etItemName);
        EditText etDescription = view.findViewById(R.id.etDescription);
        EditText etPrice = view.findViewById(R.id.etPrice);
        EditText etDeposit = view.findViewById(R.id.etDeposit);
        EditText etDuration = view.findViewById(R.id.etDuration);
        Spinner spinnerCategory = view.findViewById(R.id.spinnerCategory);

        tvRentTitle.setText("Edit Your Listing");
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

    @Nullable
    private String validateListingForm(String name, String description, String price, String deposit, String duration) {
        if (name.isEmpty() || price.isEmpty()) {
            return "Please fill title and price.";
        }
        if (name.length() < 5) {
            return "Title must be at least 5 characters.";
        }
        if (description.length() > 2000) {
            return "Description is too long.";
        }
        Double parsedPrice = parseAmount(price);
        if (parsedPrice == null || parsedPrice < 1) {
            return "Price per day must be at least 1.";
        }
        if (!deposit.isEmpty()) {
            Double parsedDeposit = parseAmount(deposit);
            if (parsedDeposit == null || parsedDeposit < 0) {
                return "Security deposit cannot be negative.";
            }
        }
        if (duration.length() > 50) {
            return "Duration should be 50 characters or fewer.";
        }
        if (!isEditing() && selectedImages.isEmpty()) {
            return "Please add at least one clear product photo.";
        }
        return null;
    }

    @Nullable
    private Double parseAmount(String rawValue) {
        try {
            return Double.parseDouble(rawValue);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private boolean isEditing() {
        return editingItemId != null && !editingItemId.trim().isEmpty();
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
