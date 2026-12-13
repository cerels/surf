package app.surf.tv.player

/**
 * What the viewer last picked, carried over to every channel: the audio language, and whether
 * subtitles are wanted and in which language. Null fields leave the choice to the stream and the
 * TV's own caption settings.
 */
data class TrackPreferences(val audioLanguage: String? = null, val subtitles: Subtitles? = null) {
    sealed interface Subtitles {
        data object Off : Subtitles

        /** On, in [language]; null means whichever track the stream offers. */
        data class On(val language: String?) : Subtitles
    }

    companion object {
        private const val OFF = "off"
        private const val ON = "on:"

        fun encode(subtitles: Subtitles): String = when (subtitles) {
            Subtitles.Off -> OFF
            is Subtitles.On -> ON + subtitles.language.orEmpty()
        }

        fun decode(value: String?): Subtitles? = when {
            value == OFF -> Subtitles.Off
            value != null && value.startsWith(ON) -> Subtitles.On(value.removePrefix(ON).ifEmpty { null })
            else -> null
        }
    }
}
