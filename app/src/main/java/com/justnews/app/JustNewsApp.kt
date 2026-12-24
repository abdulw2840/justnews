package com.justnews.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.justnews.app.data.Db
import com.justnews.app.data.Net
import com.justnews.app.data.Repository
import com.justnews.app.data.SettingsStore
import okio.Path.Companion.toOkioPath

class JustNewsApp : Application(), SingletonImageLoader.Factory {
    val settings by lazy { SettingsStore(this) }
    val db by lazy { Db(this) }
    val repo by lazy { Repository(this, db, settings) }

    /** Pictures use the same cookie-free, referrer-free client as the feeds, and are cached on the device only. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { Net.client })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.22).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("images").toOkioPath())
                    .maxSizeBytes(160L * 1024 * 1024)
                    .build()
            }
            .build()
}
