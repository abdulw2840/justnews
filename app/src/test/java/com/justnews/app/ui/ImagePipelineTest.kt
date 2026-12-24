package com.justnews.app.ui

import androidx.test.core.app.ApplicationProvider
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.justnews.app.JustNewsApp
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.fail
import org.junit.Assume.assumeNoException
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The picture path the feed uses: HTTPS through the app's own client, decoded by Coil. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ImagePipelineTest {
    @Test
    fun loadsAnHttpsPicture() {
        val app = ApplicationProvider.getApplicationContext<JustNewsApp>()
        val request = ImageRequest.Builder(app)
            .data("https://upload.wikimedia.org/wikipedia/commons/4/47/PNG_transparency_demonstration_1.png")
            .size(400, 300)
            .build()
        val result = runBlocking { withTimeout(60_000) { SingletonImageLoader.get(app).execute(request) } }
        val note = File("build/screenshots").apply { mkdirs() }.resolve("image-pipeline.txt")
        when (result) {
            is SuccessResult -> note.writeText("ok: ${result.image.width}x${result.image.height}")
            is ErrorResult -> {
                note.writeText("error: ${result.throwable}")
                // No network on the build machine is not the app's fault; anything else is.
                if (result.throwable is IOException) assumeNoException(result.throwable)
                fail("Picture failed to load: ${result.throwable}")
            }
        }
    }
}
