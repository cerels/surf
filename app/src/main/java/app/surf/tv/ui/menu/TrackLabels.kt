package app.surf.tv.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.core.os.ConfigurationCompat
import app.surf.tv.R
import app.surf.tv.player.TrackOption
import java.util.Locale

/** How a track reads in the picker: "Español" over "AC-3 · 5.1". */
internal data class TrackLabel(val title: String, val detail: String)

/** The few words a track label needs from the app's strings. */
internal data class TrackWords(
    val track: (Int) -> String,
    val mono: String,
    val stereo: String,
    val closedCaptions: String,
    val forced: String,
)

/**
 * Names every track in [options] by its language in [locale], falling back to the stream's own
 * name and then to "Track N". Tracks that would read the same are numbered, so two English audio
 * tracks become "English 1" and "English 2".
 */
internal fun trackLabels(options: List<TrackOption>, locale: Locale, words: TrackWords): List<TrackLabel> {
    val labels = options.mapIndexed { index, option ->
        val title = option.language?.let { languageName(it, locale) } ?: option.label ?: words.track(index + 1)
        val detail = listOfNotNull(
            option.codec,
            channelsName(option.channels, words),
            words.closedCaptions.takeIf { option.closedCaptions },
            words.forced.takeIf { option.forced },
        ).joinToString(" · ")
        TrackLabel(title, detail)
    }
    val repeated = labels.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    val seen = mutableMapOf<TrackLabel, Int>()
    return labels.map { label ->
        if (label !in repeated) {
            label
        } else {
            val number = seen.getOrElse(label) { 0 } + 1
            seen[label] = number
            label.copy(title = "${label.title} $number")
        }
    }
}

/** "spa" → "Español" when the TV is in Spanish; codes Java does not know are shown as they are. */
internal fun languageName(code: String, locale: Locale): String {
    val name = Locale.forLanguageTag(code).getDisplayName(locale)
    if (name.isBlank()) return code
    return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

private fun channelsName(channels: Int, words: TrackWords): String? = when (channels) {
    1 -> words.mono
    2 -> words.stereo
    SURROUND_5_1 -> "5.1"
    SURROUND_7_1 -> "7.1"
    else -> null
}

private const val SURROUND_5_1 = 6
private const val SURROUND_7_1 = 8

@Composable
internal fun rememberTrackLabels(options: List<TrackOption>): List<TrackLabel> {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    val trackWord = stringResource(R.string.track_numbered)
    val words = TrackWords(
        track = { trackWord.format(it) },
        mono = stringResource(R.string.track_mono),
        stereo = stringResource(R.string.track_stereo),
        closedCaptions = stringResource(R.string.track_closed_captions),
        forced = stringResource(R.string.track_forced),
    )
    return remember(options, locale, words.mono) { trackLabels(options, locale, words) }
}
