package com.sharerent.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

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
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;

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
    private String searchQuery;
    private RecyclerView rvItems;
    private View emptyState, layoutError;
    private TextView tvError;
    private com.facebook.shimmer.ShimmerFrameLayout shimmerViewContainer;
    private Toolbar toolbar;
    private MarketplaceAdapter adapter;
    private android.widget.Button btnRetry;
    private View offlineState;
    private View btnOfflineRetry;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            category = getArguments().getString("category", "All");
            searchQuery = getArguments().getString("query", null);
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
        layoutError = view.findViewById(R.id.layoutMarketplaceError);
        tvError = view.findViewById(R.id.tvMarketplaceError);
        btnRetry = view.findViewById(R.id.btnMarketplaceRetry);
        shimmerViewContainer = view.findViewById(R.id.shimmerViewContainer);
        toolbar = view.findViewById(R.id.toolbar);
        offlineState = view.findViewById(R.id.offlineState);
        btnOfflineRetry = view.findViewById(R.id.btnOfflineRetry);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (searchQuery != null && !searchQuery.isEmpty()) {
            toolbar.setTitle("Search: " + searchQuery);
        } else {
            toolbar.setTitle(category + " Marketplace");
        }
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> requireActivity().onBackPressed());

        adapter = new MarketplaceAdapter(item -> {
            Bundle args = new Bundle();
            args.putString("itemId", item.itemId);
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

        if (btnRetry != null) {
            btnRetry.setOnClickListener(v -> loadCategoryItems());
        }
        if (btnOfflineRetry != null) {
            btnOfflineRetry.setOnClickListener(v -> loadCategoryItems());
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
        layoutError.setVisibility(View.GONE);
        if (offlineState != null) {
            offlineState.setVisibility(View.GONE);
        }

        if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
            shimmerViewContainer.stopShimmer();
            shimmerViewContainer.setVisibility(View.GONE);
            if (offlineState != null) {
                offlineState.setVisibility(View.VISIBLE);
            }
            return;
        }

        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        Call<List<MarketplaceItem>> call;

        if (searchQuery != null && !searchQuery.isEmpty()) {
            call = api.searchMarketplaceItems(searchQuery);
        } else {
            String cat = "All".equals(category) ? null : category.toUpperCase(java.util.Locale.US).replace(" ", "_");
            call = api.getMarketplaceItems(cat);
        }

        call.enqueue(new Callback<List<MarketplaceItem>>() {
            @Override
            public void onResponse(Call<List<MarketplaceItem>> call, Response<List<MarketplaceItem>> response) {
                if (getView() == null)
                    return;
                shimmerViewContainer.stopShimmer();
                shimmerViewContainer.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    List<MarketplaceItem> itemList = response.body();

                    if (itemList != null && !itemList.isEmpty()) {
                        adapter.submitList(itemList);
                        rvItems.setVisibility(View.VISIBLE);
                    } else {
                        emptyState.setVisibility(View.VISIBLE);
                    }
                } else {
                    showError(ApiClient.getErrorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<List<MarketplaceItem>> call, Throwable t) {
                if (getView() == null)
                    return;
                shimmerViewContainer.stopShimmer();
                shimmerViewContainer.setVisibility(View.GONE);
                if (NetworkErrorUtil.isOffline(t) && offlineState != null) {
                    offlineState.setVisibility(View.VISIBLE);
                } else {
                    showError(NetworkErrorUtil.toUserMessage(t));
                }
            }
        });
    }

    private void showError(String message) {
        if (offlineState != null) {
            offlineState.setVisibility(View.GONE);
        }
        layoutError.setVisibility(View.VISIBLE);
        tvError.setText(message);
    }
}
