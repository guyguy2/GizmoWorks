package com.happypuppy.gizmoworks

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override GizmoWorksTheme.Base",
            stylesV35Xml.contains("GizmoWorksTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun manifestDeclaresGameCategoryAndConfigChangesForAndroid16LargeScreens() {
        val manifest = File(resolveAppDir(), "src/main/AndroidManifest.xml").readText()
        assertTrue(
            "AndroidManifest.xml must declare android:appCategory=\"game\"",
            manifest.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidManifest.xml configChanges must include smallestScreenSize",
            manifest.contains("smallestScreenSize"),
        )
        assertTrue(
            "AndroidManifest.xml configChanges must include uiMode and density",
            manifest.contains("uiMode") && manifest.contains("density"),
        )
    }

    @Test
    fun inAppPrivacyUrlMatchesStoreListingAndReducedMotionIsCachedNotPerFrameIpc() {
        val appDir = resolveAppDir()
        val launcherSrc = File(appDir, "src/main/java/com/happypuppy/gizmoworks/AndroidLauncher.kt").readText()
        val storeListing = File(appDir.parentFile, "docs/store-assets/store_listing.md").readText()

        val urlMatch = Regex("""Privacy Policy URL:\*\*\s*`([^`]+)`""").find(storeListing)
        assertTrue("store_listing.md must declare Privacy Policy URL", urlMatch != null)
        val expectedUrl = urlMatch!!.groupValues[1]

        assertTrue(
            "AndroidLauncher.kt must open store_listing Privacy Policy URL ($expectedUrl)",
            launcherSrc.contains(expectedUrl),
        )
        assertTrue(
            "AndroidLauncher.kt must not reference broken happypuppy-privacy URL",
            !launcherSrc.contains("happypuppy-privacy"),
        )
        assertTrue(
            "AndroidLauncher.kt must cache system reduced motion instead of passing ::readSystemReducedMotion per frame",
            !launcherSrc.contains("systemReducedMotionProvider = ::readSystemReducedMotion") &&
                launcherSrc.contains("cachedSystemReducedMotion"),
        )
        assertTrue(
            "AndroidLauncher.kt must propagate display cutout insets",
            launcherSrc.contains("displayCutout") && launcherSrc.contains("setOnApplyWindowInsetsListener"),
        )
    }

    @Test
    fun privacyPolicyDisclosesAndroidBackupAndAccurateSettingsResetScope() {
        val appDir = resolveAppDir()
        val extractionRules = File(appDir, "src/main/res/xml/data_extraction_rules.xml").readText()
        val privacyHtml = File(appDir.parentFile, "docs/privacy.html").readText()

        if (extractionRules.contains("<cloud-backup>")) {
            assertTrue(
                "docs/privacy.html must disclose Android Auto Backup when <cloud-backup> is enabled",
                privacyHtml.contains("Android Auto Backup", ignoreCase = true) ||
                    privacyHtml.contains("cloud backup", ignoreCase = true),
            )
        }
        assertTrue(
            "docs/privacy.html must not claim Settings erases all locally stored data",
            !privacyHtml.contains("erase all locally stored data at any time from Settings", ignoreCase = true),
        )
        assertTrue(
            "docs/privacy.html must explain Reset Stars clears campaign star records",
            privacyHtml.contains("Reset Stars", ignoreCase = true),
        )
    }
}
