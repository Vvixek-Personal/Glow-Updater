package com.example

import android.content.Context
import com.example.data.local.GlowUpdaterDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.GitHubApiService
import com.example.data.remote.RemoteCatalogManager
import com.example.data.repository.UpdaterRepository
import com.example.platform.ApkDownloadManager
import com.example.platform.ApkInstaller
import com.example.platform.ApkVerifier
import com.example.platform.AppDiscoveryService
import com.example.platform.NotificationHelper
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: GlowUpdaterDatabase by lazy {
        GlowUpdaterDatabase.getInstance(appContext)
    }

    val moshi: Moshi by lazy {
        Moshi.Builder().build()
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "GlowUpdater/${BuildConfig.VERSION_NAME} (Glow Labs)")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    val gitHubApiService: GitHubApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubApiService::class.java)
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val catalogManager: RemoteCatalogManager by lazy {
        RemoteCatalogManager(appContext, okHttpClient, moshi)
    }

    val discoveryService: AppDiscoveryService by lazy {
        AppDiscoveryService(appContext)
    }

    val apkVerifier: ApkVerifier by lazy {
        ApkVerifier(appContext, discoveryService)
    }

    val downloadManager: ApkDownloadManager by lazy {
        ApkDownloadManager(appContext, okHttpClient)
    }

    val apkInstaller: ApkInstaller by lazy {
        ApkInstaller(appContext)
    }

    val notificationHelper: NotificationHelper by lazy {
        NotificationHelper(appContext)
    }

    val updaterRepository: UpdaterRepository by lazy {
        UpdaterRepository(
            context = appContext,
            database = database,
            apiService = gitHubApiService,
            moshi = moshi,
            catalogManager = catalogManager,
            discoveryService = discoveryService,
            verifier = apkVerifier,
            downloadManager = downloadManager,
            installer = apkInstaller,
            notificationHelper = notificationHelper,
            preferencesRepository = preferencesRepository
        )
    }
}
