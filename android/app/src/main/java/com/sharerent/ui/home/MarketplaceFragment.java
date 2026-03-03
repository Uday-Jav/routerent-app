package com.sharerent.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.sharerent.R;
import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * MarketplaceFragment — lists rental items, fetches from real API.
 * Handles Spring Page<Item> response format.
 */
public class MarketplaceFragment extends Fragment {

    private String category;
    private RecyclerView rvItems;
    private View emptyState;
    private com.facebook.shimmer.ShimmerFrameLayout shimmerViewContainer;
    private Toolbar toolbar;
    private NearbyItemAdapter adapter;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            category = getArguments().getString("category", "All");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_marketplace, container, false);
        rvItems = view.findViewById(R.id.rvItems);
        emptyState = view.findViewById(R.id.emptyState);
        shimmerViewContainer = view.findViewById(R.id.shimmerViewContainer);
        toolbar = view.findViewById(R.id.toolbar);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        toolbar.setTitle(category + " Marketplace");
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> requireActivity().onBackPressed());

        adapter = new NearbyItemAdapter(item -> {
            Bundle args = new Bundle();
            args.putString("itemId", item.id);
            androidx.navigation.Navigation.findNavController(requireView())
                    .navigate(R.id.action_marketplace_to_item_detail, args);
        });

        rvItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvItems.setAdapter(adapter);

        view.findViewById(R.id.fabAddItem).setOnClickListener(v -> {
            androidx.navigation.Navigation.findNavController(view)
                    .navigate(R.id.navigation_add_item);
        });

        // Empty state CTA
        View btnEmptyCta = view.findViewById(R.id.btnEmptyCta);
        if (btnEmptyCta != null) {
            btnEmptyCta.setOnClickListener(v -> {
                androidx.navigation.Navigation.findNavController(view)
                        .navigate(R.id.navigation_add_item);
            });
        }

        // The empty state CTA is now handled gracefully inside onResume so data is
        // fresh.
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCategoryItems();
    }

    private void loadCategoryItems() {
        shimmerViewContainer.setVisibility(View.VISIBLE);
        shimmerViewContainer.startShimmer();
        rvItems.setVisibility(View.GONE);
        emptyState.setVisibility(View.GONE);

        // Real API call — backend returns Page<Item> (paginated)
        String cat = "All".equals(category) ? null : category;
        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.getItemsPaged(cat, 0, 50).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null)
                    return;
                shimmerViewContainer.stopShimmer();
                shimmerViewContainer.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    try {
                        // Spring Page response has "content" array
                        Object content = response.body().get("content");
                        Gson gson = new Gson();
                        String json = gson.toJson(content);
                        Type listType = new TypeToken<List<Item>>() {
                        }.getType();
                        List<Item> itemList = gson.fromJson(json, listType);

                        if (itemList != null && !itemList.isEmpty()) {
                            List<NearbyItem> items = new ArrayList<>();
                            for (Item item : itemList) {
                                items.add(new NearbyItem(item));
                            }
                            adapter.submitList(items);
                            rvItems.setVisibility(View.VISIBLE);
                        } else {
                            emptyState.setVisibility(View.VISIBLE);
                        }
                    } catch (Exception e) {
                        emptyState.setVisibility(View.VISIBLE);
                    }
                } else {
                    emptyState.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                if (getView() == null)
                    return;
                shimmerViewContainer.stopShimmer();
                shimmerViewContainer.setVisibility(View.GONE);
                emptyState.setVisibility(View.VISIBLE);
            }
        });
    }
}
