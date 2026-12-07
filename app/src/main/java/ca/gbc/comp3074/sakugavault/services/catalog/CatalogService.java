package ca.gbc.comp3074.sakugavault.services.catalog;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.VisibleForTesting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiClient;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.SakugaVaultApi;
import ca.gbc.comp3074.sakugavault.api.dto.AnimeCardDto;
import ca.gbc.comp3074.sakugavault.api.dto.CatalogHeroDto;
import ca.gbc.comp3074.sakugavault.api.dto.CatalogSearchResponseDto;
import ca.gbc.comp3074.sakugavault.api.dto.CommentPostedDto;
import ca.gbc.comp3074.sakugavault.api.dto.GenreRailDto;
import ca.gbc.comp3074.sakugavault.api.dto.HomeCatalogDto;
import ca.gbc.comp3074.sakugavault.api.dto.PostCommentRequestDto;
import ca.gbc.comp3074.sakugavault.data.local.CachedHomeDao;
import ca.gbc.comp3074.sakugavault.data.local.CachedHomeItem;
import ca.gbc.comp3074.sakugavault.data.local.SakugaVaultDatabase;

public final class CatalogService implements ICatalogService {

    private final SakugaVaultApi api;
    private final CachedHomeDao cache;
    private final Executor io;
    private final Executor main;

    public CatalogService(Context context) {
        this(
                ApiClient.api(context),
                SakugaVaultDatabase.get(context).cachedHomeDao(),
                Executors.newSingleThreadExecutor(),
                new Handler(Looper.getMainLooper())::post
        );
    }

    @VisibleForTesting
    public CatalogService(SakugaVaultApi api, CachedHomeDao cache, Executor io, Executor main) {
        this.api = api;
        this.cache = cache;
        this.io = io;
        this.main = main;
    }

    @Override
    public void getHome(ApiCallback<HomeCatalogDto> callback) {
        ApiClient.enqueue(api.home(), new ApiCallback<HomeCatalogDto>() {
            @Override
            public void onSuccess(HomeCatalogDto home) {
                if (home == null) {
                    callback.onSuccess(null);
                    return;
                }
                home.fromCache = false;
                List<CachedHomeItem> items = toCachedItems(home, System.currentTimeMillis());
                io.execute(() -> {
                    try {
                        cache.replaceAll(items);
                    } catch (RuntimeException ignored) {
                        // Cache write failure must not block showing the live catalog.
                    }
                    main.execute(() -> callback.onSuccess(home));
                });
            }

            @Override
            public void onError(ApiError error) {
                if (error != null && error.isNetworkError()) {
                    io.execute(() -> {
                        List<CachedHomeItem> cached = null;
                        try {
                            cached = cache.getAll();
                        } catch (RuntimeException ignored) {
                            // Fall through to reporting the original network error.
                        }
                        if (cached != null && !cached.isEmpty()) {
                            HomeCatalogDto fallback = fromCachedItems(cached);
                            main.execute(() -> callback.onSuccess(fallback));
                        } else {
                            main.execute(() -> callback.onError(error));
                        }
                    });
                    return;
                }
                callback.onError(error);
            }
        });
    }

    @Override
    public void search(String query, int limit, ApiCallback<CatalogSearchResponseDto> callback) {
        ApiClient.enqueue(api.search(query == null ? "" : query.trim(), limit), callback);
    }

    @Override
    public void postComment(String animeId, String body, ApiCallback<CommentPostedDto> callback) {
        ApiClient.enqueue(api.postComment(new PostCommentRequestDto(animeId, body)), callback);
    }

    static List<CachedHomeItem> toCachedItems(HomeCatalogDto home, long cachedAt) {
        List<CachedHomeItem> items = new ArrayList<>();
        if (home.heroItems != null) {
            for (int i = 0; i < home.heroItems.size(); i++) {
                CatalogHeroDto hero = home.heroItems.get(i);
                if (hero == null || hero.id == null || hero.id.trim().isEmpty()) {
                    continue;
                }
                CachedHomeItem item = new CachedHomeItem();
                item.animeId = hero.id;
                item.title = hero.title == null ? "Untitled" : hero.title;
                item.posterImageUrl = hero.backdropImageUrl != null
                        ? hero.backdropImageUrl
                        : hero.posterImageUrl;
                item.genreRow = "";
                item.isHero = true;
                item.rowIndex = 0;
                item.position = i;
                item.cachedAt = cachedAt;
                items.add(item);
            }
        }
        if (home.genreRows != null) {
            int rowIndex = 0;
            for (GenreRailDto row : home.genreRows) {
                if (row == null || row.genre == null || row.genre.trim().isEmpty() || row.titles == null) {
                    continue;
                }
                for (int i = 0; i < row.titles.size(); i++) {
                    AnimeCardDto card = row.titles.get(i);
                    if (card == null || card.id == null || card.id.trim().isEmpty()) {
                        continue;
                    }
                    CachedHomeItem item = new CachedHomeItem();
                    item.animeId = card.id;
                    item.title = card.title == null ? "Untitled" : card.title;
                    item.posterImageUrl = card.coverImageUrl;
                    item.genreRow = row.genre;
                    item.isHero = false;
                    item.rowIndex = rowIndex;
                    item.position = i;
                    item.cachedAt = cachedAt;
                    items.add(item);
                }
                rowIndex++;
            }
        }
        return items;
    }

    static HomeCatalogDto fromCachedItems(List<CachedHomeItem> cached) {
        HomeCatalogDto dto = new HomeCatalogDto();
        dto.heroItems = new ArrayList<>();
        dto.genreRows = new ArrayList<>();
        dto.fromCache = true;

        Map<String, List<AnimeCardDto>> rows = new LinkedHashMap<>();
        for (CachedHomeItem item : cached) {
            if (item == null) {
                continue;
            }
            if (item.isHero) {
                CatalogHeroDto hero = new CatalogHeroDto();
                hero.id = item.animeId;
                hero.title = item.title;
                hero.backdropImageUrl = item.posterImageUrl;
                hero.posterImageUrl = item.posterImageUrl;
                dto.heroItems.add(hero);
            } else {
                AnimeCardDto card = new AnimeCardDto();
                card.id = item.animeId;
                card.title = item.title;
                card.coverImageUrl = item.posterImageUrl;
                rows.computeIfAbsent(item.genreRow, k -> new ArrayList<>()).add(card);
            }
        }
        for (Map.Entry<String, List<AnimeCardDto>> entry : rows.entrySet()) {
            GenreRailDto rail = new GenreRailDto();
            rail.genre = entry.getKey();
            rail.titles = entry.getValue();
            dto.genreRows.add(rail);
        }
        return dto;
    }
}
