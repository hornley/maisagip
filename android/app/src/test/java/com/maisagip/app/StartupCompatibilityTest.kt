package com.maisagip.app

import androidx.core.graphics.createBitmap
import android.graphics.Color
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [30], application = MaisagipApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StartupCompatibilityTest {
    @Test
    fun android11CanOpenMainActivity() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        controller.get().setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        try {
            val activity = controller.setup().visible().get()
            shadowOf(Looper.getMainLooper()).idle()
            val content = activity.findViewById<ViewGroup>(android.R.id.content)
            val width = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
            val height = View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
            content.measure(width, height)
            content.layout(0, 0, 1080, 1920)
            val bitmap = createBitmap(1080, 1920)
            content.draw(Canvas(bitmap))
            shadowOf(Looper.getMainLooper()).idle()
            assertTrue(content.childCount > 0)
            assertTrue("The home screen must draw visible content", Color.alpha(bitmap.getPixel(540, 960)) > 0)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
