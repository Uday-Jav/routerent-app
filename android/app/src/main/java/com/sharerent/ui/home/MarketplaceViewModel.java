package com.sharerent.ui.home;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.sharerent.data.model.Item;
import com.sharerent.data.repository.MarketplaceRepository;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MarketplaceViewModel extends ViewModel {

    private static final int PAGE_SIZE = 20;
    private static final Map<String, CacheEntry> CACHE = new ConcurrentHashMap<>();

    private final MutableLiveData<MarketplaceUiState> uiState =
            new MutableLiveData<>(MarketplaceUiState.idle());
    private final MarketplaceRepository repository = new MarketplaceRepository();
    private final Gson gson = new Gson();
    private final List<MarketplaceItem> loadedItems = new ArrayList<>();

    private Call<?> activeCall;
    private String activeCategory;
    private String activeQuery;
    private String activeKey;
    private int nextPage = 0;
    private boolean hasMorePages = true;
    private boolean loading;

    public LiveData<MarketplaceUiState> getUiState() {
        return uiState;
    }

    public void load(String category, String query, boolean forceRefresh) {
        String normalizedCategory = blankToNull(category);
        String normalizedQuery = blankToNull(query);
        String newKey = buildKey(normalizedCategory, normalizedQuery);

        if (!forceRefresh && newKey.equals(activeKey) && (!loadedItems.isEmpty() || loading)) {
            return;
        }

        activeCategory = normalizedCategory;
        activeQuery = normalizedQuery;
        activeKey = newKey;

        if (!forceRefresh) {
            CacheEntry cached = CACHE.get(newKey);
            if (cached != null) {
                loadedItems.clear();
                loadedItems.addAll(cached.items);
                nextPage = cached.nextPage;
                hasMorePages = cached.hasMorePages;
                uiState.setValue(MarketplaceUiState.success(new ArrayList<>(loadedItems), cached.emptyMessage));
                return;
            }
        }

        loadedItems.clear();
        nextPage = 0;
        hasMorePages = true;
        cancelActiveCall();

        if (normalizedQuery != null) {
            searchItems(normalizedQuery);
        } else {
            loadPage(0);
        }
    }

    public void retry() {
        load(activeCategory, activeQuery, true);
    }

    public void loadNextPage() {
        if (loading || activeQuery != null || !hasMorePages) {
            return;
        }
        loadPage(nextPage);
    }

    private void searchItems(String query) {
        loading = true;
        uiState.setValue(MarketplaceUiState.loading(Collections.emptyList()));

        activeCall = repository.searchMarketplaceItems(query, PAGE_SIZE, new MarketplaceRepository.ResultCallback<>() {
            @Override
            public void onSuccess(List<MarketplaceItem> data) {
                loading = false;
                loadedItems.clear();
                loadedItems.addAll(data != null ? data : Collections.emptyList());
                hasMorePages = false;
                nextPage = 1;
                updateCache();
                uiState.setValue(MarketplaceUiState.success(
                        new ArrayList<>(loadedItems),
                        loadedItems.isEmpty() ? "No listings matched this search yet." : null));
            }

            @Override
            public void onError(String message, boolean offline) {
                loading = false;
                uiState.setValue(MarketplaceUiState.error(
                        Collections.emptyList(),
                        message,
                        offline));
            }
        });
    }

    private void loadPage(int page) {
        boolean firstPage = page == 0 && loadedItems.isEmpty();
        loading = true;
        uiState.setValue(firstPage
                ? MarketplaceUiState.loading(Collections.emptyList())
                : MarketplaceUiState.loadingMore(new ArrayList<>(loadedItems)));

        activeCall = repository.getItemsPaged(activeCategory, page, PAGE_SIZE, new MarketplaceRepository.ResultCallback<>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                loading = false;

                if (data == null) {
                    uiState.setValue(MarketplaceUiState.error(
                            new ArrayList<>(loadedItems),
                            page == 0 ? "We couldn't load the marketplace right now."
                                    : "More listings couldn't be loaded.",
                            false));
                    return;
                }

                List<MarketplaceItem> mappedItems = mapItems(data.get("content"));
                if (page == 0) {
                    loadedItems.clear();
                }
                mergeItems(mappedItems);
                boolean lastPage = parseLastPage(data);
                hasMorePages = !lastPage && !mappedItems.isEmpty();
                nextPage = page + 1;
                updateCache();
                uiState.setValue(MarketplaceUiState.success(
                        new ArrayList<>(loadedItems),
                        loadedItems.isEmpty() ? "No live listings are available in this category yet." : null));
            }

            @Override
            public void onError(String message, boolean offline) {
                loading = false;
                uiState.setValue(MarketplaceUiState.error(
                        new ArrayList<>(loadedItems),
                        page == 0 ? message : "We couldn't load more listings right now.",
                        page == 0 && offline));
            }
        });
    }

    private void mergeItems(List<MarketplaceItem> incomingItems) {
        LinkedHashMap<String, MarketplaceItem> merged = new LinkedHashMap<>();
        for (MarketplaceItem item : loadedItems) {
            if (item != null && item.itemId != null) {
                merged.put(item.itemId, item);
            }
        }
        for (MarketplaceItem item : incomingItems) {
            if (item != null && item.itemId != null) {
                merged.put(item.itemId, item);
            }
        }
        loadedItems.clear();
        loadedItems.addAll(merged.values());
    }

    private List<MarketplaceItem> mapItems(Object rawContent) {
        if (rawContent == null) {
            return Collections.emptyList();
        }

        Type listType = new TypeToken<List<Item>>() { }.getType();
        List<Item> items = gson.fromJson(gson.toJson(rawContent), listType);
        if (items == null || items.isEmpty()) {
            return Collections.emptyList();
        }

        List<MarketplaceItem> mapped = new ArrayList<>();
        for (Item item : items) {
            MarketplaceItem card = new MarketplaceItem();
            card.itemId = item.id;
            card.title = item.title;
            card.imageUrl = item.getFirstPhoto();
            card.pricePerDay = item.pricePerDay;
            card.ownerName = item.owner != null ? item.owner.fullName : null;
            card.ownerRating = item.owner != null ? item.owner.rating : 0;
            card.location = item.locationAddress;
            mapped.add(card);
        }
        return mapped;
    }

    private boolean parseLastPage(Map<String, Object> payload) {
        Object last = payload.get("last");
        if (last instanceof Boolean lastPage) {
            return lastPage;
        }
        Boolean parsed = gson.fromJson(gson.toJson(last), Boolean.class);
        return Boolean.TRUE.equals(parsed);
    }

    private void updateCache() {
        CACHE.put(activeKey, new CacheEntry(
                new ArrayList<>(loadedItems),
                nextPage,
                hasMorePages,
                loadedItems.isEmpty() ? "No live listings are available in this category yet." : null));
    }

    private void cancelActiveCall() {
        if (activeCall != null) {
            activeCall.cancel();
            activeCall = null;
        }
    }

    private String blankToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String buildKey(String category, String query) {
        return (category == null ? "all" : category) + "::" + (query == null ? "" : query.toLowerCase());
    }

    @Override
    protected void onCleared() {
        cancelActiveCall();
    }

    private static final class CacheEntry {
        private final List<MarketplaceItem> items;
        private final int nextPage;
        private final boolean hasMorePages;
        private final String emptyMessage;

        private CacheEntry(List<MarketplaceItem> items, int nextPage, boolean hasMorePages, String emptyMessage) {
            this.items = items;
            this.nextPage = nextPage;
            this.hasMorePages = hasMorePages;
            this.emptyMessage = emptyMessage;
        }
    }

    public static final class MarketplaceUiState {
        public final List<MarketplaceItem> items;
        public final boolean initialLoading;
        public final boolean loadingMore;
        public final boolean offline;
        public final String message;

        private MarketplaceUiState(List<MarketplaceItem> items, boolean initialLoading, boolean loadingMore,
                                   boolean offline, String message) {
            this.items = items;
            this.initialLoading = initialLoading;
            this.loadingMore = loadingMore;
            this.offline = offline;
            this.message = message;
        }

        public boolean showEmptyState() {
            return !initialLoading && !offline && items.isEmpty() && message != null
                    && message.toLowerCase().contains("no ");
        }

        public boolean showErrorState() {
            return !initialLoading && !offline && items.isEmpty() && !showEmptyState() && message != null;
        }

        public static MarketplaceUiState idle() {
            return new MarketplaceUiState(Collections.emptyList(), false, false, false, null);
        }

        public static MarketplaceUiState loading(List<MarketplaceItem> items) {
            return new MarketplaceUiState(items, true, false, false, null);
        }

        public static MarketplaceUiState loadingMore(List<MarketplaceItem> items) {
            return new MarketplaceUiState(items, false, true, false, null);
        }

        public static MarketplaceUiState success(List<MarketplaceItem> items, String message) {
            return new MarketplaceUiState(items, false, false, false, message);
        }

        public static MarketplaceUiState error(List<MarketplaceItem> items, String message, boolean offline) {
            return new MarketplaceUiState(items, false, false, offline, message);
        }
    }
}
