package com.sharerent.ui.profile;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.sharerent.R;
import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.databinding.FragmentMyItemsBinding;
import com.sharerent.util.NavigationHelper;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;
import com.sharerent.util.UiFeedback;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MyItemsFragment extends Fragment {

    private FragmentMyItemsBinding binding;
    private MyItemsAdapter adapter;
    private ShareRentApi api;
    private Call<List<Item>> myItemsCall;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentMyItemsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        api = ApiClient.createService(ShareRentApi.class);

        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().onBackPressed());

        adapter = new MyItemsAdapter(new MyItemsAdapter.ItemActionListener() {
            @Override
            public void onEdit(Item item) {
                Bundle args = new Bundle();
                args.putString("itemId", item.id);
                boolean navigated = NavigationHelper.safeNavigate(MyItemsFragment.this, R.id.navigation_add_item, args, "My items edit listing");
                if (!navigated) {
                    UiFeedback.showMessage(MyItemsFragment.this, binding.getRoot(), "We couldn't open that listing for editing.");
                }
            }

            @Override
            public void onTogglePaused(Item item) {
                String nextStatus = item.status != null && item.status.equalsIgnoreCase("INACTIVE")
                        ? "ACTIVE"
                        : "INACTIVE";
                updateItemStatus(item.id, nextStatus);
            }

            @Override
            public void onDelete(Item item) {
                confirmDelete(item);
            }
        });
        binding.rvMyItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMyItems.setAdapter(adapter);

        binding.fabAddItem.setOnClickListener(v -> {
            boolean navigated = NavigationHelper.safeNavigate(this, R.id.navigation_add_item, null, "My items FAB -> add item");
            if (!navigated) {
                UiFeedback.showMessage(this, binding.getRoot(), "We couldn't open the listing form right now.");
            }
        });
        android.widget.Button btnEmpty = binding.layoutEmpty.findViewById(R.id.btnEmptyCta);
        if (btnEmpty != null) {
            btnEmpty.setOnClickListener(v -> {
                boolean navigated = NavigationHelper.safeNavigate(this, R.id.navigation_add_item, null, "My items empty CTA");
                if (!navigated) {
                    UiFeedback.showMessage(this, binding.getRoot(), "We couldn't open the listing form right now.");
                }
            });
        }

        binding.offlineState.btnOfflineRetry.setOnClickListener(v -> loadMyItems());

        loadMyItems();
    }

    private void loadMyItems() {
        showLoadingState();

        if (!NetworkMonitor.getInstance(requireContext()).isCurrentlyConnected()) {
            showOfflineState();
            return;
        }

        if (myItemsCall != null) {
            myItemsCall.cancel();
        }

        myItemsCall = api.getMyItems();
        myItemsCall.enqueue(new Callback<List<Item>>() {
            @Override
            public void onResponse(Call<List<Item>> call, Response<List<Item>> response) {
                if (getView() == null || call.isCanceled()) {
                    return;
                }
                hideTransientStates();
                binding.progressBar.setVisibility(View.GONE);
                binding.shimmerMyItems.stopShimmer();
                binding.shimmerMyItems.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    List<Item> items = response.body();
                    if (items.isEmpty()) {
                        binding.layoutEmpty.setVisibility(View.VISIBLE);
                    } else {
                        adapter.submitList(items);
                        binding.rvMyItems.setVisibility(View.VISIBLE);
                    }
                } else {
                    showEmptyMessage("We couldn't load your listings right now.");
                }
            }

            @Override
            public void onFailure(Call<List<Item>> call, Throwable t) {
                if (getView() == null || call.isCanceled()) {
                    return;
                }
                binding.progressBar.setVisibility(View.GONE);
                binding.shimmerMyItems.stopShimmer();
                binding.shimmerMyItems.setVisibility(View.GONE);
                if (NetworkErrorUtil.isOffline(t)) {
                    showOfflineState();
                } else {
                    showEmptyMessage(NetworkErrorUtil.toUserMessage(t));
                }
            }
        });
    }

    private void updateItemStatus(String itemId, String status) {
        Map<String, String> body = new HashMap<>();
        body.put("status", status);
        api.updateItemStatus(itemId, body).enqueue(new Callback<Item>() {
            @Override
            public void onResponse(Call<Item> call, Response<Item> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(),
                            "ACTIVE".equalsIgnoreCase(status) ? "Listing resumed" : "Listing paused",
                            Toast.LENGTH_SHORT).show();
                    loadMyItems();
                } else {
                    Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_SHORT).show();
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

    private void confirmDelete(Item item) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Listing")
                .setMessage("Remove \"" + (item.title != null ? item.title : "this item") + "\" from your listings?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> deleteItem(item.id))
                .show();
    }

    private void deleteItem(String itemId) {
        api.deleteItem(itemId).enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "Listing deleted", Toast.LENGTH_SHORT).show();
                    loadMyItems();
                } else {
                    Toast.makeText(requireContext(), ApiClient.getErrorMessage(response), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                if (getView() != null) {
                    Toast.makeText(requireContext(), NetworkErrorUtil.toUserMessage(t), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showLoadingState() {
        hideTransientStates();
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.shimmerMyItems.setVisibility(View.VISIBLE);
        binding.shimmerMyItems.startShimmer();
    }

    private void showOfflineState() {
        hideTransientStates();
        binding.progressBar.setVisibility(View.GONE);
        binding.shimmerMyItems.stopShimmer();
        binding.shimmerMyItems.setVisibility(View.GONE);
        binding.offlineState.getRoot().setVisibility(View.VISIBLE);
    }

    private void showEmptyMessage(String message) {
        hideTransientStates();
        binding.layoutEmpty.setVisibility(View.VISIBLE);
        android.widget.TextView tvTitle = binding.layoutEmpty.findViewById(R.id.tvEmptyTitle);
        android.widget.TextView tvSubtitle = binding.layoutEmpty.findViewById(R.id.tvEmptySubtitle);
        if (tvTitle != null) tvTitle.setText(message);
        if (tvSubtitle != null) tvSubtitle.setText("");
    }

    private void hideTransientStates() {
        binding.rvMyItems.setVisibility(View.GONE);
        binding.layoutEmpty.setVisibility(View.GONE);
        binding.offlineState.getRoot().setVisibility(View.GONE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (myItemsCall != null) {
            myItemsCall.cancel();
        }
        binding = null;
    }
}
