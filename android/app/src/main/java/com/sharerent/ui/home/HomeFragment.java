package com.sharerent.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.databinding.FragmentHomeBinding;

/**
 * HomeFragment — the main landing screen showing:
 * - Personalised greeting + hero headline
 * - Dual CTA: Find Rentals (primary) + Offer Travel Route (secondary)
 * - Horizontal category chips
 * - Vertical nearby student listings with trust indicators
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        setupGreeting();
        setupHeroButtons();
        setupCategoryChips();
        setupNearbyItems();
        setupFab();
        observeData();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Refresh items when returning from AddItem or other screens
        if (viewModel != null) {
            viewModel.loadNearbyItems(requireContext());
        }
    }

    private void setupFab() {
        View fab = binding.getRoot().findViewById(R.id.fabAddItem);
        if (fab != null) {
            fab.setOnClickListener(v -> Navigation.findNavController(v)
                    .navigate(R.id.navigation_add_item));
        }

        View btnNotifications = binding.getRoot().findViewById(R.id.btnNotifications);
        if (btnNotifications != null) {
            btnNotifications.setOnClickListener(v -> Navigation.findNavController(v)
                    .navigate(R.id.navigation_notifications));
        }
    }

    private void setupGreeting() {
        String name = ShareRentApp.getInstance().getSessionManager().getName();
        if (name != null && !name.isEmpty()) {
            binding.tvGreeting.setText("Hey, " + name.split(" ")[0] + " 👋");
        }
    }

    private void setupHeroButtons() {
        // Primary: Find Rentals → Navigate to Marketplace
        binding.btnFindRentals.setOnClickListener(v -> Navigation.findNavController(v)
                .navigate(R.id.action_home_to_marketplace));

        // Secondary: Offer Travel Route → Navigate to Route Share
        binding.btnOfferRoute.setOnClickListener(v -> Navigation.findNavController(v)
                .navigate(R.id.action_home_to_create_trip));

        // See All → Marketplace
        binding.tvSeeAll.setOnClickListener(v -> Navigation.findNavController(v)
                .navigate(R.id.action_home_to_marketplace));
    }

    private void setupCategoryChips() {
        CategoryAdapter adapter = new CategoryAdapter(category -> {
            Bundle args = new Bundle();
            args.putString("category", category.name());
            Navigation.findNavController(requireView())
                    .navigate(R.id.action_home_to_marketplace, args);
        });

        // Horizontal scrolling chips
        binding.rvCategories.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvCategories.setAdapter(adapter);
        adapter.submitList(CategoryItem.all());
    }

    private void setupNearbyItems() {
        NearbyItemAdapter adapter = new NearbyItemAdapter(item -> {
            Bundle args = new Bundle();
            args.putString("itemId", item.id);
            Navigation.findNavController(requireView())
                    .navigate(R.id.action_home_to_item_detail, args);
        });

        // Vertical list for rich cards
        binding.rvNearby.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL, false));
        binding.rvNearby.setAdapter(adapter);

        // Load nearby items — viewModel fetches GPS then calls API
        viewModel.loadNearbyItems(requireContext());
        viewModel.getNearbyItems().observe(getViewLifecycleOwner(), items -> {
            adapter.submitList(items);
            binding.shimmerNearby.stopShimmer();
            binding.shimmerNearby.setVisibility(View.GONE);
            binding.rvNearby.setVisibility(View.VISIBLE);
        });
    }

    private void observeData() {
        viewModel.getError().observe(getViewLifecycleOwner(), error -> {
            if (error != null) {
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
