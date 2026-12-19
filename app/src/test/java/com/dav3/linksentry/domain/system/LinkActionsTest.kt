package com.dav3.linksentry.domain.system

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.dav3.linksentry.domain.model.HandlerApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LinkActionsTest {

    private val handler = HandlerApp(
        packageName = "com.android.chrome",
        activityName = "com.google.android.apps.chrome.Main",
        label = "Chrome",
        isBrowser = true,
    )

    @Test
    fun `open intent is explicit with component set`() {
        val intent = AndroidLinkActions.buildOpenIntent(handler, "https://example.com/x")
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://example.com/x", intent.dataString)
        assertEquals("com.android.chrome", intent.component?.packageName)
        assertEquals("com.google.android.apps.chrome.Main", intent.component?.className)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun `open intent is never implicit`() {
        val intent = AndroidLinkActions.buildOpenIntent(handler, "https://example.com/")
        assertNotNull(intent.component)
    }

    @Test
    fun `share fires a chooser intent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val actions = AndroidLinkActions(context)
        actions.share("https://example.com/")
        val app = context.applicationContext as android.app.Application
        val started = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(started)
    }

    @Test
    fun `custom tab intent keeps explicit component and adds styling extras`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val actions = AndroidLinkActions(context)
        actions.openInCustomTab(handler, "https://example.com/x")
        val application = context.applicationContext as android.app.Application
        val intent = Shadows.shadowOf(application).nextStartedActivity
        assertNotNull(intent)
        // Explicit component launch — never an implicit VIEW (loop-back guard).
        assertEquals("com.android.chrome", intent.component?.packageName)
        assertEquals("https://example.com/x", intent.dataString)
        // Sessionless custom tab: SESSION extra present with a null binder.
        assertTrue(intent.hasExtra("android.support.customtabs.extra.SESSION"))
        assertEquals(
            context.getColor(com.dav3.linksentry.R.color.ic_launcher_background),
            intent.getIntExtra("android.support.customtabs.extra.TOOLBAR_COLOR", 0),
        )
        assertTrue(intent.getBooleanExtra("android.support.customtabs.extra.SHOW_TITLE", false))
        // 0 = follow the device theme.
        assertEquals(0, intent.getIntExtra("android.support.customtabs.extra.COLOR_SCHEME", -1))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }
}
