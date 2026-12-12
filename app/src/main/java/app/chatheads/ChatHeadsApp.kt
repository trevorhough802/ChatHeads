package app.chatheads

import android.app.Application
import android.os.Build
import app.chatheads.data.AppDatabase
import app.chatheads.data.MediaFiles
import app.chatheads.data.SettingsRepository
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder

class ChatHeadsApp : Application(), ImageLoaderFactory {
    val settingsRepo by lazy { SettingsRepository(this) }
    val db by lazy { AppDatabase.get(this) }
    val media by lazy { MediaFiles(this) }
    val speaker by lazy { app.chatheads.util.Speaker(this) }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                // Animated GIF / animated WebP stickers
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
                // Video thumbnails
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache { coil.memory.MemoryCache.Builder(this).maxSizePercent(0.20).build() }
            .crossfade(180)
            .build()
}
