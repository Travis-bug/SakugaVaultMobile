package ca.gbc.comp3074.sakugavault.services;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;

import org.junit.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.SakugaVaultApi;
import ca.gbc.comp3074.sakugavault.api.dto.AnimeCardDto;
import ca.gbc.comp3074.sakugavault.api.dto.CatalogHeroDto;
import ca.gbc.comp3074.sakugavault.api.dto.GenreRailDto;
import ca.gbc.comp3074.sakugavault.api.dto.HomeCatalogDto;
import ca.gbc.comp3074.sakugavault.data.local.CachedHomeDao;
import ca.gbc.comp3074.sakugavault.data.local.CachedHomeItem;
import ca.gbc.comp3074.sakugavault.services.catalog.CatalogService;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Unit tests for CatalogService offline write-through and fallback. */
public class CatalogServiceOfflineTest {

    private static final Executor DIRECT = Runnable::run;

    @Test
    public void catalogGetHome_successWritesCacheAndClearsFromCacheFlag() {
        FakeHomeDao homeDao = new FakeHomeDao();
        HomeCatalogDto live = sampleHomeCatalog();
        live.fromCache = true;

        CatalogService service = new CatalogService(
                proxyApi(CallResult.ok(live)), homeDao, DIRECT, DIRECT);

        ResultBox<HomeCatalogDto> box = new ResultBox<>();
        service.getHome(box);

        assertNull(box.error);
        assertNotNull(box.value);
        assertFalse(box.value.fromCache);
        assertEquals(3, homeDao.rows.size()); // 1 hero + 2 cards
        assertTrue(homeDao.rows.get(0).isHero);
        assertEquals("hero1", homeDao.rows.get(0).animeId);
        assertEquals("https://img/hero1-backdrop.jpg", homeDao.rows.get(0).posterImageUrl);
        assertEquals("Action", homeDao.rows.get(1).genreRow);
        assertEquals(0, homeDao.rows.get(1).rowIndex);
    }

    @Test
    public void catalogGetHome_heroFallsBackToPosterWhenBackdropMissing() {
        FakeHomeDao homeDao = new FakeHomeDao();
        HomeCatalogDto live = sampleHomeCatalog();
        live.heroItems.get(0).backdropImageUrl = null;

        CatalogService service = new CatalogService(
                proxyApi(CallResult.ok(live)), homeDao, DIRECT, DIRECT);

        ResultBox<HomeCatalogDto> box = new ResultBox<>();
        service.getHome(box);

        assertNull(box.error);
        assertEquals("https://img/hero1-poster.jpg", homeDao.rows.get(0).posterImageUrl);
    }

    @Test
    public void catalogGetHome_cacheWriteFailureStillDeliversSuccess() {
        FakeHomeDao homeDao = new FakeHomeDao();
        homeDao.throwOnWrite = true;
        HomeCatalogDto live = sampleHomeCatalog();

        CatalogService service = new CatalogService(
                proxyApi(CallResult.ok(live)), homeDao, DIRECT, DIRECT);

        ResultBox<HomeCatalogDto> box = new ResultBox<>();
        service.getHome(box);

        assertNull(box.error);
        assertNotNull(box.value);
        assertFalse(box.value.fromCache);
    }

    @Test
    public void catalogGetHome_networkErrorFallsBackToCacheWithFromCacheTrue() {
        FakeHomeDao homeDao = new FakeHomeDao();
        homeDao.rows.add(cachedHome("h1", "Frieren", "https://img/h1-bd.jpg", "", true, 0, 0));
        homeDao.rows.add(cachedHome("r1", "Horimiya", "https://img/r1.jpg", "Romance", false, 0, 0));
        homeDao.rows.add(cachedHome("a1", "Solo Leveling", "https://img/a1.jpg", "Action", false, 1, 0));
        homeDao.rows.add(cachedHome("a2", "Jujutsu Kaisen", "https://img/a2.jpg", "Action", false, 1, 1));

        CatalogService service = new CatalogService(
                proxyApi(CallResult.networkFailure()), homeDao, DIRECT, DIRECT);

        ResultBox<HomeCatalogDto> box = new ResultBox<>();
        service.getHome(box);

        assertNull(box.error);
        assertNotNull(box.value);
        assertTrue(box.value.fromCache);
        assertEquals(1, box.value.heroItems.size());
        assertEquals("Frieren", box.value.heroItems.get(0).title);
        assertEquals("https://img/h1-bd.jpg", box.value.heroItems.get(0).backdropImageUrl);
        assertEquals(2, box.value.genreRows.size());
        assertEquals("Romance", box.value.genreRows.get(0).genre);
        assertEquals("Action", box.value.genreRows.get(1).genre);
        assertEquals(2, box.value.genreRows.get(1).titles.size());
        assertEquals("Solo Leveling", box.value.genreRows.get(1).titles.get(0).title);
    }

    @Test
    public void catalogGetHome_networkErrorWithEmptyCacheReportsError() {
        FakeHomeDao homeDao = new FakeHomeDao();
        CatalogService service = new CatalogService(
                proxyApi(CallResult.networkFailure()), homeDao, DIRECT, DIRECT);

        ResultBox<HomeCatalogDto> box = new ResultBox<>();
        service.getHome(box);

        assertNull(box.value);
        assertNotNull(box.error);
        assertTrue(box.error.isNetworkError());
    }

    @Test
    public void catalogGetHome_httpErrorDoesNotFallBackToCache() {
        FakeHomeDao homeDao = new FakeHomeDao();
        homeDao.rows.add(cachedHome("h1", "Frieren", null, "", true, 0, 0));

        CatalogService service = new CatalogService(
                proxyApi(CallResult.httpError(500)), homeDao, DIRECT, DIRECT);

        ResultBox<HomeCatalogDto> box = new ResultBox<>();
        service.getHome(box);

        assertNull(box.value);
        assertNotNull(box.error);
        assertEquals(500, box.error.status);
    }

    private static HomeCatalogDto sampleHomeCatalog() {
        HomeCatalogDto dto = new HomeCatalogDto();
        CatalogHeroDto hero = new CatalogHeroDto();
        hero.id = "hero1";
        hero.title = "Frieren";
        hero.posterImageUrl = "https://img/hero1-poster.jpg";
        hero.backdropImageUrl = "https://img/hero1-backdrop.jpg";
        dto.heroItems = Collections.singletonList(hero);

        GenreRailDto rail = new GenreRailDto();
        rail.genre = "Action";
        AnimeCardDto c1 = new AnimeCardDto();
        c1.id = "c1";
        c1.title = "Solo Leveling";
        c1.coverImageUrl = "https://img/c1.jpg";
        AnimeCardDto c2 = new AnimeCardDto();
        c2.id = "c2";
        c2.title = "Jujutsu Kaisen";
        c2.coverImageUrl = "https://img/c2.jpg";
        rail.titles = Arrays.asList(c1, c2);
        dto.genreRows = Collections.singletonList(rail);
        return dto;
    }

    private static CachedHomeItem cachedHome(String id, String title, String poster,
                                             String genre, boolean hero, int rowIndex, int position) {
        CachedHomeItem item = new CachedHomeItem();
        item.animeId = id;
        item.title = title;
        item.posterImageUrl = poster;
        item.genreRow = genre;
        item.isHero = hero;
        item.rowIndex = rowIndex;
        item.position = position;
        item.cachedAt = 1000L;
        return item;
    }

    private static final class ResultBox<T> implements ApiCallback<T> {
        T value;
        ApiError error;

        @Override
        public void onSuccess(T result) {
            value = result;
        }

        @Override
        public void onError(ApiError apiError) {
            error = apiError;
        }
    }

    private static final class FakeHomeDao extends CachedHomeDao {
        final List<CachedHomeItem> rows = new ArrayList<>();
        boolean throwOnWrite;

        @Override
        public void upsertAll(List<CachedHomeItem> items) {
            if (throwOnWrite) {
                throw new IllegalStateException("disk full");
            }
            rows.addAll(items);
        }

        @Override
        public void clearAll() {
            if (throwOnWrite) {
                throw new IllegalStateException("disk full");
            }
            rows.clear();
        }

        @Override
        public LiveData<List<CachedHomeItem>> observeAll() {
            return null;
        }

        @Override
        public List<CachedHomeItem> getAll() {
            return new ArrayList<>(rows);
        }
    }

    private static SakugaVaultApi proxyApi(CallResult<HomeCatalogDto> homeResult) {
        return (SakugaVaultApi) Proxy.newProxyInstance(
                SakugaVaultApi.class.getClassLoader(),
                new Class<?>[]{SakugaVaultApi.class},
                (proxy, method, args) -> {
                    if ("home".equals(method.getName())) {
                        return new FakeCall<>(homeResult);
                    }
                    throw new UnsupportedOperationException("Unexpected API call: " + method.getName());
                });
    }

    private static final class CallResult<T> {
        final T body;
        final int errorCode;
        final IOException networkError;

        private CallResult(T body, int errorCode, IOException networkError) {
            this.body = body;
            this.errorCode = errorCode;
            this.networkError = networkError;
        }

        static <T> CallResult<T> ok(T body) {
            return new CallResult<>(body, 0, null);
        }

        static <T> CallResult<T> httpError(int code) {
            return new CallResult<>(null, code, null);
        }

        static <T> CallResult<T> networkFailure() {
            return new CallResult<>(null, 0, new IOException("offline"));
        }
    }

    private static final class FakeCall<T> implements Call<T> {
        private final CallResult<T> result;

        FakeCall(CallResult<T> result) {
            this.result = result;
        }

        @Override
        public void enqueue(Callback<T> callback) {
            if (result.networkError != null) {
                callback.onFailure(this, result.networkError);
            } else if (result.errorCode > 0) {
                callback.onResponse(this, Response.error(result.errorCode,
                        ResponseBody.create("", MediaType.get("application/json"))));
            } else {
                callback.onResponse(this, Response.success(result.body));
            }
        }

        @Override
        public Response<T> execute() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isExecuted() {
            return false;
        }

        @Override
        public void cancel() {
        }

        @Override
        public boolean isCanceled() {
            return false;
        }

        @Override
        public Call<T> clone() {
            return new FakeCall<>(result);
        }

        @Override
        public Request request() {
            return new Request.Builder().url("http://localhost/").build();
        }

        @Override
        public Timeout timeout() {
            return Timeout.NONE;
        }
    }
}
