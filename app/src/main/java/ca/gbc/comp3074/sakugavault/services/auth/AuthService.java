package ca.gbc.comp3074.sakugavault.services.auth;

import ca.gbc.comp3074.sakugavault.services.DeveloperLogger;

import android.content.Context;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ca.gbc.comp3074.sakugavault.api.ApiCallback;
import ca.gbc.comp3074.sakugavault.api.ApiClient;
import ca.gbc.comp3074.sakugavault.api.ApiError;
import ca.gbc.comp3074.sakugavault.api.SakugaVaultApi;
import ca.gbc.comp3074.sakugavault.api.dto.AuthResponseDto;
import ca.gbc.comp3074.sakugavault.api.dto.CurrentUserDto;
import ca.gbc.comp3074.sakugavault.api.dto.LoginRequestDto;
import ca.gbc.comp3074.sakugavault.api.dto.RegisterRequestDto;
import ca.gbc.comp3074.sakugavault.data.SessionStore;
import ca.gbc.comp3074.sakugavault.data.local.SakugaVaultDatabase;
import ca.gbc.comp3074.sakugavault.services.profile.OfflineProfileCache;
import ca.gbc.comp3074.sakugavault.services.watch.WorkManagerProgressScheduler;

public final class AuthService implements IAuthService {

    private final Context context;
    private final SakugaVaultApi api;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    public AuthService(Context context) {
        this.context = context;
        this.api = ApiClient.api(context);
    }

    @Override
    public void login(String identifier, String password, ApiCallback<CurrentUserDto> callback) {
        ApiClient.enqueue(api.login(new LoginRequestDto(identifier, password)), saveSession(callback));
    }

    @Override
    public void register(String displayName, String userName, String email, String password,
                         ApiCallback<CurrentUserDto> callback) {
        RegisterRequestDto request = new RegisterRequestDto(displayName, userName, email, password);
        ApiClient.enqueue(api.register(request), saveSession(callback));
    }

    /** Saves the access token and user from the response, then reports the user to the screen. */
    private ApiCallback<AuthResponseDto> saveSession(ApiCallback<CurrentUserDto> callback) {
        return new ApiCallback<AuthResponseDto>() {
            @Override
            public void onSuccess(AuthResponseDto session) {
                if (session == null || session.accessToken == null || session.user == null) {
                    callback.onError(new ApiError(500, "The server sent an empty sign-in response."));
                    return;
                }
                SessionStore.saveSession(context, session);
                callback.onSuccess(session.user);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        };
    }

    @Override
    public void logout(Runnable done) {
        ApiClient.enqueue(api.logout(), new ApiCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                finish();
            }

            @Override
            public void onError(ApiError error) {
                finish();
            }

            private void finish() {
                // signing out on purpose drops progress still waiting to be sent; an expired session keeps it
                new WorkManagerProgressScheduler(context).cancelAll();
                clearLocalSession();
                done.run();
            }
        });
    }

    @Override
    public boolean isSignedIn() {
        return SessionStore.isSignedIn(context);
    }

    @Override
    public void clearLocalSession() {
        SessionStore.clear(context);
        ApiClient.clearCookies(context);
        OfflineProfileCache.clear(context);
        // the saved offline copies belong to the account that just signed out
        io.execute(() -> {
            SakugaVaultDatabase db = SakugaVaultDatabase.get(context);
            db.cachedHistoryDao().clearAllUsers();
            db.cachedHomeDao().clearAll();
        });
    }
}
