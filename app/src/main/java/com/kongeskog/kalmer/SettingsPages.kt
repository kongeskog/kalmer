package com.kongeskog.kalmer

import androidx.compose.ui.res.stringResource

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings as SystemSettings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private fun listenerEnabled(context: Context): Boolean {
    val enabled = SystemSettings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
    return ComponentName(context, NotifListener::class.java).flattenToString() in enabled.split(":")
}

@Composable
private fun homeItems() = SLOTS.mapIndexed { i, key -> stringResource(R.string.k_item, i + 1) to key }

@Composable
private fun tileOrders() = listOf(
    "A-Z" to SORT_AZ,
    stringResource(R.string.k_most_recent) to SORT_RECENT,
    stringResource(R.string.k_most_used) to SORT_USED,
    stringResource(R.string.k_custom) to SORT_CUSTOM,
)

@Composable
private fun gestures() = listOf(
    stringResource(R.string.k_swipe_up) to "up",
    stringResource(R.string.k_swipe_down) to "down",
    stringResource(R.string.k_swipe_left) to "left",
    stringResource(R.string.k_swipe_right) to "right",
    stringResource(R.string.k_long_press) to "long",
)

// Left and right turn the pages there, so only these two are free.
@Composable
private fun tileGestures() = listOf(stringResource(R.string.k_swipe_up) to "tileUp", stringResource(R.string.k_swipe_down) to "tileDown")

@Composable
private fun taps() = listOf(
    stringResource(R.string.k_weather) to "weather",
    stringResource(R.string.k_time) to "clock",
    stringResource(R.string.k_date) to "date",
)

@Composable
fun SettingsPage(page: Page, resumeCount: Long, push: (Page) -> Unit, pop: () -> Unit, askPhone: () -> Unit) {
    val context = LocalContext.current
    val s = Store.settings
    val system: (String) -> Unit = { context.startActivity(Intent(it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    /** A page of rows that each choose what something opens. */
    /** A target's app; the weather row falls back to Mudita's Weather app, as the home screen does. */
    fun shown(key: String) = s.target(key).ifEmpty { if (key == "weather") WEATHER_APP else "" }
    @Composable
    fun targets(title: String, rows: List<Pair<String, String>>) = Screen(title, pop) {
        for ((label, key) in rows) NavRow(label, Apps.targetLabel(shown(key))) { push(Page.Pick(label, key)) }
    }
    when (page) {
        Page.Settings -> Screen(stringResource(R.string.k_home_screen_settings), pop) {
            NavRow(stringResource(R.string.k_customize_layout)) { push(Page.Layout) }
            NavRow(stringResource(R.string.k_appearance)) { push(Page.Appearance) }
            NavRow(stringResource(R.string.k_interaction_settings)) { push(Page.Interaction) }
            NavRow(stringResource(R.string.k_notification_settings)) { push(Page.Notifications) }
            NavRow(stringResource(R.string.k_permissions)) { push(Page.Permissions) }
        }

        Page.Layout -> Screen(stringResource(R.string.k_customize_layout), pop) {
            NavRow(stringResource(R.string.k_home_style)) { push(Page.HomeStyle) }
            NavRow(stringResource(R.string.k_home_screen_items)) { push(Page.HomeItems) }
            NavRow(stringResource(R.string.k_home_screen_widgets)) { push(Page.Widgets) }
            NavRow(stringResource(R.string.k_app_list_view)) { push(Page.AppListView) }
        }
        Page.HomeItems -> targets(stringResource(R.string.k_home_screen_items), homeItems())
        Page.Widgets -> Screen(stringResource(R.string.k_home_screen_widgets), pop) {
            SwitchRow(stringResource(R.string.k_weather), checked = s.weather) { on -> Store.update { it.copy(weather = on) } }
            SwitchRow(stringResource(R.string.k_music_player), stringResource(R.string.k_appears_when_you_play_music), s.music) { on -> Store.update { it.copy(music = on) } }
            if (s.music) {
                SectionHeader(stringResource(R.string.k_player_style))
                RadioRow(stringResource(R.string.k_minimal), s.musicStyle == MUSIC_MINIMAL) { Store.update { it.copy(musicStyle = MUSIC_MINIMAL) } }
                RadioRow(stringResource(R.string.k_kalm), s.musicStyle == MUSIC_KALM) { Store.update { it.copy(musicStyle = MUSIC_KALM) } }
            }
        }
        Page.AppListView -> Screen(stringResource(R.string.k_app_list_view), pop) {
            SectionHeader(stringResource(R.string.k_layout))
            RadioRow(stringResource(R.string.k_list), s.appsLayout == LAYOUT_LIST) { Store.update { it.copy(appsLayout = LAYOUT_LIST) } }
            RadioRow(stringResource(R.string.k_tiles), s.appsLayout == LAYOUT_TILES) { Store.update { it.copy(appsLayout = LAYOUT_TILES) } }
            // Both stay reachable whichever layout is on: each keeps its own settings.
            NavRow(stringResource(R.string.k_list_options)) { push(Page.ListOptions) }
            NavRow(stringResource(R.string.k_tile_options)) { push(Page.TileOptions) }
            // The tiles have no overflow menu, so hidden apps are managed from here too.
            NavRow(stringResource(R.string.k_manage_app_list)) { push(Page.ManageApps) }
        }
        Page.TileOptions -> Screen(stringResource(R.string.k_tile_options), pop) {
            SwitchRow(stringResource(R.string.k_app_names), checked = s.tileNames) { on -> Store.update { it.copy(tileNames = on) } }
            val orders = tileOrders()
            NavRow(stringResource(R.string.k_order), orders.firstOrNull { it.second == s.tileSort }?.first) { push(Page.TileOrder) }
        }
        Page.TileOrder -> Screen(stringResource(R.string.k_order), pop) {
            for ((label, sort) in tileOrders()) RadioRow(label, s.tileSort == sort) { Store.update { it.copy(tileSort = sort) } }
        }
        Page.ListOptions -> Screen(stringResource(R.string.k_list_options), pop) {
            SwitchRow(stringResource(R.string.k_search_bar), checked = s.searchBar) { on -> Store.update { it.copy(searchBar = on) } }
            SwitchRow(stringResource(R.string.k_notification_shortcut), checked = s.bell) { on -> Store.update { it.copy(bell = on) } }
            SwitchRow(stringResource(R.string.k_scroll_bar), checked = s.scrollBar) { on -> Store.update { it.copy(scrollBar = on) } }
        }

        Page.Appearance -> Screen(stringResource(R.string.k_appearance), pop) {
            NavRow(stringResource(R.string.k_wallpaper)) { push(Page.Wallpaper) }
            SwitchRow(stringResource(R.string.k_offline_wallpaper), stringResource(R.string.k_night_version_while_offline_is_on), s.offlineWallpaper) { on -> Store.update { it.copy(offlineWallpaper = on) } }
        }
        Page.Wallpaper -> WallpaperPage(pop)
        Page.HomeStyle -> HomeStylePage(pop)

        Page.Interaction -> Screen(stringResource(R.string.k_interaction_settings), pop) {
            NavRow(stringResource(R.string.k_home_screen_gestures)) { push(Page.Gestures) }
            NavRow(stringResource(R.string.k_app_tiles_gestures)) { push(Page.TileGestures) }
            NavRow(stringResource(R.string.k_search_behavior)) { push(Page.SearchBehavior) }
            NavRow(stringResource(R.string.k_tap_actions)) { push(Page.TapActions) }
        }
        Page.SearchBehavior -> Screen(stringResource(R.string.k_search_behavior), pop) {
            SwitchRow(stringResource(R.string.k_auto_open_keyboard), checked = s.autoKeyboard) { on -> Store.update { it.copy(autoKeyboard = on) } }
            SwitchRow(stringResource(R.string.k_auto_open_app), stringResource(R.string.k_when_it_s_the_only_search_result), s.autoOpenApp, bold = true) { on -> Store.update { it.copy(autoOpenApp = on) } }
        }
        Page.Gestures -> targets(stringResource(R.string.k_home_screen_gestures), gestures())
        Page.TileGestures -> targets(stringResource(R.string.k_app_tiles_gestures), tileGestures())
        Page.TapActions -> targets(stringResource(R.string.k_tap_actions), taps())
        is Page.Pick -> Screen(page.title, pop) {
            val selected = shown(page.key)
            ScrollColumn {
                item { RadioRow(stringResource(R.string.k_none), selected.isEmpty()) { Store.setTarget(page.key, "") } }
                item { SectionHeader(stringResource(R.string.k_use_to_open)) }
                items(listOf(OPEN_APPS, OPEN_INBOX, OPEN_SETTINGS)) { target ->
                    RadioRow(Apps.targetLabel(target), target == selected) { Store.setTarget(page.key, target) }
                }
                item { SectionHeader(stringResource(R.string.k_use_to_open_app)) }
                items(Apps.sorted(), key = { it.pkg }) { app ->
                    RadioRow(Apps.name(app.pkg), app.pkg == selected) { Store.setTarget(page.key, app.pkg) }
                }
            }
        }

        Page.Notifications -> Screen(stringResource(R.string.k_notification_settings), pop) {
            SwitchRow(stringResource(R.string.k_enable_inbox), checked = s.inbox) { on -> Store.update { it.copy(inbox = on) } }
            NavRow(stringResource(R.string.k_notification_badges)) { push(Page.Badges) }
            NavRow(stringResource(R.string.k_manage_notifications)) { push(Page.InboxApps) }
            NavRow(stringResource(R.string.k_notification_sounds)) { push(Page.SoundApps) }
        }
        Page.Badges -> Screen(stringResource(R.string.k_notification_badges), pop) {
            RadioRow(stringResource(R.string.k_none), s.badges == 0) { Store.update { it.copy(badges = 0) } }
            RadioRow(stringResource(R.string.k_dots), s.badges == 1, trailing = { Badge(1, 1) }) { Store.update { it.copy(badges = 1) } }
            RadioRow(stringResource(R.string.k_dots_with_numbers), s.badges == 2, trailing = { Badge(1, 2) }) { Store.update { it.copy(badges = 2) } }
        }
        Page.InboxApps -> Screen(stringResource(R.string.k_manage_notifications), pop) {
            ScrollColumn {
                items(Apps.sorted(), key = { it.pkg }) { app ->
                    SwitchRow(Apps.name(app.pkg), checked = app.pkg !in s.inboxOff) { on ->
                        Store.update { it.copy(inboxOff = if (on) it.inboxOff - app.pkg else it.inboxOff + app.pkg) }
                    }
                }
            }
        }
        Page.SoundApps -> Screen(stringResource(R.string.k_notification_sounds), pop) {
            ScrollColumn {
                items(Apps.sorted(), key = { it.pkg }) { app ->
                    SwitchRow(Apps.homeLabel(app.pkg), checked = app.pkg in s.loud) { on ->
                        Store.update { it.copy(loud = if (on) it.loud + app.pkg else it.loud - app.pkg) }
                    }
                }
            }
        }

        Page.ManageApps -> Screen(stringResource(R.string.k_manage_apps), pop) {
            ScrollColumn {
                items(Apps.listed(), key = { it.pkg }) { app ->
                    SwitchRow(Apps.name(app.pkg), checked = app.pkg !in s.hidden) { on ->
                        Store.update { it.copy(hidden = if (on) it.hidden - app.pkg else it.hidden + app.pkg) }
                    }
                }
            }
        }

        Page.Permissions -> Screen(stringResource(R.string.k_permissions), pop) {
            val listener = remember(resumeCount) { listenerEnabled(context) }
            val phone = remember(resumeCount) { Counts.hasPhoneAccess(context) }
            val home = remember(resumeCount) { isDefaultHome(context) }
            SwitchRow(stringResource(R.string.k_notification_access), stringResource(R.string.k_reads_and_controls_notifications), listener) {
                system(SystemSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }
            SwitchRow(stringResource(R.string.k_calls_and_sms), stringResource(R.string.k_counts_missed_calls_and_sms), phone) {
                if (phone) system(SystemSettings.ACTION_MANAGE_APPLICATIONS_SETTINGS) else askPhone()
            }
            SwitchRow(stringResource(R.string.k_default_launcher), stringResource(R.string.k_sets_this_as_your_home_screen), home) {
                system(SystemSettings.ACTION_HOME_SETTINGS)
            }
        }

        else -> {}
    }
}

/**
 * Kalm's picker page, shared by the wallpapers and the home styles: a framed miniature of the home screen with
 * previous and next buttons and "12 / 13" between them. stringResource(R.string.k_set) appears once something other than [saved] is showing.
 */
@Composable
private fun PickerPage(title: String, count: Int, saved: Int, pop: () -> Unit, set: (Int) -> Unit, preview: @Composable (Int) -> Unit) {
    var index by remember { mutableIntStateOf(saved.coerceIn(0, count - 1)) }
    Screen(title, pop, action = if (index != saved) ({ HeaderButton(stringResource(R.string.k_set)) { set(index) } }) else null) {
        Box(Modifier.fillMaxSize()) {
            val frame = RoundedCornerShape(12.px)
            // Positions are from the top of the screen in Kalm; this box starts under the 135px header.
            Box(Modifier.offset(96.px, 44.px).size(288.px, 481.px).border(3.px, Color.Black, frame).clip(frame)) { preview(index) }
            val button = RoundedCornerShape(16.px)
            Box(Modifier.offset(43.px, 547.px).size(75.px).border(3.px, Color.Black, button).tap {
                index = (index + count - 1) % count
            }, contentAlignment = Alignment.Center) { Icon(36, draw = BackArrow) }
            BasicText("${index + 1}", Modifier.offset(180.px, 570.px), style = Body)
            BasicText("/", Modifier.offset(236.px, 570.px), style = Body)
            BasicText("$count", Modifier.offset(276.px, 570.px), style = Body)
            Box(Modifier.offset(362.px, 547.px).size(75.px).border(3.px, Color.Black, button).tap {
                index = (index + 1) % count
            }, contentAlignment = Alignment.Center) { Icon(36, draw = ForwardArrow) }
        }
    }
}

/** The home screen at six tenths of its size, as in Kalm's previews: a wallpaper in a home style, with stand-in text. */
@Composable
private fun MiniHome(wallpaper: String, style: Int) = Box(Modifier.fillMaxSize()) {
    Wallpaper(wallpaper, Modifier.fillMaxSize(), offline = Store.settings.offlineWallpaper && OfflinePlus.on, style = style)
    val side = styleSide(style)
    val across = listOf(Alignment.TopStart, Alignment.TopCenter, Alignment.TopEnd)[side]
    @Composable
    fun line(label: String, y: Int, size: Int) = Box(Modifier.fillMaxWidth().offset(0.px, y.px).padding(horizontal = 28.px)) {
        BasicText(label, Modifier.align(across), style = text(size))
    }
    line("12:00", 60, 38)
    line("Mon, Jan 1", 108, 19)
    if (styleButtons(style)) {
        val shape = RoundedCornerShape(13.px)
        for (x in listOf(14, 147)) for (y in listOf(332, 403)) {
            Box(Modifier.offset(x.px, y.px).size(126.px, 64.px).background(Color.White, shape).border(2.px, Color.Black, shape))
        }
    } else listOf(stringResource(R.string.k_phone), "SMS", stringResource(R.string.k_shortcut), stringResource(R.string.k_apps)).forEachIndexed { i, label -> line(label, 311 + 39 * i, 17) }
}

@Composable
private fun WallpaperPage(pop: () -> Unit) {
    val context = LocalContext.current
    val set = stringResource(R.string.k_wallpaper_set)
    PickerPage(stringResource(R.string.k_wallpaper), WALLPAPERS.size, WALLPAPERS.indexOf(Store.settings.wallpaper), pop, { index ->
        Store.update { it.copy(wallpaper = WALLPAPERS[index]) }
        Toast.makeText(context, set, Toast.LENGTH_SHORT).show()
    }) { index -> MiniHome(WALLPAPERS[index], Store.settings.homeStyle) }
}

/** Kalm's six home styles, shown on the current wallpaper. */
@Composable
private fun HomeStylePage(pop: () -> Unit) {
    val context = LocalContext.current
    val set = stringResource(R.string.k_home_style_set)
    PickerPage(stringResource(R.string.k_home_style), HOME_STYLES, Store.settings.homeStyle, pop, { index ->
        Store.update { it.copy(homeStyle = index) }
        Toast.makeText(context, set, Toast.LENGTH_SHORT).show()
    }) { index -> MiniHome(Store.settings.wallpaper, index) }
}
