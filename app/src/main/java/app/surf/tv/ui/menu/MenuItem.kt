package app.surf.tv.ui.menu

internal enum class MenuItem { Channels, Guide, Switcher, Favorite, Last, CheckChannels, Playlists }

internal fun menuItems(): List<MenuItem> = MenuItem.entries
