package com.sharerent.ui.home;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;

import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.model.AdTemplate;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.databinding.FragmentHomeBinding;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Home screen with greeting, quick actions and nearby listings.
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private ShareRentApi api;
    private AdTemplate currentAd;
    private NearbyItemAdapter nearbyAdapter;
    private HomeSearchResultAdapter searchAdapter;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable;
    private Call<List<MarketplaceItem>> liveSearchCall;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        api = ApiClient.createService(ShareRentApi.class);

        setupGreeting();
        setupHeroButtons();
        setupLiveSearch();
        setupAdBanner();
        setupCategoryChips();
        setupNearbyItems();
        setupFab();
        observeData();
        setupRetry();
        startEntranceAnimations();
    }

    private void setupRetry() {
        binding.btnHomeRetry.setOnClickListener(v -> {
            binding.layoutHomeError.setVisibility(View.GONE);
            binding.shimmerNearby.setVisibility(View.VISIBLE);
            binding.shimmerNearby.startShimmer();
            viewModel.loadNearbyItems(requireContext());
            loadActiveAd();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshProfileFromBackend();
        if (viewModel != null) {
            viewModel.loadNearbyItems(requireContext());
        }
        loadActiveAd();
        refreshUnreadNotifications();
    }

    private void setupFab() {
        View fab = binding.getRoot().findViewById(R.id.fabAddItem);
        if (fab != null) {
            fab.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.navigation_add_item));
        }

        View btnNotifications = binding.getRoot().findViewById(R.id.btnNotifications);
        if (btnNotifications != null) {
            btnNotifications.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.navigation_notifications));
        }
    }

    private void setupGreeting() {
        String name = ShareRentApp.getInstance().getSessionManager().getName();
        if (name != null && !name.isEmpty()) {
            binding.tvGreeting.setText("Hey, " + name.split(" ")[0]);
        }
    }

    private void setupHeroButtons() {
        binding.btnFindRentals.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.action_home_to_marketplace));
        binding.btnOfferRoute.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.action_home_to_create_trip));
        binding.tvSeeAll.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.action_home_to_marketplace));
        binding.etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                String query = binding.etSearch.getText() != null ? binding.etSearch.getText().toString().trim() : "";
                if (!query.isEmpty()) {
                    openMarketplaceSearch(query, true);
                }
                return true;
            }
            return false;
        });
    }

    private void setupLiveSearch() {
        searchAdapter = new HomeSearchResultAdapter(item -> {
            hideSearchResults();
            binding.etSearch.clearFocus();
            Bundle args = new Bundle();
            args.putString("itemId", item.itemId);
            Navigation.findNavController(requireView()).navigate(R.id.action_home_to_item_detail, args);
        });

        binding.rvSearchResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSearchResults.setAdapter(searchAdapter);

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                scheduleLiveSearch(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void scheduleLiveSearch(String rawQuery) {
        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
        }

        String query = rawQuery == null ? "" : rawQuery.trim();
        if (query.length() < 2) {
            hideSearchResults();
            return;
        }

        binding.cardSearchResults.setVisibility(View.VISIBLE);
        binding.searchProgress.setVisibility(View.VISIBLE);
        binding.rvSearchResults.setVisibility(View.GONE);
        binding.tvSearchEmpty.setVisibility(View.GONE);
        binding.tvSearchHint.setText("Searching nearby listings...");

        pendingSearchRunnable = () -> performLiveSearch(query);
        searchHandler.postDelayed(pendingSearchRunnable, 350);
    }

    private void performLiveSearch(String query) {
        if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
            binding.cardSearchResults.setVisibility(View.VISIBLE);
            binding.searchProgress.setVisibility(View.GONE);
            binding.rvSearchResults.setVisibility(View.GONE);
            binding.tvSearchEmpty.setVisibility(View.VISIBLE);
            binding.tvSearchHint.setText("Live results unavailable");
            binding.tvSearchEmpty.setText("Reconnect to search listings live.");
            return;
        }

        if (liveSearchCall != null) {
            liveSearchCall.cancel();
        }

        liveSearchCall = api.searchMarketplaceItems(query, 5);
        liveSearchCall.enqueue(new Callback<List<MarketplaceItem>>() {
            @Override
            public void onResponse(Call<List<MarketplaceItem>> call, Response<List<MarketplaceItem>> response) {
                if (getView() == null || call.isCanceled()) {
                    return;
                }
                binding.searchProgress.setVisibility(View.GONE);
                binding.cardSearchResults.setVisibility(View.VISIBLE);
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    searchAdapter.submitList(response.body());
                    binding.tvSearchHint.setText("Live results");
                    binding.rvSearchResults.setVisibility(View.VISIBLE);
                    binding.tvSearchEmpty.setVisibility(View.GONE);
                } else {
                    searchAdapter.submitList(java.util.Collections.emptyList());
                    binding.tvSearchHint.setText("Live results");
                    binding.rvSearchResults.setVisibility(View.GONE);
                    binding.tvSearchEmpty.setVisibility(View.VISIBLE);
                    binding.tvSearchEmpty.setText("No matching listings yet.");
                }
            }

            @Override
            public void onFailure(Call<List<MarketplaceItem>> call, Throwable t) {
                if (getView() == null || call.isCanceled()) {
                    return;
                }
                binding.searchProgress.setVisibility(View.GONE);
                binding.rvSearchResults.setVisibility(View.GONE);
                binding.tvSearchEmpty.setVisibility(View.VISIBLE);
                binding.tvSearchHint.setText("Live results unavailable");
                binding.tvSearchEmpty.setText(NetworkErrorUtil.toUserMessage(t));
            }
        });
    }

    private void hideSearchResults() {
        binding.cardSearchResults.setVisibility(View.GONE);
        binding.searchProgress.setVisibility(View.GONE);
        binding.rvSearchResults.setVisibility(View.GONE);
        binding.tvSearchEmpty.setVisibility(View.GONE);
    }

    private void openMarketplaceSearch(String query, boolean clearSearchBox) {
        hideSearchResults();
        Bundle args = new Bundle();
        args.putString("query", query);
        Navigation.findNavController(requireView()).navigate(R.id.action_home_to_marketplace, args);
        if (clearSearchBox) {
            binding.etSearch.setText("");
        }
    }

    private void setupAdBanner() {
        binding.btnAdCta.setOnClickListener(v -> {
            if (currentAd == null || currentAd.targetUrl == null || currentAd.targetUrl.trim().isEmpty()) {
                Toast.makeText(requireContext(), "No link available for this ad", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(currentAd.targetUrl)));
            } catch (Exception ex) {
                Toast.makeText(requireContext(), "Could not open ad link", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupCategoryChips() {
        CategoryAdapter adapter = new CategoryAdapter(category -> {
            Bundle args = new Bundle();
            args.putString("category", category.name());
            Navigation.findNavController(requireView()).navigate(R.id.action_home_to_marketplace, args);
        });

        binding.rvCategories.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvCategories.setAdapter(adapter);
        adapter.submitList(CategoryItem.all());
    }

    private void setupNearbyItems() {
        nearbyAdapter = new NearbyItemAdapter(item -> {
            Bundle args = new Bundle();
            args.putString("itemId", item.id);
            Navigation.findNavController(requireView()).navigate(R.id.action_home_to_item_detail, args);
        });

        binding.rvNearby.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvNearby.setAdapter(nearbyAdapter);
        if (binding.rvNearby.getOnFlingListener() == null) {
            new PagerSnapHelper().attachToRecyclerView(binding.rvNearby);
        }

        viewModel.loadNearbyItems(requireContext());
        viewModel.getNearbyItems().observe(getViewLifecycleOwner(), items -> {
            nearbyAdapter.submitList(items);
            if (items.isEmpty()) {
                binding.rvNearby.setVisibility(View.GONE);
                binding.layoutHomeError.setVisibility(View.VISIBLE);
                binding.tvError.setText("No trending items are available yet.");
            } else {
                binding.rvNearby.setVisibility(View.VISIBLE);
                binding.layoutHomeError.setVisibility(View.GONE);
            }
        });
    }

    private void observeData() {
        viewModel.isLoading().observe(getViewLifecycleOwner(), loading -> {
            if (loading) {
                binding.layoutHomeError.setVisibility(View.GONE);
                binding.rvNearby.setVisibility(View.GONE);
                binding.shimmerNearby.setVisibility(View.VISIBLE);
                binding.shimmerNearby.startShimmer();
            } else {
                binding.shimmerNearby.stopShimmer();
                binding.shimmerNearby.setVisibility(View.GONE);
            }
        });

        viewModel.getError().observe(getViewLifecycleOwner(), error -> {
            if (error != null) {
                binding.rvNearby.setVisibility(View.GONE);
                binding.layoutHomeError.setVisibility(View.VISIBLE);
                binding.tvError.setText(error);
            }
        });
    }

    private void loadActiveAd() {
        api.getActiveAds().enqueue(new Callback<java.util.List<AdTemplate>>() {
            @Override
            public void onResponse(Call<java.util.List<AdTemplate>> call, Response<java.util.List<AdTemplate>> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    currentAd = response.body().get(0);
                    bindAd(currentAd);
                    return;
                }
                binding.cardAdBanner.setVisibility(View.GONE);
                currentAd = null;
            }

            @Override
            public void onFailure(Call<java.util.List<AdTemplate>> call, Throwable t) {
                if (getView() != null) {
                    binding.cardAdBanner.setVisibility(View.GONE);
                    currentAd = null;
                }
            }
        });
    }

    private void bindAd(AdTemplate ad) {
        binding.cardAdBanner.setVisibility(View.VISIBLE);
        binding.tvAdTitle.setText(nonEmpty(ad.title, "Campus offer"));
        binding.tvAdSubtitle.setText(nonEmpty(ad.subtitle, "Discover student-friendly rentals near you."));
        binding.btnAdCta.setText(nonEmpty(ad.ctaText, "Explore"));

        int fallbackBg = Color.parseColor("#156D8A");
        int fallbackText = Color.parseColor("#FFFFFF");
        int bg = parseColor(ad.backgroundColor, fallbackBg);
        int text = parseColor(ad.textColor, fallbackText);

        if (binding.adBannerContent.getBackground() instanceof GradientDrawable gradientDrawable) {
            gradientDrawable.setColor(bg);
        }
        binding.tvAdTag.setTextColor(text);
        binding.tvAdTitle.setTextColor(text);
        binding.tvAdSubtitle.setTextColor(text);
    }

    private int parseColor(String colorCode, int fallback) {
        if (colorCode == null || colorCode.trim().isEmpty()) {
            return fallback;
        }
        try {
            String normalized = colorCode.startsWith("#") ? colorCode : "#" + colorCode;
            return Color.parseColor(normalized);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String nonEmpty(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        return value.trim();
    }

    private void startEntranceAnimations() {
        Animation reveal = AnimationUtils.loadAnimation(requireContext(), R.anim.section_reveal);
        binding.cardHero.startAnimation(reveal);

        Animation revealAd = AnimationUtils.loadAnimation(requireContext(), R.anim.section_reveal);
        revealAd.setStartOffset(80);
        binding.cardAdBanner.startAnimation(revealAd);
    }

    private void refreshProfileFromBackend() {
        api.getMyProfile().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null) {
                    return;
                }

                Map<String, Object> profile = response.body();
                String name = profile.get("fullName") != null ? profile.get("fullName").toString() : "";
                String role = profile.get("role") != null ? profile.get("role").toString() : "USER";
                String kyc = profile.get("kycStatus") != null ? profile.get("kycStatus").toString() : "PENDING";

                ShareRentApp.getInstance().getSessionManager().setRole(role);
                ShareRentApp.getInstance().getSessionManager().setKycStatus(kyc);
                ShareRentApp.getInstance().getSessionManager().setAadhaarVerified("VERIFIED".equalsIgnoreCase(kyc));
                ShareRentApp.getInstance().getSessionManager().setEmailVerified(Boolean.TRUE.equals(profile.get("isEmailVerified")));

                if (!name.trim().isEmpty()) {
                    ShareRentApp.getInstance().getSessionManager().setName(name);
                    binding.tvGreeting.setText("Hey, " + name.split(" ")[0]);
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                // Keep cached values.
            }
        });
    }

    private void refreshUnreadNotifications() {
        api.getUnreadNotificationCount().enqueue(new Callback<Map<String, Long>>() {
            @Override
            public void onResponse(Call<Map<String, Long>> call, Response<Map<String, Long>> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null) return;
                Long count = response.body().get("count");
                View badge = binding.getRoot().findViewById(R.id.badgeNotification);
                if (badge != null) {
                    badge.setVisibility(count != null && count > 0 ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onFailure(Call<Map<String, Long>> call, Throwable t) {
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingSearchRunnable != null) {
            searchHandler.removeCallbacks(pendingSearchRunnable);
        }
        if (liveSearchCall != null) {
            liveSearchCall.cancel();
        }
        binding = null;
    }
}
