package com.shiftpuzzle.tv.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Corner radii from the design spec §2 "Shape and elevation" and §3. */
object ShiftShapes {
    /** Gameplay tile edge that the tile radii below are defined against. */
    private val ReferenceTile = 81.dp
    private val TileRadiusAtReference = 14.dp
    private val CursorRadiusAtReference = 15.dp

    /** Share of the usual tile radius used on the small display boards (Daily, solved screen). */
    const val SmallBoardCornerScale = 0.65f

    /** Tile radius scales with the tile: 14 dp on the 81 dp gameplay tile; [scale] rounds it less on small boards. */
    fun tileRadius(tileSize: Dp, scale: Float = 1f): Dp = TileRadiusAtReference * (tileSize / ReferenceTile) * scale

    /** Focus cursor radius scales with the tile: 15 dp on the 81 dp gameplay tile. */
    fun cursorRadius(tileSize: Dp): Dp = CursorRadiusAtReference * (tileSize / ReferenceTile)

    fun tile(tileSize: Dp, scale: Float = 1f): Shape = RoundedCornerShape(tileRadius(tileSize, scale))
    fun cursor(tileSize: Dp): Shape = RoundedCornerShape(cursorRadius(tileSize))

    val IconTile = RoundedCornerShape(10.dp)
    val Confetti = RoundedCornerShape(4.dp)
    val LevelNode = RoundedCornerShape(15.dp)
    val CardSmall = RoundedCornerShape(16.dp)
    val Card = RoundedCornerShape(18.dp)
    val CardLarge = RoundedCornerShape(20.dp)
    val Hero = RoundedCornerShape(22.dp)
    val Dialog = RoundedCornerShape(22.dp)
    val BoardFrame = RoundedCornerShape(22.dp)
    val BoardTint = RoundedCornerShape(30.dp)

    /** Buttons, chips, toasts. */
    val Pill: Shape = CircleShape
}
