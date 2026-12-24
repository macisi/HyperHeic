package io.github.macisi.hyperheic.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.squircle.addSquircleRect

/**
 * HyperOS 4 continuous-curvature (G2 squircle) shape powered by Miuix's [addSquircleRect].
 */
@Immutable
class HyperSquircleShape(
    val topStart: Dp = 0.dp,
    val topEnd: Dp = 0.dp,
    val bottomEnd: Dp = 0.dp,
    val bottomStart: Dp = 0.dp,
) : Shape {
    constructor(radius: Dp) : this(radius, radius, radius, radius)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val tl = with(density) { (if (layoutDirection == LayoutDirection.Ltr) topStart else topEnd).toPx() }.coerceAtLeast(0f)
        val tr = with(density) { (if (layoutDirection == LayoutDirection.Ltr) topEnd else topStart).toPx() }.coerceAtLeast(0f)
        val br = with(density) { (if (layoutDirection == LayoutDirection.Ltr) bottomEnd else bottomStart).toPx() }.coerceAtLeast(0f)
        val bl = with(density) { (if (layoutDirection == LayoutDirection.Ltr) bottomStart else bottomEnd).toPx() }.coerceAtLeast(0f)
        if (tl <= 0f && tr <= 0f && br <= 0f && bl <= 0f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val path = Path().apply {
            addSquircleRect(
                width = size.width,
                height = size.height,
                topLeft = tl,
                topRight = tr,
                bottomRight = br,
                bottomLeft = bl,
            )
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is HyperSquircleShape &&
            other.topStart == topStart &&
            other.topEnd == topEnd &&
            other.bottomEnd == bottomEnd &&
            other.bottomStart == bottomStart

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        return result
    }
}
