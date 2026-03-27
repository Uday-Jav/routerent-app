package com.sharerent.ui.routeshare;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.sharerent.databinding.FragmentTripDetailBinding;

public class TripDetailFragment extends Fragment {

    private FragmentTripDetailBinding binding;
    private String tripId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentTripDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            tripId = getArguments().getString("tripId");
        }
        
        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().onBackPressed());
        
        if (tripId != null) {
            binding.tvTripInfo.setText("Ride ID: " + tripId + "\n\nAdvanced details coming in Phase 2.");
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
