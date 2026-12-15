package com.shiftpuzzle.tv.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.PuzzleEngine
import com.shiftpuzzle.tv.domain.describeCell
import com.shiftpuzzle.tv.model.Board
import com.shiftpuzzle.tv.model.Cell
import com.shiftpuzzle.tv.model.Direction
import com.shiftpuzzle.tv.ui.game.BoardUiState
import com.shiftpuzzle.tv.ui.game.InvalidPress
import com.shiftpuzzle.tv.ui.theme.LocalMotionSpec
import com.shiftpuzzle.tv.ui.theme.LocalScreenColors
import com.shiftpuzzle.tv.ui.theme.MotionSpec
import com.shiftpuzzle.tv.ui.theme.ShiftAlpha
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftDimens
import com.shiftpuzzle.tv.ui.theme.ShiftShapes
import com.shiftpuzzle.tv.ui.theme.ShiftType
import kotlinx.coroutines.delay
import kotlin.math.sin

object BoardTags {
    const val BOARD = "board"
    fun tile(value: Int) = "tile-$value"
}

/**
 * The interactive gameplay board: one focus target with its own key handling (not 16 focusable cells),
 * so D-pad movement is exact and can never slide a tile.
 *
 * - D-pad (repeats allowed): [onNavigate]; return true if handled. Moves the selection only.
 * - OK (D-pad centre, Enter, numpad Enter, gamepad A): [onOk], on the first key-down only.
 */
@Composable
fun GameBoard(
    state: BoardUiState,
    tint: Color,
    onNavigate: (Direction) -> Boolean,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onFocusChange: (Boolean) -> Unit = {},
    outline: Color? = null,
) {
    var focused by remember { mutableStateOf(false) }
    ShiftBoard(
        board = state.board,
        tint = tint,
        selected = state.selected,
        showCursor = focused && !state.solved,
        invalid = state.invalid,
        solved = state.solved,
        layoutVersion = state.layoutVersion,
        outline = outline,
        modifier = modifier
            .testTag(BoardTags.BOARD)
            .semantics { contentDescription = describeCell(state.board, state.selected) }
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                onFocusChange(it.isFocused)
            }
            .onKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionUp -> Direction.Up
                    Key.DirectionDown -> Direction.Down
                    Key.DirectionLeft -> Direction.Left
                    Key.DirectionRight -> Direction.Right
                    else -> null
                }
                when {
                    direction != null ->
                        if (event.type == KeyEventType.KeyDown) onNavigate(direction) else true
                    event.key in OkKeys -> {
                        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onOk()
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
    )
}

private val OUTLINE_WIDTH = 1.5.dp

private val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA)

/**
 * Board visuals: tint frame, surface frame, 16 slots, tiles and the focus cursor.
 * Tiles are positioned by cell and animate there (slide) when the board changes.
 */
@Composable
fun ShiftBoard(
    board: Board,
    tint: Color,
    modifier: Modifier = Modifier,
    tileSize: Dp = ShiftDimens.TileGameplay,
    gap: Dp = ShiftDimens.TileGap,
    numberStyle: TextStyle = ShiftType.TileNumberGameplay,
    selected: Cell? = null,
    showCursor: Boolean = false,
    showMovable: Boolean = true,
    invalid: InvalidPress? = null,
    solved: Boolean = false,
    layoutVersion: Int = 0,
    /** Share of the usual tile corner radius; the small display boards pass [ShiftShapes.SmallBoardCornerScale]. */
    cornerScale: Float = 1f,
    /** A thin outline in this colour around the board frame (the Expert tier's accent); null for none. */
    outline: Color? = null,
    /** The colour the empty cell's well is a dark shade of; the display boards (ink tint) pass their card colour. */
    wellTint: Color = tint,
) {
    val screen = LocalScreenColors.current
    val motion = LocalMotionSpec.current
    val grid = tileSize * Board.SIZE + gap * (Board.SIZE - 1)
    // Concentric corners: each outer shape's radius is the inner one's plus the space between them, so the
    // gap stays the same width around the corners as along the straight edges.
    val frameRadius = ShiftShapes.tileRadius(tileSize, cornerScale) + gap
    val frameShape = RoundedCornerShape(frameRadius)
    val tintShape = RoundedCornerShape(frameRadius + ShiftDimens.BoardTintPadding)
    Box(
        modifier = modifier
            .background(tint.copy(alpha = ShiftAlpha.BOARD_TINT), tintShape)
            .padding(ShiftDimens.BoardTintPadding),
    ) {
        Box(
            Modifier
                .drawBehind {
                    if (solved) {
                        drawOutsideRing(frameRadius, gap = 0.dp, width = 2.5.dp, color = ShiftColors.Success, gapColor = null)
                    }
                }
                .shadow(18.dp, frameShape, clip = false)
                .background(screen.surface, frameShape)
                .border(1.dp, Color.White.copy(alpha = 0.04f), frameShape)
                .let { if (outline != null) it.border(OUTLINE_WIDTH, outline, frameShape) else it }
                .padding(gap),
        ) {
            Box(Modifier.size(grid)) {
                val pitch = tileSize + gap
                Cell.all.forEach { cell ->
                    EmptySlot(
                        isEmpty = cell == board.emptyCell,
                        size = tileSize,
                        cornerScale = cornerScale,
                        well = emptyWell(wellTint),
                        modifier = Modifier.cellOffset(cell, pitch),
                    )
                }
                val movable = if (showMovable && !solved) PuzzleEngine.movableCells(board).toSet() else emptySet()
                key(layoutVersion) {
                    (1 until Board.CELLS).forEach { value ->
                        val cell = board.cellOf(value)
                        key(value) {
                            NumberTile(
                                value = value,
                                cell = cell,
                                pitch = pitch,
                                size = tileSize,
                                numberStyle = numberStyle,
                                movableDirection = if (cell in movable) PuzzleEngine.slideDirection(board, cell) else null,
                                selected = showCursor && cell == selected,
                                invalid = invalid?.takeIf { it.cell == cell },
                                solved = solved,
                                motion = motion,
                                cornerScale = cornerScale,
                            )
                        }
                    }
                }
                if (selected != null) {
                    FocusCursor(
                        cell = selected,
                        pitch = pitch,
                        size = tileSize,
                        visible = showCursor,
                        lifted = board[selected] != Board.EMPTY,
                        motion = motion,
                    )
                }
            }
        }
    }
}

private fun Modifier.cellOffset(cell: Cell, pitch: Dp): Modifier =
    offset(x = pitch * cell.column, y = pitch * cell.row)

@Composable
private fun animatedCellOffset(cell: Cell, pitch: Dp, durationMs: Int, label: String): IntOffset {
    val density = LocalDensity.current
    val target = with(density) { IntOffset((pitch * cell.column).roundToPx(), (pitch * cell.row).roundToPx()) }
    val spec: AnimationSpec<IntOffset> = if (durationMs > 0) tween(durationMs, easing = MotionSpec.EaseOut) else snap()
    return animateIntOffsetAsState(target, spec, label = label).value
}

/** The empty cell's well: a very dark shade of the board's own colour (the difficulty colour, gold on a bonus). */
fun emptyWell(tint: Color): Color = lerp(tint, Color.Black, EMPTY_WELL_DARKNESS)

private const val EMPTY_WELL_DARKNESS = 0.78f

/** A slot under each cell; the empty cell is a near-black recessed well with a hairline. */
@Composable
private fun EmptySlot(isEmpty: Boolean, size: Dp, cornerScale: Float, well: Color, modifier: Modifier) {
    val shape = ShiftShapes.tile(size, cornerScale)
    Box(
        modifier
            .size(size)
            .background(if (isEmpty) well else Color.Black.copy(alpha = 0.18f), shape)
            .then(
                if (isEmpty) {
                    Modifier
                        .clip(shape)
                        .drawBehind {
                            // Inner shadow from the top edge (CSS inset 0 2 6 rgba(0,0,0,.8)).
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.8f),
                                    1f to Color.Transparent,
                                    endY = 8.dp.toPx(),
                                ),
                                size = Size(this.size.width, 8.dp.toPx()),
                            )
                        }
                        .border(ShiftDimens.EmptyHairline, ShiftColors.EmptyHairline, shape)
                } else {
                    Modifier
                },
            ),
    )
}

/**
 * A numbered tile: face in its home-row colour, bottom lip, number. States: movable (arrow toward the
 * empty cell), selected (lift + shadow, solid arrow), invalid (coral ring + wobble), solved (hop).
 */
@Composable
private fun NumberTile(
    value: Int,
    cell: Cell,
    pitch: Dp,
    size: Dp,
    numberStyle: TextStyle,
    movableDirection: Direction?,
    selected: Boolean,
    invalid: InvalidPress?,
    solved: Boolean,
    motion: MotionSpec,
    cornerScale: Float,
) {
    val offset = animatedCellOffset(cell, pitch, motion.tileSlideMs, label = "tile-$value")
    val focusSpec: AnimationSpec<Dp> = if (motion.focusMs > 0) tween(motion.focusMs, easing = MotionSpec.EaseOut) else snap()
    val lift by animateDpAsState(if (selected) motion.tileLift else 0.dp, focusSpec, label = "lift-$value")
    val elevation by animateDpAsState(if (selected) 10.dp else 0.dp, focusSpec, label = "shadow-$value")

    // Invalid press: wobble (degrees) and coral ring (alpha), restarted for every new press id.
    val wobble = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    LaunchedEffect(invalid?.id) {
        if (invalid == null) {
            wobble.snapTo(0f)
            ring.snapTo(0f)
            return@LaunchedEffect
        }
        if (!motion.invalidRing) return@LaunchedEffect
        val duration = motion.invalidMs
        if (motion.invalidWobbleDegrees > 0f) {
            ring.snapTo(1f)
            val d = motion.invalidWobbleDegrees
            wobble.animateTo(
                0f,
                keyframes {
                    durationMillis = duration
                    0f at 0 using LinearEasing
                    -d at duration * 20 / 100 using LinearEasing
                    d * 0.8f at duration * 40 / 100 using LinearEasing
                    -d * 0.6f at duration * 60 / 100 using LinearEasing
                    d * 0.4f at duration * 80 / 100 using LinearEasing
                },
            )
            ring.snapTo(0f)
        } else {
            // Reduced motion: the ring pulses in and out, no movement.
            ring.animateTo(
                0f,
                keyframes {
                    durationMillis = duration
                    0f at 0
                    1f at duration / 2
                },
            )
        }
    }

    // Solved: tiles hop in order 1 → 15.
    val hop = remember { Animatable(0f) }
    LaunchedEffect(solved) {
        if (solved && motion.solvedHop) {
            delay((value * motion.solvedHopStaggerMs).toLong())
            hop.snapTo(0f)
            hop.animateTo(1f, tween(HOP_MS, easing = LinearEasing))
        } else {
            hop.snapTo(0f)
        }
    }

    val ringGapColor = LocalScreenColors.current.surface
    val shape = ShiftShapes.tile(size, cornerScale)
    val radius = ShiftShapes.tileRadius(size, cornerScale)
    val lip = ShiftDimens.TileLip * (size / ShiftDimens.TileGameplay)
    val arrowColor = ShiftColors.OnColor.copy(alpha = if (selected) 1f else ShiftAlpha.MOVABLE_ARROW)
    Box(
        modifier = Modifier
            .offset { offset }
            .size(size)
            .testTag(BoardTags.tile(value))
            .graphicsLayer {
                val bump = hopBump(hop.value)
                translationY = -lift.toPx() - HOP_HEIGHT.toPx() * bump
                scaleX = 1f + HOP_SCALE * bump
                scaleY = scaleX
                rotationZ = wobble.value
                shadowElevation = elevation.toPx()
                this.shape = shape
                clip = false
            }
            .drawBehind {
                drawOutsideRing(
                    cornerRadius = radius,
                    gap = ShiftDimens.InvalidRingGap,
                    width = ShiftDimens.InvalidRingWidth,
                    color = ShiftColors.Danger,
                    gapColor = ringGapColor,
                    alpha = ring.value,
                )
            }
            .background(ShiftColors.tileColor(value), shape)
            .drawWithContent {
                drawTileLip(radius.toPx(), lip.toPx(), Color.Black.copy(alpha = ShiftAlpha.TILE_LIP))
                drawContent()
                movableDirection?.let {
                    drawMovableArrow(
                        direction = it,
                        width = ShiftDimens.MovableArrowWidth,
                        height = ShiftDimens.MovableArrowHeight,
                        inset = ShiftDimens.MovableArrowInset,
                        color = arrowColor,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(value.toString(), style = numberStyle)
    }
}

/** Separate layer over the board: white ring with a surface-coloured gap; follows the selected tile's lift. */
@Composable
private fun FocusCursor(cell: Cell, pitch: Dp, size: Dp, visible: Boolean, lifted: Boolean, motion: MotionSpec) {
    val offset = animatedCellOffset(cell, pitch, motion.focusMs, label = "cursor")
    val fade: AnimationSpec<Float> = if (motion.focusMs > 0) tween(motion.focusMs) else snap()
    val alpha by animateFloatAsState(if (visible) 1f else 0f, fade, label = "cursor-alpha")
    val focusSpec: AnimationSpec<Dp> = if (motion.focusMs > 0) tween(motion.focusMs, easing = MotionSpec.EaseOut) else snap()
    val lift by animateDpAsState(if (lifted) motion.tileLift else 0.dp, focusSpec, label = "cursor-lift")
    val radius = ShiftShapes.cursorRadius(size)
    val ringGapColor = LocalScreenColors.current.surface
    Box(
        Modifier
            .offset { offset }
            .size(size)
            .graphicsLayer { translationY = -lift.toPx() }
            .drawBehind {
                drawOutsideRing(
                    cornerRadius = radius,
                    gap = ShiftDimens.CursorRingGap,
                    width = ShiftDimens.CursorRingWidth,
                    color = ShiftColors.Focus,
                    gapColor = ringGapColor,
                    alpha = alpha,
                )
            },
    )
}

/** Hop curve: up by 40 % of the time, back down by the end (prototype `win` keyframes). */
private fun hopBump(t: Float): Float = when {
    t <= 0f || t >= 1f -> 0f
    t < 0.4f -> sin((t / 0.4f) * (Math.PI / 2)).toFloat()
    else -> sin(((1f - t) / 0.6f) * (Math.PI / 2)).toFloat()
}

private const val HOP_MS = 520
private val HOP_HEIGHT = 6.dp
private const val HOP_SCALE = 0.05f
