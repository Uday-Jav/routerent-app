package com.sharerent.ui.location;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sharerent.R;
import com.sharerent.data.remote.NominatimApiClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.ArrayList;
import java.util.List;

/**
 * LocationSearchFragment — Full-screen location search with:
 * - Debounced autocomplete (Nominatim)
 * - Campus shortcut chips (Hostel, College, PG, Bus Stop)
 * - Recent locations
 * - Returns result via FragmentResult API
 */
public class LocationSearchFragment extends Fragment {

    private EditText etSearch;
    private RecyclerView rvSuggestions;
    private SuggestionAdapter adapter;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_location_search, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etSearch = view.findViewById(R.id.etSearchLocation);
        rvSuggestions = view.findViewById(R.id.rvSuggestions);

        adapter = new SuggestionAdapter(place -> {
            // Return result to calling fragment
            Bundle result = new Bundle();
            result.putString("place_name", place.name);
            result.putDouble("lat", place.lat);
            result.putDouble("lng", place.lng);
            getParentFragmentManager().setFragmentResult("location_result", result);
            requireActivity().onBackPressed();
        });

        rvSuggestions.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvSuggestions.setAdapter(adapter);

        // Back button
        view.findViewById(R.id.btnBackSearch).setOnClickListener(v -> requireActivity().onBackPressed());

        // Quick access chips
        view.findViewById(R.id.chipHostel).setOnClickListener(v -> searchAndReturn("Hostel"));
        view.findViewById(R.id.chipCollege).setOnClickListener(v -> searchAndReturn("College Campus"));
        view.findViewById(R.id.chipPG).setOnClickListener(v -> searchAndReturn("PG Accommodation"));
        view.findViewById(R.id.chipBusStop).setOnClickListener(v -> searchAndReturn("Bus Stop"));

        // Debounced search
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (searchRunnable != null)
                    searchHandler.removeCallbacks(searchRunnable);
                String query = s.toString().trim();
                if (query.length() >= 3) {
                    searchRunnable = () -> searchPlaces(query);
                    searchHandler.postDelayed(searchRunnable, 400); // 400ms debounce
                }
            }
        });

        // Focus search field
        etSearch.requestFocus();
    }

    private void searchAndReturn(String query) {
        etSearch.setText(query);
        searchPlaces(query);
    }

    private void searchPlaces(String query) {
        NominatimApiClient.getApi().searchPlaces(query, "json", 5, 1).enqueue(new Callback<JsonArray>() {
            @Override
            public void onResponse(Call<JsonArray> call, Response<JsonArray> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<PlaceItem> places = new ArrayList<>();
                    for (int i = 0; i < response.body().size(); i++) {
                        JsonObject obj = response.body().get(i).getAsJsonObject();
                        PlaceItem place = new PlaceItem();
                        place.name = obj.get("display_name").getAsString();
                        place.lat = obj.get("lat").getAsDouble();
                        place.lng = obj.get("lon").getAsDouble();
                        places.add(place);
                    }
                    adapter.submitList(places);
                }
            }

            @Override
            public void onFailure(Call<JsonArray> call, Throwable t) {
                Toast.makeText(requireContext(), "Search failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ── Data ──
    public static class PlaceItem {
        public String name;
        public double lat;
        public double lng;
    }

    // ── Adapter ──
    static class SuggestionAdapter extends RecyclerView.Adapter<SuggestionAdapter.VH> {
        interface OnPlaceClickListener {
            void onClick(PlaceItem place);
        }

        private final OnPlaceClickListener listener;
        private List<PlaceItem> items = new ArrayList<>();

        SuggestionAdapter(OnPlaceClickListener listener) {
            this.listener = listener;
        }

        void submitList(List<PlaceItem> list) {
            this.items = list;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_location_suggestion, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            PlaceItem place = items.get(position);
            // Split display name into short name + address
            String[] parts = place.name.split(",", 2);
            holder.tvName.setText(parts[0].trim());
            holder.tvAddress.setText(parts.length > 1 ? parts[1].trim() : "");
            holder.itemView.setOnClickListener(v -> listener.onClick(place));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            android.widget.TextView tvName, tvAddress;

            VH(View v) {
                super(v);
                tvName = v.findViewById(R.id.tvPlaceName);
                tvAddress = v.findViewById(R.id.tvPlaceAddress);
            }
        }
    }
}
