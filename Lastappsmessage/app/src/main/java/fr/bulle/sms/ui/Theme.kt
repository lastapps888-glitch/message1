package fr.bulle.sms.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

/** Thème de l'appli et du clavier : couleurs, formes et détails dépendent du [style] choisi. */
@Composable
fun BulleTheme(style: AppStyle = AppStyle.NORMAL, content: @Composable () -> Unit) {
    val spec = remember(style) { styleSpec(style) }
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalStyle provides spec) {
        MaterialTheme(colorScheme = spec.scheme(dark), shapes = spec.shapes, typography = spec.typography, content = content)
    }
}
