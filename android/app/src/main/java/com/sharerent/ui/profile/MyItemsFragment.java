package com.sharerent.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.sharerent.data.model.Item;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.databinding.FragmentMyItemsBinding;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MyItemsFragment extends Fragment {

    private FragmentMyItemsBinding binding;
    private MyItemsAdapter adapter;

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

        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().onBackPressed());

        adapter = new MyItemsAdapter();
        binding.rvMyItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMyItems.setAdapter(adapter);

        binding.fabAddItem.setOnClickListener(v -> {
            androidx.navigation.Navigation.findNavController(v)
                    .navigate(com.sharerent.R.id.navigation_add_item);
        });

        loadMyItems();
    }

    private void loadMyItems() {
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.rvMyItems.setVisibility(View.GONE);
        binding.tvEmpty.setVisibility(View.GONE);

        ShareRentApi api = ApiClient.createService(ShareRentApi.class);
        api.getMyItems().enqueue(new Callback<List<Item>>() {
            @Override
            public void onResponse(Call<List<Item>> call, Response<List<Item>> response) {
                if (getView() == null)
                    return;
                binding.progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    List<Item> items = response.body();
                    if (items.isEmpty()) {
                        binding.tvEmpty.setVisibility(View.VISIBLE);
                    } else {
                        adapter.submitList(items);
                        binding.rvMyItems.setVisibility(View.VISIBLE);
                    }
                } else {
                    binding.tvEmpty.setVisibility(View.VISIBLE);
                    Toast.makeText(requireContext(), "Failed to load your items", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<Item>> call, Throwable t) {
                if (getView() == null)
                    return;
                binding.progressBar.setVisibility(View.GONE);
                binding.tvEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(requireContext(), "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
