package com.sharerent.ui.admin;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.sharerent.R;
import com.sharerent.data.model.AdTemplate;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Admin dashboard with KYC, fraud flags and ad-template management.
 */
public class AdminFragment extends Fragment {

    private TextView tvTotalUsers;
    private TextView tvTotalItems;
    private TextView tvActiveAds;
    private TextView tvNoKyc;
    private TextView tvNoFlags;
    private TextView tvNoAds;
    private RecyclerView rvPendingKyc;
    private RecyclerView rvFraudFlags;
    private RecyclerView rvAds;
    private ProgressBar progressKyc;
    private ShareRentApi api;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin, container, false);

        tvTotalUsers = view.findViewById(R.id.tvTotalUsers);
        tvTotalItems = view.findViewById(R.id.tvTotalItems);
        tvActiveAds = view.findViewById(R.id.tvActiveAds);
        tvNoKyc = view.findViewById(R.id.tvNoKyc);
        tvNoFlags = view.findViewById(R.id.tvNoFlags);
        tvNoAds = view.findViewById(R.id.tvNoAds);
        rvPendingKyc = view.findViewById(R.id.rvPendingKyc);
        rvFraudFlags = view.findViewById(R.id.rvFraudFlags);
        rvAds = view.findViewById(R.id.rvAds);
        progressKyc = view.findViewById(R.id.progressKyc);

        rvPendingKyc.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvFraudFlags.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAds.setLayoutManager(new LinearLayoutManager(requireContext()));

        MaterialButton btnRefresh = view.findViewById(R.id.btnRefreshDashboard);
        btnRefresh.setOnClickListener(v -> loadAll());

        MaterialButton btnCreateAd = view.findViewById(R.id.btnCreateAd);
        btnCreateAd.setOnClickListener(v -> showCreateAdDialog());

        api = ApiClient.createService(ShareRentApi.class);
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadAll();
    }

    private void loadAll() {
        loadDashboard();
        loadPendingKyc();
        loadFraudFlags();
        loadAds();
    }

    private void loadDashboard() {
        api.getAdminDashboard().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null || !response.isSuccessful() || response.body() == null) {
                    return;
                }

                Map<String, Object> data = response.body();
                tvTotalUsers.setText(String.valueOf(numberValue(data.get("totalUsers"))));
                Object itemsOrPending = data.get("totalItems") != null ? data.get("totalItems") : data.get("pendingApprovals");
                tvTotalItems.setText(String.valueOf(numberValue(itemsOrPending)));
                tvActiveAds.setText(String.valueOf(numberValue(data.get("activeAds"))));
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                if (getView() != null) {
                    Toast.makeText(requireContext(), "Failed to load dashboard", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void loadPendingKyc() {
        progressKyc.setVisibility(View.VISIBLE);
        tvNoKyc.setVisibility(View.GONE);

        api.getPendingKyc().enqueue(new Callback<List<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<List<Map<String, Object>>> call, Response<List<Map<String, Object>>> response) {
                if (getView() == null) {
                    return;
                }
                progressKyc.setVisibility(View.GONE);
                List<Map<String, Object>> users = response.body();
                if (response.isSuccessful() && users != null && !users.isEmpty()) {
                    rvPendingKyc.setAdapter(new KycAdapter(users));
                    tvNoKyc.setVisibility(View.GONE);
                } else {
                    tvNoKyc.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<List<Map<String, Object>>> call, Throwable t) {
                if (getView() == null) {
                    return;
                }
                progressKyc.setVisibility(View.GONE);
                tvNoKyc.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadFraudFlags() {
        tvNoFlags.setVisibility(View.GONE);
        api.getOpenFlags().enqueue(new Callback<List<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<List<Map<String, Object>>> call, Response<List<Map<String, Object>>>
                    response) {
                if (getView() == null) {
                    return;
                }
                List<Map<String, Object>> flags = response.body();
                if (response.isSuccessful() && flags != null && !flags.isEmpty()) {
                    rvFraudFlags.setAdapter(new FlagAdapter(flags));
                    tvNoFlags.setVisibility(View.GONE);
                } else {
                    tvNoFlags.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<List<Map<String, Object>>> call, Throwable t) {
                if (getView() != null) {
                    tvNoFlags.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void loadAds() {
        tvNoAds.setVisibility(View.GONE);
        api.getAdminAds().enqueue(new Callback<List<AdTemplate>>() {
            @Override
            public void onResponse(Call<List<AdTemplate>> call, Response<List<AdTemplate>> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    rvAds.setAdapter(new AdAdapter(response.body()));
                    tvNoAds.setVisibility(View.GONE);
                } else {
                    rvAds.setAdapter(null);
                    tvNoAds.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<List<AdTemplate>> call, Throwable t) {
                if (getView() != null) {
                    rvAds.setAdapter(null);
                    tvNoAds.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void showCreateAdDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_create_ad, null, false);
        EditText etTitle = dialogView.findViewById(R.id.etAdTitle);
        EditText etSubtitle = dialogView.findViewById(R.id.etAdSubtitle);
        EditText etCta = dialogView.findViewById(R.id.etAdCta);
        EditText etUrl = dialogView.findViewById(R.id.etAdUrl);
        EditText etPriority = dialogView.findViewById(R.id.etAdPriority);
        EditText etBgColor = dialogView.findViewById(R.id.etAdBgColor);

        new AlertDialog.Builder(requireContext())
                .setTitle("Create Ad Template")
                .setView(dialogView)
                .setPositiveButton("Create", (dialog, which) -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("title", etTitle.getText().toString().trim());
                    putIfNotBlank(body, "subtitle", etSubtitle.getText().toString());
                    putIfNotBlank(body, "ctaText", etCta.getText().toString());
                    putIfNotBlank(body, "targetUrl", etUrl.getText().toString());
                    putIfNotBlank(body, "backgroundColor", etBgColor.getText().toString());
                    body.put("priority", parseInt(etPriority.getText().toString().trim(), 0));
                    body.put("active", true);

                    api.createAdminAd(body).enqueue(new Callback<AdTemplate>() {
                        @Override
                        public void onResponse(Call<AdTemplate> call, Response<AdTemplate> response) {
                            if (getView() == null) {
                                return;
                            }
                            if (response.isSuccessful()) {
                                Toast.makeText(requireContext(), "Ad template created", Toast.LENGTH_SHORT).show();
                                loadAds();
                                loadDashboard();
                            } else {
                                Toast.makeText(requireContext(), "Failed to create ad", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<AdTemplate> call, Throwable t) {
                            if (getView() != null) {
                                Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAdActionsDialog(AdTemplate ad) {
        String stateAction = ad.active ? "Pause Ad" : "Activate Ad";
        String[] actions = new String[] { stateAction, "Edit", "Delete" };

        new AlertDialog.Builder(requireContext())
                .setTitle(value(ad.title, "Ad template"))
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) {
                        toggleAd(ad);
                    } else if (which == 1) {
                        showEditAdDialog(ad);
                    } else {
                        deleteAd(ad);
                    }
                })
                .show();
    }

    private void toggleAd(AdTemplate ad) {
        api.setAdminAdActive(ad.id, Map.of("active", !ad.active)).enqueue(new Callback<AdTemplate>() {
            @Override
            public void onResponse(Call<AdTemplate> call, Response<AdTemplate> response) {
                if (getView() == null) {
                    return;
                }
                if (response.isSuccessful()) {
                    Toast.makeText(requireContext(), "Ad status updated", Toast.LENGTH_SHORT).show();
                    loadAds();
                    loadDashboard();
                } else {
                    Toast.makeText(requireContext(), "Could not update ad", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<AdTemplate> call, Throwable t) {
                if (getView() != null) {
                    Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showEditAdDialog(AdTemplate ad) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_create_ad, null, false);
        EditText etTitle = dialogView.findViewById(R.id.etAdTitle);
        EditText etSubtitle = dialogView.findViewById(R.id.etAdSubtitle);
        EditText etCta = dialogView.findViewById(R.id.etAdCta);
        EditText etUrl = dialogView.findViewById(R.id.etAdUrl);
        EditText etPriority = dialogView.findViewById(R.id.etAdPriority);
        EditText etBgColor = dialogView.findViewById(R.id.etAdBgColor);

        etTitle.setText(value(ad.title, ""));
        etSubtitle.setText(value(ad.subtitle, ""));
        etCta.setText(value(ad.ctaText, ""));
        etUrl.setText(value(ad.targetUrl, ""));
        etPriority.setText(String.valueOf(ad.priority));
        etBgColor.setText(value(ad.backgroundColor, "#156D8A"));

        new AlertDialog.Builder(requireContext())
                .setTitle("Edit Ad Template")
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    Map<String, Object> body = new HashMap<>();
                    body.put("title", etTitle.getText().toString().trim());
                    putIfNotBlank(body, "subtitle", etSubtitle.getText().toString());
                    putIfNotBlank(body, "ctaText", etCta.getText().toString());
                    putIfNotBlank(body, "targetUrl", etUrl.getText().toString());
                    putIfNotBlank(body, "backgroundColor", etBgColor.getText().toString());
                    body.put("priority", parseInt(etPriority.getText().toString().trim(), ad.priority));
                    body.put("active", ad.active);

                    api.updateAdminAd(ad.id, body).enqueue(new Callback<AdTemplate>() {
                        @Override
                        public void onResponse(Call<AdTemplate> call, Response<AdTemplate> response) {
                            if (getView() == null) {
                                return;
                            }
                            if (response.isSuccessful()) {
                                Toast.makeText(requireContext(), "Ad updated", Toast.LENGTH_SHORT).show();
                                loadAds();
                            } else {
                                Toast.makeText(requireContext(), "Failed to update ad", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<AdTemplate> call, Throwable t) {
                            if (getView() != null) {
                                Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteAd(AdTemplate ad) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete ad?")
                .setMessage("This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> api.deleteAdminAd(ad.id)
                        .enqueue(new Callback<Map<String, String>>() {
                            @Override
                            public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                                if (getView() == null) {
                                    return;
                                }
                                if (response.isSuccessful()) {
                                    Toast.makeText(requireContext(), "Ad deleted", Toast.LENGTH_SHORT).show();
                                    loadAds();
                                    loadDashboard();
                                } else {
                                    Toast.makeText(requireContext(), "Failed to delete ad", Toast.LENGTH_SHORT).show();
                                }
                            }

                            @Override
                            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                                if (getView() != null) {
                                    Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                                }
                            }
                        }))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int parseInt(String raw, int fallback) {
        try {
            return Integer.parseInt(raw);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private void putIfNotBlank(Map<String, Object> body, String key, String raw) {
        if (raw == null) {
            return;
        }
        String value = raw.trim();
        if (!value.isEmpty()) {
            body.put(key, value);
        }
    }

    private int numberValue(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return 0;
    }

    private class KycAdapter extends RecyclerView.Adapter<KycAdapter.VH> {
        private final List<Map<String, Object>> users;

        KycAdapter(List<Map<String, Object>> users) {
            this.users = users;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_admin_row, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Map<String, Object> user = users.get(position);
            String name = value(user.get("fullName"), "Unknown");
            String userId = value(user.get("id"), "");
            String status = value(user.get("kycStatus"), "SUBMITTED");

            holder.tvTitle.setText(name);
            holder.tvSubtitle.setText("KYC status: " + status + " | tap for review");
            holder.tvMeta.setText("ID: " + userId);
            holder.tvStatus.setText("KYC");

            holder.itemView.setOnClickListener(v -> openUserDetailDialog(position, userId));
        }

        @Override
        public int getItemCount() {
            return users.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvTitle;
            TextView tvSubtitle;
            TextView tvMeta;
            TextView tvStatus;

            VH(View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvTitle);
                tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
                tvMeta = itemView.findViewById(R.id.tvMeta);
                tvStatus = itemView.findViewById(R.id.tvStatus);
            }
        }

        private void openUserDetailDialog(int position, String userId) {
            api.getAdminUserProfile(userId).enqueue(new Callback<Map<String, Object>>() {
                @Override
                public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                    if (getView() == null || !response.isSuccessful() || response.body() == null) {
                        return;
                    }

                    Map<String, Object> profile = response.body();
                    String name = value(profile.get("fullName"), "Unknown");
                    String phone = value(profile.get("phone"), "-");
                    String email = value(profile.get("email"), "-");
                    String collegeEmail = value(profile.get("collegeEmail"), "-");
                    String photoUrl = value(profile.get("aadhaarPhotoUrl"), "-");
                    String videoUrl = value(profile.get("aadhaarVideoUrl"), "-");
                    String trust = String.valueOf(numberValue(profile.get("trustLevel")));

                    android.widget.ScrollView scrollView = new android.widget.ScrollView(requireContext());
                    android.widget.LinearLayout layout = new android.widget.LinearLayout(requireContext());
                    layout.setOrientation(android.widget.LinearLayout.VERTICAL);
                    layout.setPadding(50, 20, 50, 20);

                    android.widget.TextView tvDetails = new android.widget.TextView(requireContext());
                    String details = "Phone: " + phone + "\n"
                            + "Email: " + email + "\n"
                            + "College: " + collegeEmail + "\n"
                            + "Trust Level: " + trust;
                    tvDetails.setText(details);
                    tvDetails.setTextSize(14f);
                    layout.addView(tvDetails);

                    android.widget.ImageView ivAadhaar = new android.widget.ImageView(requireContext());
                    ivAadhaar.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT, 500));
                    ivAadhaar.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                    ivAadhaar.setPadding(0, 30, 0, 30);
                    com.bumptech.glide.Glide.with(requireContext())
                            .load(photoUrl)
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .into(ivAadhaar);
                    layout.addView(ivAadhaar);

                    android.widget.Button btnVideo = new android.widget.Button(requireContext());
                    btnVideo.setText("Watch Selfie Video");
                    btnVideo.setOnClickListener(v -> {
                        try {
                            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(videoUrl));
                            startActivity(intent);
                        } catch (Exception e) {
                            Toast.makeText(requireContext(), "Invalid video URL", Toast.LENGTH_SHORT).show();
                        }
                    });
                    layout.addView(btnVideo);
                    scrollView.addView(layout);

                    new AlertDialog.Builder(requireContext())
                            .setTitle(name)
                            .setView(scrollView)
                            .setPositiveButton("Approve", (dialog, which) -> approveKyc(position, userId))
                            .setNeutralButton("Reject", (dialog, which) -> rejectKyc(position, userId))
                            .setNegativeButton("Close", null)
                            .show();
                }

                @Override
                public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                    if (getView() != null) {
                        Toast.makeText(requireContext(), "Could not load user profile", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        private void approveKyc(int position, String userId) {
            api.approveKyc(userId, Map.of("note", "Approved from admin app")).enqueue(new Callback<Map<String, String>>() {
                @Override
                public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    if (getView() == null) {
                        return;
                    }
                    if (response.isSuccessful()) {
                        users.remove(position);
                        notifyItemRemoved(position);
                        if (users.isEmpty()) {
                            tvNoKyc.setVisibility(View.VISIBLE);
                        }
                        Toast.makeText(requireContext(), "KYC approved", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), "Failed to approve KYC", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    if (getView() != null) {
                        Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        private void rejectKyc(int position, String userId) {
            api.rejectKyc(userId, Map.of("reason", "Rejected by admin")).enqueue(new Callback<Map<String, String>>() {
                @Override
                public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    if (getView() == null) {
                        return;
                    }
                    if (response.isSuccessful()) {
                        users.remove(position);
                        notifyItemRemoved(position);
                        if (users.isEmpty()) {
                            tvNoKyc.setVisibility(View.VISIBLE);
                        }
                        Toast.makeText(requireContext(), "KYC rejected", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), "Failed to reject KYC", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    if (getView() != null) {
                        Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        private void blockUser(int position, String userId) {
            api.blockUser(userId, new HashMap<>()).enqueue(new Callback<Map<String, String>>() {
                @Override
                public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    if (getView() == null) {
                        return;
                    }
                    if (response.isSuccessful()) {
                        users.remove(position);
                        notifyItemRemoved(position);
                        if (users.isEmpty()) {
                            tvNoKyc.setVisibility(View.VISIBLE);
                        }
                        Toast.makeText(requireContext(), "User blocked", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), "Failed to block user", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    if (getView() != null) {
                        Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
    }

    private class FlagAdapter extends RecyclerView.Adapter<FlagAdapter.VH> {
        private final List<Map<String, Object>> flags;

        FlagAdapter(List<Map<String, Object>> flags) {
            this.flags = flags;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_admin_row, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Map<String, Object> flag = flags.get(position);
            String reason = value(flag.get("reason"), "Flagged event");
            String flagId = value(flag.get("id"), "");

            holder.tvTitle.setText(reason);
            holder.tvSubtitle.setText("Tap to resolve this safety flag");
            holder.tvMeta.setText("Flag ID: " + flagId);
            holder.tvStatus.setText("OPEN");

            holder.itemView.setOnClickListener(v -> api.resolveFlag(flagId).enqueue(new Callback<Map<String, String>>() {
                @Override
                public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    if (getView() == null) {
                        return;
                    }
                    if (response.isSuccessful()) {
                        flags.remove(position);
                        notifyItemRemoved(position);
                        if (flags.isEmpty()) {
                            tvNoFlags.setVisibility(View.VISIBLE);
                        }
                        Toast.makeText(requireContext(), "Flag resolved", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), "Failed to resolve flag", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    if (getView() != null) {
                        Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                    }
                }
            }));
        }

        @Override
        public int getItemCount() {
            return flags.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvTitle;
            TextView tvSubtitle;
            TextView tvMeta;
            TextView tvStatus;

            VH(View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvTitle);
                tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
                tvMeta = itemView.findViewById(R.id.tvMeta);
                tvStatus = itemView.findViewById(R.id.tvStatus);
            }
        }
    }

    private class AdAdapter extends RecyclerView.Adapter<AdAdapter.VH> {
        private final List<AdTemplate> ads;

        AdAdapter(List<AdTemplate> ads) {
            this.ads = ads;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_admin_row, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            AdTemplate ad = ads.get(position);
            holder.tvTitle.setText(value(ad.title, "Untitled ad"));
            holder.tvSubtitle.setText(value(ad.subtitle, "No subtitle"));
            holder.tvMeta.setText("Priority: " + ad.priority + " | CTA: " + value(ad.ctaText, "Explore"));
            holder.tvStatus.setText(ad.active ? "ACTIVE" : "PAUSED");

            holder.itemView.setOnClickListener(v -> showAdActionsDialog(ad));
        }

        @Override
        public int getItemCount() {
            return ads.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView tvTitle;
            TextView tvSubtitle;
            TextView tvMeta;
            TextView tvStatus;

            VH(View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvTitle);
                tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
                tvMeta = itemView.findViewById(R.id.tvMeta);
                tvStatus = itemView.findViewById(R.id.tvStatus);
            }
        }
    }

    private String value(Object obj, String fallback) {
        return obj != null ? obj.toString() : fallback;
    }
}
