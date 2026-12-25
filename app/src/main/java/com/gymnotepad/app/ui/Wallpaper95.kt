package com.gymnotepad.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.gymnotepad.app.R
import com.gymnotepad.app.data.Wallpaper
import com.gymnotepad.app.ui.components.Win95Window
import com.gymnotepad.app.ui.components.bevel
import com.gymnotepad.app.ui.theme.Win95 as W
import kotlin.math.roundToInt

// Artwork coordinates in the approved 1536 × 1024 sheet. Do not scale the nodpi resource.
private data class Region(val left: Int, val top: Int, val width: Int, val height: Int)

private val Wallpaper.label get() = when (this) {
    Wallpaper.OLD_SCHOOL_GYM -> "Old School Gym"
    Wallpaper.CLASSIC_GYM -> "Classic Gym"
}

@Composable
private fun Artwork(sheet: ImageBitmap, region: Region, modifier: Modifier) {
    Canvas(modifier) {
        val scale = minOf(size.width / region.width, size.height / region.height)
        val width = (scale * region.width).roundToInt()
        val height = (scale * region.height).roundToInt()
        drawImage(
            image = sheet,
            srcOffset = IntOffset(region.left, region.top),
            srcSize = IntSize(region.width, region.height),
            dstOffset = IntOffset((size.width.toInt() - width) / 2, (size.height.toInt() - height) / 2),
            dstSize = IntSize(width, height),
            filterQuality = FilterQuality.Low,
        )
    }
}

@Composable
internal fun SportShortcut(sheet: ImageBitmap, route: AppRoute) {
    val region = when (route) {
        AppRoute.StartWorkout, AppRoute.ActiveWorkout -> Region(24, 28, 155, 114)
        AppRoute.Templates -> Region(200, 17, 119, 126)
        AppRoute.History -> Region(30, 185, 140, 119)
        AppRoute.Weight -> Region(184, 187, 140, 116)
        AppRoute.Settings -> Region(351, 186, 129, 117)
        else -> return
    }
    Artwork(sheet, region, Modifier.size(66.dp, 52.dp))
}

@Composable
internal fun WallpaperArt(sheet: ImageBitmap, wallpaper: Wallpaper, modifier: Modifier) {
    val region = when (wallpaper) {
        Wallpaper.OLD_SCHOOL_GYM -> Region(522, 351, 493, 594)
        Wallpaper.CLASSIC_GYM -> Region(10, 470, 492, 382)
    }
    Artwork(sheet, region, modifier.background(W.desktop)
        .semantics { contentDescription = "Gym Notepad 95 · ${wallpaper.label}" })
}

@Composable
fun WallpaperPicker(selected: Wallpaper, onSelect: (Wallpaper) -> Unit) {
    val sheet = ImageBitmap.imageResource(R.drawable.gym95_atlas)
    Win95Window("Обои рабочего стола") {
        Column(Modifier.selectableGroup()) {
            Wallpaper.entries.forEach { option ->
                val chosen = option == selected
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(chosen, role = Role.RadioButton) { onSelect(option) }
                        .background(if (chosen) W.title else W.face).padding(W.gap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WallpaperArt(sheet, option, Modifier.size(68.dp, 78.dp).bevel(true))
                    Text(option.label, Modifier.weight(1f), style = W.bold,
                        color = if (chosen) W.paper else W.ink)
                    if (chosen) Text("✓", style = W.heading, color = W.paper)
                }
            }
        }
    }
}
