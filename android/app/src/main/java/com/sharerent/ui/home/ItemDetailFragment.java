package com.sharerent.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.sharerent.R;

/**
 * ItemDetailFragment — Full item detail screen with:
 * - Large item image
 * - Owner trust strip (photo + verified badge + college + rating)
 * - Item info (title, description, security deposit)
 * - Delivery options (Self Pickup / Student Carrier)
 * - Trust & Safety badges
 * - Fixed "Request Rental" CTA
 */
public class ItemDetailFragment extends Fragment {

    private String itemId;
    private View selectedDeliveryOption = null;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            itemId = getArguments().getString("itemId", "Unknown");
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_item_detail, container, false);

        // Back button
        view.findViewById(R.id.btnBack).setOnClickListener(v -> requireActivity().onBackPressed());

        // Populate item details (placeholder data for now)
        TextView tvTitle = view.findViewById(R.id.tvItemTitle);
        tvTitle.setText("Item #" + itemId);

        TextView tvDescription = view.findViewById(R.id.tvItemDescription);
        tvDescription.setText(
                "This is a high-quality item available for rent from a verified student near your campus. Well-maintained and ready for immediate use.");

        TextView tvPrice = view.findViewById(R.id.tvPrice);
        tvPrice.setText("₹" + (int) (Math.random() * 500 + 100));

        TextView tvDeposit = view.findViewById(R.id.tvDeposit);
        tvDeposit.setText("₹" + (int) (Math.random() * 1000 + 200));

        TextView tvRating = view.findViewById(R.id.tvRating);
        tvRating.setText(String.format("%.1f", 3.5 + Math.random() * 1.5));

        // Delivery option selection
        View optionPickup = view.findViewById(R.id.optionSelfPickup);
        View optionCarrier = view.findViewById(R.id.optionStudentCarrier);

        optionPickup.setOnClickListener(v -> selectDeliveryOption(v, optionCarrier));
        optionCarrier.setOnClickListener(v -> selectDeliveryOption(v, optionPickup));

        // Select self-pickup by default
        selectDeliveryOption(optionPickup, optionCarrier);

        // Request Rental CTA
        view.findViewById(R.id.btnRequestRental).setOnClickListener(v -> {
            // TODO: Implement rental request flow
            android.widget.Toast.makeText(requireContext(),
                    "Rental requested for Item #" + itemId, android.widget.Toast.LENGTH_SHORT).show();
        });

        return view;
    }

    private void selectDeliveryOption(View selected, View other) {
        selected.setSelected(true);
        other.setSelected(false);
        selectedDeliveryOption = selected;
    }
}
