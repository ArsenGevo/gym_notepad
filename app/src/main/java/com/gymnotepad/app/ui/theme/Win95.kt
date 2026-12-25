package com.gymnotepad.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Win95 {
    val desktop = Color(0xFF008080)
    val face = Color(0xFFC0C0C0)
    val shadow = Color(0xFF808080)
    val light = Color(0xFFDFDFDF)
    val title = Color(0xFF000080)
    val ink = Color.Black
    val paper = Color.White
    val success = Color(0xFF006000)
    val note = Color(0xFFFFFFCC)
    val touch = 48.dp
    val gap = 8.dp
    val body = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 21.sp)
    val bold = body.copy(fontWeight = FontWeight.Bold)
    val heading = bold.copy(fontSize = 18.sp, lineHeight = 23.sp)
}
