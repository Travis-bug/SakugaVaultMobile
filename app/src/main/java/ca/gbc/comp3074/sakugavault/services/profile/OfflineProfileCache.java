package ca.gbc.comp3074.sakugavault.services.profile;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Stores the last fetched profile summary counts per user so Profile can render offline.
 */
public final class OfflineProfileCache {

    private static final String PREFS = "offline_profile_cache";
    private static final String KEY_USER_ID = "userId";
    private static final String KEY_CONTINUE = "continueWatchingCount";
    private static final String KEY_COMPLETED = "completedEntriesCount";
    private static final String KEY_COMMENTS = "commentsCount";
    private static final String KEY_HAS_STATS = "hasStats";

    public static final class Stats {
        public final int continueWatchingCount;
        public final int completedEntriesCount;
        public final int commentsCount;

        public Stats(int continueWatchingCount, int completedEntriesCount, int commentsCount) {
            this.continueWatchingCount = continueWatchingCount;
            this.completedEntriesCount = completedEntriesCount;
            this.commentsCount = commentsCount;
        }
    }

    public interface Store {
        void save(String userId, Stats stats);
        Stats load(String userId);
        void clear();
    }

    private OfflineProfileCache() {
    }

    public static Store forContext(Context context) {
        Context app = context.getApplicationContext();
        return new Store() {
            private SharedPreferences prefs() {
                return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            }

            @Override
            public void save(String userId, Stats stats) {
                if (stats == null) {
                    return;
                }
                prefs().edit()
                        .putString(KEY_USER_ID, userId == null ? "" : userId)
                        .putInt(KEY_CONTINUE, stats.continueWatchingCount)
                        .putInt(KEY_COMPLETED, stats.completedEntriesCount)
                        .putInt(KEY_COMMENTS, stats.commentsCount)
                        .putBoolean(KEY_HAS_STATS, true)
                        .apply();
            }

            @Override
            public Stats load(String userId) {
                SharedPreferences sp = prefs();
                if (!sp.getBoolean(KEY_HAS_STATS, false)) {
                    return null;
                }
                String storedUser = sp.getString(KEY_USER_ID, "");
                String currentUser = userId == null ? "" : userId;
                if (!storedUser.equals(currentUser)) {
                    return null;
                }
                return new Stats(
                        sp.getInt(KEY_CONTINUE, 0),
                        sp.getInt(KEY_COMPLETED, 0),
                        sp.getInt(KEY_COMMENTS, 0)
                );
            }

            @Override
            public void clear() {
                prefs().edit().clear().apply();
            }
        };
    }

    public static void clear(Context context) {
        forContext(context).clear();
    }
}
