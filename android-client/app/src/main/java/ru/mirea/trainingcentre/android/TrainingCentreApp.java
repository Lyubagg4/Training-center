package ru.mirea.trainingcentre.android;

import android.app.Application;

import ru.mirea.trainingcentre.android.net.ApiProvider;

/**
 * Корень композиции приложения.
 *
 * <p>Сетевые зависимости создаются один раз на уровне Application. Все Activity
 * используют общие SessionManager, Keystore-хранилище и блокировку refresh.</p>
 */
public final class TrainingCentreApp extends Application {
    private ApiProvider apiProvider;

    @Override
    public void onCreate() {
        super.onCreate();
        apiProvider = new ApiProvider(this, BuildConfig.API_BASE_URL);
    }

    public ApiProvider api() {
        return apiProvider;
    }
}
