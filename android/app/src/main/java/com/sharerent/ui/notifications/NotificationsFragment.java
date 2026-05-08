package com.sharerent.ui.notifications;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.facebook.shimmer.ShimmerFrameLayout;
import com.sharerent.R;
import com.sharerent.data.model.Notification;
import com.sharerent.notification.NotificationIntents;
import com.sharerent.util.ActivityLauncher;
import com.sharerent.util.NavigationHelper;
import com.sharerent.util.UiFeedback;

public class NotificationsFragment extends Fragment {

    private NotificationsViewModel viewModel;
    private NotificationAdapter adapter;
    private SwipeRefreshLayout swipeRefresh;
    private View emptyState;
    private ShimmerFrameLayout shimmerLayout;
    private RecyclerView recyclerView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(NotificationsViewModel.class);

        Toolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(android.R.drawable.ic_menu_revert);
        toolbar.setNavigationOnClickListener(v -> requireActivity().onBackPressed());

        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        emptyState = view.findViewById(R.id.emptyState);
        shimmerLayout = view.findViewById(R.id.shimmerViewContainer);
        recyclerView = view.findViewById(R.id.rvNotifications);

        adapter = new NotificationAdapter(notification -> {
            if (!notification.isRead) {
                notification.isRead = true;
                viewModel.markAsRead(notification.id);
                adapter.notifyDataSetChanged();
            }
            openNotification(notification);
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Notification notification = adapter.getCurrentList().get(position);
                viewModel.deleteNotification(notification.id);
            }
        }).attachToRecyclerView(recyclerView);

        swipeRefresh.setOnRefreshListener(() -> viewModel.fetchNotifications());

        observeData();
        viewModel.fetchNotifications();
    }

    private void observeData() {
        viewModel.getNotifications().observe(getViewLifecycleOwner(), notifications -> {
            swipeRefresh.setRefreshing(false);
            if (notifications == null || notifications.isEmpty()) {
                emptyState.setVisibility(View.VISIBLE);
                recyclerView.setVisibility(View.GONE);
            } else {
                emptyState.setVisibility(View.GONE);
                recyclerView.setVisibility(View.VISIBLE);
                adapter.submitList(notifications);
            }
        });

        viewModel.isLoading().observe(getViewLifecycleOwner(), isLoading -> {
            if (isLoading && adapter.getItemCount() == 0) {
                shimmerLayout.setVisibility(View.VISIBLE);
                shimmerLayout.startShimmer();
                recyclerView.setVisibility(View.GONE);
                emptyState.setVisibility(View.GONE);
            } else {
                shimmerLayout.stopShimmer();
                shimmerLayout.setVisibility(View.GONE);
            }
        });

        viewModel.getError().observe(getViewLifecycleOwner(), error -> {
            swipeRefresh.setRefreshing(false);
            if (error != null) {
                UiFeedback.showRetry(this, recyclerView, error, viewModel::fetchNotifications);
                if (adapter.getItemCount() == 0) {
                    emptyState.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void openNotification(Notification notification) {
        if (notification == null) {
            return;
        }

        String bookingId = notification.referenceId;
        if (NotificationIntents.shouldOpenChat(notification.type, bookingId, notification.chatId)) {
            Intent chatIntent = NotificationIntents.createChatIntent(
                    requireContext(),
                    bookingId,
                    notification.chatId,
                    notification.actorUserId,
                    null,
                    false);
            ActivityLauncher.safeStartActivity(this, chatIntent, "Notification -> chat", "We couldn't open chat right now.");
            return;
        }

        int destinationId = NotificationIntents.resolveMainDestination(notification.type);
        String itemId = "NEW_ITEM".equalsIgnoreCase(notification.type) ? notification.referenceId : null;
        Bundle args = null;
        if (itemId != null && !itemId.trim().isEmpty()) {
            args = new Bundle();
            args.putString("itemId", itemId);
            destinationId = R.id.navigation_item_detail;
        }
        boolean navigated = NavigationHelper.safeNavigate(this, destinationId, args, "Notification click");
        if (!navigated) {
            UiFeedback.showMessage(this, getView(), "We couldn't open that notification right now.");
        }
    }
}
