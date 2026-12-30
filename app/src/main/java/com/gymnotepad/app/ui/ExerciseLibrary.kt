package com.gymnotepad.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymnotepad.app.data.ExerciseDefinition
import com.gymnotepad.app.domain.LoadMode
import com.gymnotepad.app.domain.LoadMode.*
import com.gymnotepad.app.domain.LoadProgressionType.*

internal enum class Pose {
    BENCH, INCLINE, PUSH, FLY, PULL, CABLE, ROW, HINGE, SQUAT, LUNGE, LEGS, BRIDGE,
    PRESS, RAISE, FRONT, REVERSE, CURL, HAMMER, DIPS, EXTEND, CRUNCH, HANG, TWIST, CLIMB,
    BAR, DUMBBELL, STACK, BODY
}

internal data class LibraryItem(val group: String, val name: String, val mode: LoadMode, val pose: Pose) {
    fun draft() = ExerciseDefinition("", name, mode, when (mode) {
        EXTERNAL_TOTAL -> BARBELL_PLATES
        DUMBBELL_PER_HAND -> DUMBBELL_2_KG
        MACHINE, ASSISTANCE -> CUSTOM_VALUES
        BODYWEIGHT, BODYWEIGHT_ADDED -> NONE
    }, emptyList(), if (mode == EXTERNAL_TOTAL) 20_000L else null)
}

internal val library = listOf(
    LibraryItem("Грудь", "Жим штанги лёжа", EXTERNAL_TOTAL, Pose.BENCH),
    LibraryItem("Грудь", "Жим гантелей на наклонной", DUMBBELL_PER_HAND, Pose.INCLINE),
    LibraryItem("Грудь", "Отжимания от пола", BODYWEIGHT, Pose.PUSH),
    LibraryItem("Грудь", "Разведение гантелей лёжа", DUMBBELL_PER_HAND, Pose.FLY),
    LibraryItem("Спина", "Подтягивания", BODYWEIGHT, Pose.PULL),
    LibraryItem("Спина", "Тяга верхнего блока", MACHINE, Pose.CABLE),
    LibraryItem("Спина", "Тяга штанги в наклоне", EXTERNAL_TOTAL, Pose.ROW),
    LibraryItem("Спина", "Становая тяга", EXTERNAL_TOTAL, Pose.HINGE),
    LibraryItem("Ноги", "Приседания со штангой", EXTERNAL_TOTAL, Pose.SQUAT),
    LibraryItem("Ноги", "Выпады с гантелями", DUMBBELL_PER_HAND, Pose.LUNGE),
    LibraryItem("Ноги", "Жим ногами", MACHINE, Pose.LEGS),
    LibraryItem("Ноги", "Ягодичный мост", BODYWEIGHT, Pose.BRIDGE),
    LibraryItem("Плечи", "Жим гантелей сидя", DUMBBELL_PER_HAND, Pose.PRESS),
    LibraryItem("Плечи", "Махи гантелями в стороны", DUMBBELL_PER_HAND, Pose.RAISE),
    LibraryItem("Плечи", "Подъём гантелей перед собой", DUMBBELL_PER_HAND, Pose.FRONT),
    LibraryItem("Плечи", "Обратная бабочка", MACHINE, Pose.REVERSE),
    LibraryItem("Руки", "Сгибание рук со штангой", EXTERNAL_TOTAL, Pose.CURL),
    LibraryItem("Руки", "Молотковые сгибания", DUMBBELL_PER_HAND, Pose.HAMMER),
    LibraryItem("Руки", "Отжимания на брусьях", BODYWEIGHT, Pose.DIPS),
    LibraryItem("Руки", "Разгибание рук на блоке", MACHINE, Pose.EXTEND),
    LibraryItem("Пресс", "Скручивания", BODYWEIGHT, Pose.CRUNCH),
    LibraryItem("Пресс", "Подъём ног в висе", BODYWEIGHT, Pose.HANG),
    LibraryItem("Пресс", "Русские скручивания", BODYWEIGHT, Pose.TWIST),
    LibraryItem("Пресс", "Скалолаз", BODYWEIGHT, Pose.CLIMB),
)

private val poses = library.associate { it.name.lowercase() to it.pose }

@Composable
internal fun ExerciseIcon(name: String, mode: LoadMode, size: Dp = 48.dp) {
    val pose = poses[name.trim().lowercase()] ?: when (mode) {
        DUMBBELL_PER_HAND -> Pose.DUMBBELL
        EXTERNAL_TOTAL -> Pose.BAR
        MACHINE, ASSISTANCE -> Pose.STACK
        BODYWEIGHT, BODYWEIGHT_ADDED -> Pose.BODY
    }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 32f, pivot = Offset.Zero) {
            val ink = Color(0xFF142044)
            val blue = Color(0xFF2860CC)
            val skin = Color(0xFFFFBD80)
            val teal = Color(0xFF00A99D)
            val gold = Color(0xFFFFB522)
            fun point(x: Int, y: Int) = Offset(x.toFloat(), y.toFloat())
            fun line(x: Int, y: Int, endX: Int, endY: Int, color: Color = ink, width: Float = 2f) {
                drawLine(color, point(x,y), point(endX,endY), width, StrokeCap.Round)
            }
            fun limb(x: Int, y: Int, endX: Int, endY: Int, color: Color = skin, width: Float = 2f) {
                line(x,y,endX,endY,ink,width + 1.5f)
                line(x,y,endX,endY,color,width)
            }
            fun weight(x: Int, y: Int, span: Int = 3) {
                line(x-span,y,x+span,y)
                for (i in listOf(x-span,x+span)) limb(i,y-2,i,y+2,gold)
            }
            fun body(x: Int, y: Int, hipX: Int, hipY: Int, headX: Int = x, headY: Int = y-5) {
                limb(x,y,hipX,hipY,teal,5f)
                drawCircle(ink, 3.5f, point(headX,headY))
                drawCircle(skin, 2.5f, point(headX,headY))
                line(headX-2,headY-2,headX+1,headY-2)
            }
            fun legs(x: Int, y: Int, kneeX: Int, kneeY: Int, footX: Int, footY: Int) {
                limb(x,y,kneeX,kneeY,blue,3f)
                limb(kneeX,kneeY,footX,footY,blue)
                line(footX-1,footY,footX+2,footY)
            }
            line(4,30,28,30,Color(0xFFC9D2DB))
            when (pose) {
                Pose.BAR, Pose.DUMBBELL -> {
                    val span = if (pose == Pose.BAR) 11 else 7
                    weight(16,16,span)
                    for (x in listOf(19-span,13+span)) limb(x,10,x,22,blue,3f)
                }
                Pose.STACK -> {
                    line(6,4,6,28); line(26,4,26,28); line(6,4,26,4); line(16,4,16,14)
                    for (y in 14..26 step 4) limb(10,y,22,y,if (y == 18) gold else teal)
                }
                Pose.BENCH, Pose.INCLINE, Pose.FLY -> {
                    val y = if (pose == Pose.INCLINE) 14 else 19
                    line(3,y+3,18,22); line(8,22,8,28); line(18,22,18,28)
                    legs(17,19,24,19,25,28)
                    body(8,y,17,19,4,y-2)
                    limb(8,y,11,y-9)
                    weight(11,y-9,if (pose == Pose.BENCH) 8 else 3)
                    if (pose == Pose.FLY) { limb(9,y,22,12); weight(23,12) }
                }
                Pose.PUSH, Pose.CLIMB -> {
                    legs(16,20,if (pose == Pose.PUSH) 22 else 12,24,27,28)
                    body(8,16,16,20,4,13); limb(8,16,7,28); line(5,28,9,28)
                    if (pose == Pose.CLIMB) legs(16,20,21,24,26,28)
                }
                Pose.SQUAT, Pose.LUNGE, Pose.LEGS -> {
                    val squat = pose == Pose.SQUAT
                    val press = pose == Pose.LEGS
                    val x = if (press) 6 else 14
                    val y = if (press) 16 else 10
                    if (press) { line(2,15,12,27); line(21,3,29,12) }
                    if (pose == Pose.LUNGE) legs(12,21,7,27,2,28)
                    legs(12,21,22,19,if (press) 24 else 22,if (press) 9 else 28)
                    body(x,y,12,21); limb(x,y,17,if (squat) 12 else 18)
                    if (squat) weight(14,11,11)
                    if (pose == Pose.LUNGE) weight(17,19)
                }
                Pose.ROW, Pose.HINGE -> {
                    legs(10,17,15,21,13,28); body(19,12,10,17,22,8)
                    val y = if (pose == Pose.ROW) 18 else 26
                    limb(19,12,18,y); weight(18,y,9)
                }
                Pose.CRUNCH, Pose.TWIST, Pose.BRIDGE -> {
                    val bridge = pose == Pose.BRIDGE
                    val hip = if (bridge) 19 else 26
                    val y = if (bridge) 26 else 17
                    legs(15,hip,22,17,26,28); body(7,y,15,hip,4,y-4)
                    if (pose == Pose.TWIST) { limb(7,y,16,13); drawCircle(gold,3f,point(16,13)) }
                    else if (bridge) limb(7,y,16,28) else limb(7,y,11,12)
                }
                Pose.PULL, Pose.CABLE, Pose.HANG -> {
                    if (pose == Pose.CABLE) { line(16,1,16,5); line(10,24,20,24) }
                    val y = if (pose == Pose.CABLE) 5 else 2
                    limb(3,y,29,y,gold)
                    for (s in listOf(-1,1)) limb(16,13,16+10*s,y)
                    body(16,13,16,21)
                    when (pose) {
                        Pose.HANG -> legs(16,21,22,20,28,17)
                        Pose.CABLE -> legs(16,21,24,21,24,28)
                        else -> legs(16,21,16,26,10,28)
                    }
                }
                else -> {
                    val seated = pose == Pose.PRESS
                    if (seated) { line(8,22,24,22); line(16,22,16,29) }
                    if (pose == Pose.EXTEND) { line(26,2,26,23); line(6,2,6,23) }
                    for (s in listOf(-1,1)) {
                        legs(16,19,16+4*s,if (seated) 20 else 24,16+5*s,28)
                        val (dx,y) = when (pose) {
                            Pose.PRESS -> 10 to 5
                            Pose.RAISE -> 12 to 11
                            Pose.FRONT -> 7 to 9
                            Pose.REVERSE -> 13 to 6
                            Pose.CURL -> 8 to 13
                            Pose.HAMMER -> 10 to if (s < 0) 11 else 21
                            Pose.DIPS, Pose.EXTEND -> 10 to 21
                            else -> 11 to 16
                        }
                        val x = 16+dx*s
                        val elbow = if (pose == Pose.CURL || pose == Pose.HAMMER) 17 else (10+y)/2
                        limb(16,11,16+6*s,elbow); limb(16+6*s,elbow,x,y)
                        when (pose) {
                            Pose.DIPS -> line(x,21,x,29)
                            Pose.EXTEND, Pose.REVERSE -> drawCircle(gold,2f,point(x,y))
                            Pose.BODY, Pose.CURL -> Unit
                            else -> weight(x,y)
                        }
                    }
                    body(16,11,16,19)
                    if (pose == Pose.CURL) weight(16,13,11)
                }
            }
        }
    }
}
