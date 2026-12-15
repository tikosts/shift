package com.shiftpuzzle.tv.ui.theme

import androidx.compose.ui.unit.dp

/** Sizes and spacing from the design spec §1 and §3, on the 960 × 540 dp canvas. */
object ShiftDimens {
    // Overscan-safe area: no text or focusable item outside it.
    val SafeHorizontal = 48.dp
    val SafeVertical = 27.dp

    // Board
    val TileGameplay = 81.dp
    val TileGap = 9.dp
    val BoardPadding = 9.dp
    val BoardTintPadding = 12.dp
    val TileLip = 5.dp
    val TileLift = 3.dp
    val MovableArrowWidth = 7.dp
    val MovableArrowHeight = 8.dp
    val MovableArrowInset = 6.dp
    val InvalidRingGap = 2.dp
    val InvalidRingWidth = 2.dp
    val CursorRingGap = 2.5.dp
    val CursorRingWidth = 2.dp
    val EmptyHairline = 1.dp

    // Pill button
    val PillHeight = 34.dp
    val PillPaddingHorizontal = 17.dp
    val PillIcon = 13.dp
    val PillIconGap = 9.dp
    val PillRingGap = 2.dp
    val PillRingWidth = 1.5.dp
    val PillLift = 2.dp
    const val PILL_FOCUS_SCALE = 1.02f

    // Cards
    val CardRingGap = 3.dp
    val CardRingWidth = 2.5.dp
    val CardLift = 2.dp
    val CardGap = 10.dp
    val IconTile = 39.dp
    val SettingIconTile = 43.dp

    // Level path
    val LevelNode = 60.dp

    /** Nodes shrink on a page of 11 or 12 nodes (a bonus or two on it) so the row still fits. */
    /** How far the path row reaches into each side margin. */
    val PathBleed = 22.dp
    val LevelNodeCompact = 52.dp
    val BonusHaloWidth = 3.dp
    val BonusLockedHairline = 1.5.dp
    val LevelNodeZigzag = 21.dp
    val NodeRingGap = 3.5.dp
    val NodeRingWidth = 3.dp
    const val NODE_FOCUS_SCALE = 1.1f

    // Gameplay screen
    val GameColumnGap = 27.dp
    val GameSideGap = 9.dp
    val GameCardPaddingHorizontal = 15.dp
    val GameCardPaddingVertical = 13.dp
    val PaceBarHeight = 7.dp
    val ActionColumnWidth = 150.dp

    // Home and Levels
    val HubGap = 18.dp
    val HubCardPadding = 14.dp
    val HubRingGap = 3.dp
    val HubRingWidth = 2.5.dp
    val DailyHeroBoardTile = 33.dp
    val DailyScreenBoardTile = 34.dp
    val DailyHeroPaddingHorizontal = 26.dp
    val DailyHeroPaddingVertical = 24.dp
    val PathLine = 3.dp
    val LevelNodeLabelGap = 10.dp
    val LevelDetailSquare = 44.dp

    // Welcome and How to play
    val WelcomeBoardTile = 78.dp
    val WelcomeBoardGap = 9.dp
    val HowToTile = 40.dp
    val HowToWellHeight = 90.dp

    // Results screen
    val ResultsStarSide = 50.dp
    val ResultsStarCentre = 70.dp
    val ResultsCardWidth = 118.dp
    val ResultsBoardTile = 54.dp

    // Overlays
    val ConfirmDialogPaddingHorizontal = 26.dp
    val ConfirmDialogPaddingVertical = 24.dp
    val DialogIconTile = 30.dp
    val PauseSheetPadding = 24.dp
    val ConfirmDialogWidth = 440.dp
    val PauseSheetWidth = 340.dp
    val ToastBottom = 44.dp
}

/** Opacity tokens from the design spec §2–3. */
object ShiftAlpha {
    const val BOARD_TINT = 0.18f
    const val TILE_LIP = 0.22f
    const val MOVABLE_ARROW = 0.45f
    const val ON_COLOR_PILL = 0.14f
    const val SCRIM = 0.74f
    const val STAR_OFF_FILL = 0.16f
}
