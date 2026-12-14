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

    /** Tile radius scales with the tile: 14 dp on the 81 dp gameplay tile. */
    fun tileRadius(tileSize: Dp): Dp = TileRadiusAtReference * (tileSize / ReferenceTile)

    /** Focus cursor radius scales with the tile: 15 dp on the 81 dp gameplay tile. */
    fun cursorRadius(tileSize: Dp): Dp = CursorRadiusAtReference * (tileSize / ReferenceTile)

    fun tile(tileSize: Dp): Shape = RoundedCornerShape(tileRadius(tileSize))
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
