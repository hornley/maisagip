package com.maisagip.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val KernelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
val SmallKernelShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 12.dp, bottomStart = 12.dp)
val HuskShape = RoundedCornerShape(topStart = 36.dp, topEnd = 12.dp, bottomEnd = 36.dp, bottomStart = 12.dp)
val PillShape = RoundedCornerShape(percent = 50)

val MaisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
    val gutter = 20.dp
}
