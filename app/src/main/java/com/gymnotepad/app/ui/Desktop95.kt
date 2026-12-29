package com.gymnotepad.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import com.gymnotepad.app.R
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gymnotepad.app.data.Wallpaper
import com.gymnotepad.app.data.ActiveWorkout
import com.gymnotepad.app.data.CompletedWorkout
import com.gymnotepad.app.ui.components.*
import com.gymnotepad.app.ui.theme.Win95 as W
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.delay

private fun shortcuts(active: Boolean) = listOf(
    if (active) AppRoute.ActiveWorkout else AppRoute.StartWorkout,
    AppRoute.Catalog, AppRoute.Templates, AppRoute.History, AppRoute.Weight, AppRoute.Settings,
)

@Composable
private fun PixelIcon(route: AppRoute, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.width / 16
        fun rect(x: Int, y: Int, w: Int, h: Int, color: Color) =
            drawRect(color, Offset(x*u, y*u), Size(w*u, h*u))
        fun tile(x: Int, y: Int, w: Int, h: Int, color: Color) {
            rect(x,y,w,h,W.ink)
            rect(x+1,y+1,w-2,h-2,color)
            rect(x+1,y+1,w-2,1,W.paper)
        }
        when (route) {
            AppRoute.StartWorkout -> {
                for (i in 0..12) {
                    val width = 13 - 2 * kotlin.math.abs(i - 6)
                    rect(2,i+1,width,1,W.ink)
                    if (width > 3) rect(3,i+1,width-3,1,Color.Green)
                }
            }
            AppRoute.ActiveWorkout -> {
                tile(0,6,16,4,W.face)
                for (x in listOf(2,10)) tile(x,2,4,12,W.shadow)
            }
            AppRoute.Catalog -> {
                tile(1, 1, 13, 14, W.paper)
                tile(3, 0, 9, 4, W.face)
                for (y in listOf(6, 9, 12)) {
                    rect(3, y, 2, 1, W.title)
                    rect(6, y, 6, 1, W.ink)
                }
            }
            AppRoute.Templates -> {
                tile(0,2,8,6,Color.Yellow)
                tile(0,5,16,9,Color(0xFFFFCB30))
                rect(2,8,12,1,Color.Yellow)
            }
            AppRoute.History -> {
                tile(1,1,14,14,W.paper)
                rect(2,2,12,2,W.title)
                repeat(3) { rect(3+4*it,10-it*2,2,4+it*2,listOf(W.desktop,Color.Blue,Color.Red)[it]) }
            }
            AppRoute.Weight -> {
                tile(1,1,14,14,W.face)
                tile(4,3,8,5,W.paper)
                rect(8,5,1,2,Color.Red)
                for (x in listOf(3,9)) rect(x,9,4,4,W.desktop)
            }
            else -> {
                tile(2,1,12,11,W.face)
                tile(4,3,8,7,W.desktop)
                rect(5,4,6,1,W.title)
                tile(0,12,16,4,W.face)
                rect(10,14,4,1,W.ink)
            }
        }
    }
}

@Composable
fun Desktop95(active: ActiveWorkout?, last: CompletedWorkout?, wallpaper: Wallpaper, navigate: (AppRoute) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(W.desktop).safeDrawingPadding()) {
        val columns = if (maxWidth < 345.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f) 2 else 3
        val sheet = ImageBitmap.imageResource(R.drawable.gym95_atlas)
        val artHeight = (maxHeight - 210.dp).coerceIn(220.dp, maxOf(220.dp, maxWidth * 1.22f))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            shortcuts(active != null).chunked(columns).forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEach { route ->
                        Column(Modifier.weight(1f).clickable(role = Role.Button) { navigate(route) }.padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            if (route == AppRoute.Catalog) PixelIcon(route, Modifier.size(52.dp))
                            else SportShortcut(sheet, route)
                            Spacer(Modifier.height(6.dp))
                            Text(route.label, color = W.paper, style = W.body, textAlign = TextAlign.Center)
                        }
                    }
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (active != null) {
                val sets = active.exercises.flatMap { it.sets }
                Win95ResumeBar(sets.count { it.completed }, sets.size) { navigate(AppRoute.ActiveWorkout) }
            }
            WallpaperArt(sheet, wallpaper, Modifier.fillMaxWidth().height(if (active == null) artHeight else maxOf(210.dp, artHeight - 82.dp)))
            if (active == null) {
                Win95Window("Последняя тренировка") {
                    Text(last?.let { "${it.name} · упражнений: ${it.exercises.size}" }
                        ?: "Пока нет завершённых тренировок", style = W.body, color = W.ink)
                    Win95Button("Начать тренировку", { navigate(AppRoute.StartWorkout) }, Modifier.fillMaxWidth())
                }
            } else {
                Text(active.name, Modifier.padding(W.gap), color = W.paper, style = W.bold)
            }
        }
    }
}

@Composable
fun Taskbar95(page: String, active: ActiveWorkout?, navigate: (AppRoute) -> Unit) {
    var expanded by remember(page) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().background(W.face).bevel().padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Win95Button("Пуск", { expanded = true })
            DropdownMenu(expanded, { expanded = false }, shape = RectangleShape, containerColor = W.face) {
                (listOf(AppRoute.Home) + shortcuts(active != null)).forEach { route ->
                    Row(Modifier.widthIn(min = 216.dp).fillMaxWidth().heightIn(min = W.touch)
                        .clickable(role = Role.Button) {
                            expanded = false
                            navigate(route)
                        }.padding(W.gap), verticalAlignment = Alignment.CenterVertically) {
                        PixelIcon(route, Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(route.label, color = W.ink, style = W.body)
                    }
                }
            }
        }
        if (page != AppRoute.Home.route && page != AppRoute.ActiveWorkout.route && active != null) {
            Win95Button("−", { navigate(AppRoute.Home) }, description = "Свернуть на рабочий стол")
        }
        val resume = active != null && page != AppRoute.ActiveWorkout.route
        val target = when {
            resume -> AppRoute.ActiveWorkout
            page == AppRoute.Home.route -> AppRoute.StartWorkout
            else -> AppRoute.Home
        }
        Win95Button(when (target) {
            AppRoute.ActiveWorkout -> "Продолжить"
            AppRoute.StartWorkout -> "Начать"
            else -> "Свернуть"
        }, { navigate(target) }, Modifier.weight(1f))
        if (androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.2f) TaskClock()
    }
}

@Composable
private fun TaskClock() {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - now % 60_000L)
            now = System.currentTimeMillis()
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    val clock = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    Text(clock.format(Date(now)),
        Modifier.bevel(true).padding(6.dp), style = W.body, color = W.ink)
}
