package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.data.local.PreferencesRepository
import com.example.data.local.ZyvenDatabase
import com.example.data.remote.MusicRepository
import com.example.data.remote.ZyvenNetworkClient
import java.io.File

class ZyvenApplication : Application(), ImageLoaderFactory {

    lateinit var database: ZyvenDatabase
        private set
    lateinit var preferences: PreferencesRepository
        private set
    lateinit var networkClient: ZyvenNetworkClient
        private set
    lateinit var repository: MusicRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = ZyvenDatabase.getInstance(this)
        preferences = PreferencesRepository(this)
        networkClient = ZyvenNetworkClient(this)
        repository = MusicRepository(this, database, networkClient)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(networkClient.okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "zyven_image_cache"))
                    .maxSizeBytes(150L * 1024L * 1024L) // 150 MB offline artwork disk cache
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .respectCacheHeaders(false) // Keep artwork cached for offline playback
            .crossfade(220)
            .build()
    }
}
