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
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.sharerent.R;
import com.sharerent.util.NavigationHelper;
import com.sharerent.util.UiFeedback;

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
    private View progressMore;
    private MarketplaceViewModel viewModel;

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
        progressMore = view.findViewById(R.id.progressMore);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(MarketplaceViewModel.class);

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
            boolean navigated = NavigationHelper.safeNavigate(this, R.id.action_marketplace_to_item_detail, args, "Marketplace item click");
            if (!navigated) {
                UiFeedback.showMessage(this, view, "We couldn't open that listing right now.");
            }
        });

        rvItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvItems.setAdapter(adapter);
        rvItems.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                if (dy > 0 && !recyclerView.canScrollVertically(1)) {
                    viewModel.loadNextPage();
                }
            }
        });

        view.findViewById(R.id.fabAddItem).setOnClickListener(v -> {
            boolean navigated = NavigationHelper.safeNavigate(this, R.id.navigation_add_item, null, "Marketplace FAB -> add item");
            if (!navigated) {
                UiFeedback.showMessage(this, view, "We couldn't open the listing form right now.");
            }
        });

        // Empty state CTA
        View btnEmptyCta = view.findViewById(R.id.btnEmptyCta);
        if (btnEmptyCta != null) {
            btnEmptyCta.setOnClickListener(v -> {
                boolean navigated = NavigationHelper.safeNavigate(this, R.id.navigation_add_item, null, "Marketplace empty CTA");
                if (!navigated) {
                    UiFeedback.showMessage(this, view, "We couldn't open the listing form right now.");
                }
            });
        }

        if (btnRetry != null) {
            btnRetry.setOnClickListener(v -> viewModel.retry());
        }
        if (btnOfflineRetry != null) {
            btnOfflineRetry.setOnClickListener(v -> viewModel.retry());
        }

        observeMarketplace();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCategoryItems(true);
    }

    private void loadCategoryItems(boolean forceRefresh) {
        viewModel.load(normalizeCategory(category), searchQuery, forceRefresh);
    }

    private void observeMarketplace() {
        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) {
                return;
            }

            adapter.submitList(state.items);
            bindLoading(state.initialLoading);

            boolean hasItems = state.items != null && !state.items.isEmpty();
            rvItems.setVisibility(hasItems ? View.VISIBLE : View.GONE);
            emptyState.setVisibility(state.showEmptyState() ? View.VISIBLE : View.GONE);
            layoutError.setVisibility(state.showErrorState() ? View.VISIBLE : View.GONE);
            if (offlineState != null) {
                offlineState.setVisibility(state.offline && !hasItems ? View.VISIBLE : View.GONE);
            }
            if (progressMore != null) {
                progressMore.setVisibility(state.loadingMore ? View.VISIBLE : View.GONE);
            }
            if (state.showErrorState()) {
                tvError.setText(state.message);
            }
            if (state.showEmptyState()) {
                TextView title = emptyState.findViewById(R.id.tvEmptyTitle);
                TextView subtitle = emptyState.findViewById(R.id.tvEmptySubtitle);
                if (title != null) {
                    title.setText("No listings yet");
                }
                if (subtitle != null) {
                    subtitle.setText(state.message);
                }
            }
        });
    }

    private void bindLoading(boolean loading) {
        shimmerViewContainer.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            shimmerViewContainer.startShimmer();
        } else {
            shimmerViewContainer.stopShimmer();
        }
    }

    private String normalizeCategory(String rawCategory) {
        if (rawCategory == null || rawCategory.trim().isEmpty() || "All".equalsIgnoreCase(rawCategory)) {
            return null;
        }
        return rawCategory.trim().toUpperCase(java.util.Locale.US).replace(" ", "_");
    }
}
