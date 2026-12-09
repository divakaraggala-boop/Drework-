package com.drestone.drework

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.drestone.drework.util.AppLanguage
import com.drestone.drework.util.DreWorkLocalization
import com.drestone.drework.util.LanguagePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DreWorkRobolectricTest {

    @Test
    fun localization_supportsAll13Phase1AndPhase2Languages_andArabicRtl() {
        assertEquals(13, AppLanguage.entries.size)

        val phase1 = AppLanguage.entries.filter { it.phase == LanguagePhase.INDIAN }
        val phase2 = AppLanguage.entries.filter { it.phase == LanguagePhase.INTERNATIONAL }

        assertEquals(
            setOf("en", "te", "hi", "ta", "kn", "ml", "mr"),
            phase1.map { it.code }.toSet(),
        )
        assertEquals(
            setOf("ar", "es", "fr", "de", "pt", "bn"),
            phase2.map { it.code }.toSet(),
        )

        AppLanguage.entries.forEach { lang ->
            val s = DreWorkLocalization.stringsFor(lang)
            assertTrue("${lang.code} tagline blank", s.tagline.isNotBlank())
            assertTrue("${lang.code} checkInCta blank", s.checkInCta.isNotBlank())
            assertTrue("${lang.code} navWorkspace blank", s.navWorkspace.isNotBlank())
        }

        assertTrue(AppLanguage.ARABIC.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
        assertFalse(AppLanguage.HINDI.isRtl)
    }

    @Test
    fun localization_savesAndLoadsPreferenceOnDevice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DreWorkLocalization.saveLanguage(context, AppLanguage.TELUGU)
        assertEquals(AppLanguage.TELUGU, DreWorkLocalization.loadSavedLanguage(context))

        DreWorkLocalization.saveLanguage(context, AppLanguage.ARABIC)
        assertEquals(AppLanguage.ARABIC, DreWorkLocalization.loadSavedLanguage(context))
    }

    @Test
    fun playStoreReadiness_titleLength_andLeastPrivilegePermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("DreWork", appName)
        assertTrue("Play title must be <= 30 chars", appName.length <= 30)

        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS,
        )
        val perms = pkgInfo.requestedPermissions?.toSet() ?: emptySet()

        assertTrue(perms.contains(android.Manifest.permission.ACCESS_FINE_LOCATION))
        assertTrue(perms.contains(android.Manifest.permission.CAMERA))
        assertFalse("Prohibited READ_MEDIA_IMAGES present", perms.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse("Prohibited READ_EXTERNAL_STORAGE present", perms.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse("Background location must not be requested", perms.contains("android.permission.ACCESS_BACKGROUND_LOCATION"))

        val providers = pkgInfo.providers?.map { it.authority } ?: emptyList()
        assertTrue(providers.contains("${context.packageName}.fileprovider"))
        assertTrue(R.xml.locales_config != 0)
    }
}
