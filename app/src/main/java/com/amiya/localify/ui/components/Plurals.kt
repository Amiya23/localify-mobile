package com.amiya.localify.ui.components

import android.annotation.SuppressLint
import android.content.res.Configuration
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * `pluralStringResource`, resolved with English plural rules.
 *
 * Android picks the plural *category* (one/other/…) from the device locale, not from the
 * language of the strings it actually found. Localify ships English strings only, so on an
 * Indonesian phone — Indonesian has a single "other" category — every count read "1 songs".
 * Resolving through an English configuration keeps the category rules matched to the only
 * language the app ships.
 *
 * When real translations are added, switch back to `pluralStringResource` so each language
 * gets its own rules.
 */
// AppBundleLocaleChanges is about switching to a language whose resources a bundle split may
// not have downloaded. English is the default `values/` set, which is always in the base APK.
@SuppressLint("AppBundleLocaleChanges")
@Composable
fun englishPluralStringResource(@PluralsRes id: Int, count: Int, vararg formatArgs: Any): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val englishResources = remember(context, configuration) {
        val english = Configuration(configuration).apply { setLocale(Locale.ENGLISH) }
        context.createConfigurationContext(english).resources
    }
    return englishResources.getQuantityString(id, count, *formatArgs)
}
