package io.github.macisi.hyperheic

import android.app.Application
import android.content.ComponentCallbacks2
import io.github.macisi.hyperheic.data.SettingsRepository
import io.github.macisi.hyperheic.data.ThumbnailCache
import io.github.macisi.hyperheic.service.ConversionCoordinator

class HyperHeicApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var thumbnailCache: ThumbnailCache
        private set
    lateinit var conversionCoordinator: ConversionCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        thumbnailCache = ThumbnailCache(this)
        conversionCoordinator = ConversionCoordinator(this, settingsRepository)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            thumbnailCache.evictAll()
        }
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        thumbnailCache.evictAll()
    }
}
