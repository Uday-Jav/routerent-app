package com.sharerent.ui.admin;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.sharerent.R;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * AdminFragment — Admin dashboard for managing the app.
 * Features: dashboard stats, KYC approval, fraud flags, user management.
 */
public class AdminFragment extends Fragment {

    private TextView tvTotalUsers, tvTotalItems, tvNoKyc, tvNoFlags;
    private RecyclerView rvPendingKyc, rvFraudFlags;
    private ProgressBar progressKyc;
    private ShareRentApi api;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin, container, false);

        tvTotalUsers = view.findViewById(R.id.tvTotalUsers);
        tvTotalItems = view.findViewById(R.id.tvTotalItems);
        tvNoKyc = view.findViewById(R.id.tvNoKyc);
        tvNoFlags = view.findViewById(R.id.tvNoFlags);
        rvPendingKyc = view.findViewById(R.id.rvPendingKyc);
        rvFraudFlags = view.findViewById(R.id.rvFraudFlags);
        progressKyc = view.findViewById(R.id.progressKyc);

        rvPendingKyc.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvFraudFlags.setLayoutManager(new LinearLayoutManager(requireContext()));

        MaterialButton btnRefresh = view.findViewById(R.id.btnRefreshDashboard);
        btnRefresh.setOnClickListener(v -> loadAll());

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
    }

    private void loadDashboard() {
        api.getAdminDashboard().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (getView() == null)
                    return;
                if (response.isSuccessful() && response.body() != null) {
                    Map<String, Object> data = response.body();
                    Object users = data.get("totalUsers");
                    Object items = data.get("totalItems");
                    tvTotalUsers.setText(users != null ? String.valueOf(((Number) users).intValue()) : "0");
                    tvTotalItems.setText(items != null ? String.valueOf(((Number) items).intValue()) : "0");
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                if (getView() == null)
                    return;
                Toast.makeText(requireContext(), "Failed to load dashboard", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadPendingKyc() {
        progressKyc.setVisibility(View.VISIBLE);
        tvNoKyc.setVisibility(View.GONE);

        api.getPendingKyc().enqueue(new Callback<List<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<List<Map<String, Object>>> call,
                    Response<List<Map<String, Object>>> response) {
                if (getView() == null)
                    return;
                progressKyc.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    List<Map<String, Object>> kycList = response.body();
                    rvPendingKyc.setAdapter(new KycAdapter(kycList));
                } else {
                    tvNoKyc.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<List<Map<String, Object>>> call, Throwable t) {
                if (getView() == null)
                    return;
                progressKyc.setVisibility(View.GONE);
                tvNoKyc.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadFraudFlags() {
        api.getOpenFlags().enqueue(new Callback<List<Map<String, Object>>>() {
            @Override
            public void onResponse(Call<List<Map<String, Object>>> call,
                    Response<List<Map<String, Object>>> response) {
                if (getView() == null)
                    return;

                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    List<Map<String, Object>> flags = response.body();
                    rvFraudFlags.setAdapter(new FlagAdapter(flags));
                } else {
                    tvNoFlags.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<List<Map<String, Object>>> call, Throwable t) {
                if (getView() == null)
                    return;
                tvNoFlags.setVisibility(View.VISIBLE);
            }
        });
    }

    // ── KYC Adapter ──────────────────────────────────────────────────

    private class KycAdapter extends RecyclerView.Adapter<KycAdapter.VH> {
        private final List<Map<String, Object>> items;

        KycAdapter(List<Map<String, Object>> items) {
            this.items = items;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(android.R.layout.simple_list_item_2, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Map<String, Object> kyc = items.get(position);
            String name = kyc.get("fullName") != null ? kyc.get("fullName").toString() : "Unknown";
            String userId = kyc.get("id") != null ? kyc.get("id").toString() : "";
            holder.text1.setText("👤 " + name);
            holder.text2.setText("Tap to approve KYC");

            holder.itemView.setOnClickListener(v -> {
                Map<String, String> body = new HashMap<>();
                body.put("type", "aadhaar");

                // Dialog to either approve KYC or block user
                new android.app.AlertDialog.Builder(requireContext())
                        .setTitle("Action for " + name)
                        .setItems(new String[] { "Approve KYC", "Block Fake User" }, (dialog, which) -> {
                            if (which == 0) {
                                api.approveKyc(userId, body).enqueue(new Callback<Map<String, String>>() {
                                    @Override
                                    public void onResponse(Call<Map<String, String>> call,
                                            Response<Map<String, String>> response) {
                                        if (getView() == null)
                                            return;
                                        if (response.isSuccessful()) {
                                            Toast.makeText(requireContext(), "✅ KYC Approved", Toast.LENGTH_SHORT)
                                                    .show();
                                            items.remove(position);
                                            notifyItemRemoved(position);
                                            if (items.isEmpty())
                                                tvNoKyc.setVisibility(View.VISIBLE);
                                        } else {
                                            Toast.makeText(requireContext(), "Failed to approve", Toast.LENGTH_SHORT)
                                                    .show();
                                        }
                                    }

                                    @Override
                                    public void onFailure(Call<Map<String, String>> call, Throwable t) {
                                        Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                                    }
                                });
                            } else {
                                // Block user
                                api.blockUser(userId, new HashMap<>()).enqueue(new Callback<Map<String, String>>() {
                                    @Override
                                    public void onResponse(Call<Map<String, String>> call,
                                            Response<Map<String, String>> response) {
                                        if (getView() == null)
                                            return;
                                        if (response.isSuccessful()) {
                                            Toast.makeText(requireContext(), "⛔ User Blocked successfully",
                                                    Toast.LENGTH_SHORT).show();
                                            items.remove(position);
                                            notifyItemRemoved(position);
                                            if (items.isEmpty())
                                                tvNoKyc.setVisibility(View.VISIBLE);
                                        } else {
                                            Toast.makeText(requireContext(), "Failed to block user", Toast.LENGTH_SHORT)
                                                    .show();
                                        }
                                    }

                                    @Override
                                    public void onFailure(Call<Map<String, String>> call, Throwable t) {
                                        Toast.makeText(requireContext(), "Network error: " + t.getMessage(),
                                                Toast.LENGTH_SHORT).show();
                                    }
                                });
                            }
                        })
                        .show();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView text1, text2;

            VH(View v) {
                super(v);
                text1 = v.findViewById(android.R.id.text1);
                text2 = v.findViewById(android.R.id.text2);
            }
        }
    }

    // ── Fraud Flag Adapter ──────────────────────────────────────────

    private class FlagAdapter extends RecyclerView.Adapter<FlagAdapter.VH> {
        private final List<Map<String, Object>> items;

        FlagAdapter(List<Map<String, Object>> items) {
            this.items = items;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(android.R.layout.simple_list_item_2, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Map<String, Object> flag = items.get(position);
            String reason = flag.get("reason") != null ? flag.get("reason").toString() : "Flagged";
            String flagId = flag.get("id") != null ? flag.get("id").toString() : "";
            holder.text1.setText("🚩 " + reason);
            holder.text2.setText("Tap to resolve");

            holder.itemView.setOnClickListener(v -> {
                // Determine user ID if present in flag payload
                Object reporterInfo = flag.get("reportedBy");
                String userIdToBlock = null;
                if (flag.get("reportedUserId") != null) {
                    userIdToBlock = flag.get("reportedUserId").toString();
                } // The exact schema depends on FraudFlag.java payload

                final String finalUserId = userIdToBlock;
                String[] options = finalUserId != null
                        ? new String[] { "Resolve Flag", "Block Reported User" }
                        : new String[] { "Resolve Flag" };

                new android.app.AlertDialog.Builder(requireContext())
                        .setTitle("Fraud Action")
                        .setItems(options, (dialog, which) -> {
                            if (which == 0) {
                                api.resolveFlag(flagId).enqueue(new Callback<Map<String, String>>() {
                                    @Override
                                    public void onResponse(Call<Map<String, String>> call,
                                            Response<Map<String, String>> response) {
                                        if (getView() == null)
                                            return;
                                        if (response.isSuccessful()) {
                                            Toast.makeText(requireContext(), "✅ Flag Resolved", Toast.LENGTH_SHORT)
                                                    .show();
                                            items.remove(position);
                                            notifyItemRemoved(position);
                                            if (items.isEmpty())
                                                tvNoFlags.setVisibility(View.VISIBLE);
                                        }
                                    }

                                    @Override
                                    public void onFailure(Call<Map<String, String>> call, Throwable t) {
                                        Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT).show();
                                    }
                                });
                            } else if (which == 1 && finalUserId != null) {
                                api.blockUser(finalUserId, new HashMap<>())
                                        .enqueue(new Callback<Map<String, String>>() {
                                            @Override
                                            public void onResponse(Call<Map<String, String>> call,
                                                    Response<Map<String, String>> response) {
                                                if (getView() == null)
                                                    return;
                                                if (response.isSuccessful()) {
                                                    Toast.makeText(requireContext(), "⛔ User Blocked successfully",
                                                            Toast.LENGTH_SHORT).show();
                                                } else {
                                                    Toast.makeText(requireContext(), "Failed to block user",
                                                            Toast.LENGTH_SHORT).show();
                                                }
                                            }

                                            @Override
                                            public void onFailure(Call<Map<String, String>> call, Throwable t) {
                                                Toast.makeText(requireContext(), "Network error", Toast.LENGTH_SHORT)
                                                        .show();
                                            }
                                        });
                            }
                        })
                        .show();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            TextView text1, text2;

            VH(View v) {
                super(v);
                text1 = v.findViewById(android.R.id.text1);
                text2 = v.findViewById(android.R.id.text2);
            }
        }
    }
}
