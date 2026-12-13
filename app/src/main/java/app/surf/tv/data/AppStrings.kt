package app.surf.tv.data

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** String resources for text built outside Compose, such as messages and loading progress. */
@Singleton
class AppStrings @Inject constructor(@param:ApplicationContext private val context: Context) {
    operator fun invoke(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    /** A plural whose only argument is [count]. */
    fun count(@PluralsRes id: Int, count: Int): String = context.resources.getQuantityString(id, count, count)

    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
        context.resources.getQuantityString(id, count, *args)
}
