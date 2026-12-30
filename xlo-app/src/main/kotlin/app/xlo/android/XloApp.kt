package app.xlo.android

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import app.xlo.android.data.media.xloImageLoader
import app.xlo.android.data.network.XloLifecycleObserver
import app.xlo.android.domain.CoverPhotoKeeper
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.UnusedMediaCleaner
import coil.ImageLoader
import coil.ImageLoaderFactory
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import io.paritytech.polkadotapp.tools_remoteconfig_api.RemoteConfigService
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class XloApp : Application(), ImageLoaderFactory {
    @Inject
    lateinit var remoteConfigService: RemoteConfigService

    @Inject
    lateinit var postMediaRepository: PostMediaRepository

    @Inject
    lateinit var lifecycleObserver: XloLifecycleObserver

    @Inject
    lateinit var coverPhotoKeeper: Lazy<CoverPhotoKeeper>

    @Inject
    lateinit var unusedMediaCleaner: Lazy<UnusedMediaCleaner>

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())

        ProcessLifecycleOwner.get().lifecycle.addObserver(lifecycleObserver)
        remoteConfigService.init()
        ProcessLifecycleOwner.get().lifecycleScope.launch { remoteConfigService.sync() }
        ProcessLifecycleOwner.get().lifecycleScope.launch {
            ProcessLifecycleOwner.get().withStarted { }
            coverPhotoKeeper.get().renew()
            unusedMediaCleaner.get().clean()
        }
    }

    override fun newImageLoader(): ImageLoader = xloImageLoader(this, postMediaRepository)
}
