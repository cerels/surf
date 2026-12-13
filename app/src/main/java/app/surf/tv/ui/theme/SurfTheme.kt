package app.surf.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SurfTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = SurfColors.Accent,
            onPrimary = Color.White,
            background = SurfColors.Background,
            onBackground = SurfColors.Ink,
            surface = SurfColors.Card,
            onSurface = SurfColors.Ink,
            surfaceVariant = SurfColors.CardHigh,
            onSurfaceVariant = SurfColors.Dim,
            border = SurfColors.Accent,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides SurfColors.Ink, content = content)
    }
}
