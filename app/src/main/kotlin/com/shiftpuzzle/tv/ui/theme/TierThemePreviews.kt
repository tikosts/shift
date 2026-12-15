package com.shiftpuzzle.tv.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.domain.LevelCatalog
import com.shiftpuzzle.tv.model.Tier
import com.shiftpuzzle.tv.ui.board.ShiftBoard
import com.shiftpuzzle.tv.ui.chapter.ChapterCard
import com.shiftpuzzle.tv.ui.components.DifficultyPips
import com.shiftpuzzle.tv.ui.components.PillButton
import com.shiftpuzzle.tv.ui.components.PipStyle
import com.shiftpuzzle.tv.ui.components.ShiftIcon

private const val TV = "spec:width=960dp,height=540dp,dpi=160"

/** A gameplay-like screen in the theme of [level]: top bar with pips, a card, the board, action buttons. */
@Composable
private fun ThemedGameplaySample(level: Int) {
    val tier = Tier.of(level)
    ShiftTheme {
        TierScreen(level) {
            val colors = LocalScreenColors.current
            Column(
                Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 30.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Level $level", style = ShiftType.HeadingSmall)
                    Text(tier.label, style = ShiftType.Caption.copy(color = ShiftColors.OnColor), modifier = Modifier.padding(4.dp))
                    DifficultyPips(tier, PipStyle.TopBar)
                }
                Row(
                    Modifier.weight(1f).fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Text("Star pace", style = ShiftType.CaptionSmall.copy(color = ShiftColors.OnBackgroundMuted))
                    ShiftBoard(
                        board = LevelCatalog.level(level)!!.board,
                        tint = colors.accent,
                        outline = if (tier == Tier.Expert) colors.accent else null,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        PillButton("Undo", {}, icon = ShiftIcon.Undo)
                        PillButton("Restart", {}, icon = ShiftIcon.Restart)
                        PillButton("Pause", {}, icon = ShiftIcon.Pause)
                    }
                }
            }
        }
    }
}

@Preview(name = "Theme 1 · Beginner · level 3", device = TV) @Composable private fun GameplayLevel3() = ThemedGameplaySample(3)
@Preview(name = "Theme 2 · Easy · level 8", device = TV) @Composable private fun GameplayLevel8() = ThemedGameplaySample(8)
@Preview(name = "Theme 3 · Normal · level 15", device = TV) @Composable private fun GameplayLevel15() = ThemedGameplaySample(15)
@Preview(name = "Theme 4 · Advanced · level 28", device = TV) @Composable private fun GameplayLevel28() = ThemedGameplaySample(28)
@Preview(name = "Theme 5 · Expert · level 44", device = TV) @Composable private fun GameplayLevel44() = ThemedGameplaySample(44)

@Preview(name = "Chapter card · level 6 (new chapter)", device = TV)
@Composable
private fun ChapterLevel6() = ShiftTheme { ChapterCard(level = 6, onDone = {}, onBack = {}) }

@Preview(name = "Chapter card · level 11 (new chapter)", device = TV)
@Composable
private fun ChapterLevel11() = ShiftTheme { ChapterCard(level = 11, onDone = {}, onBack = {}) }

@Preview(name = "Chapter card · level 7 (not new)", device = TV)
@Composable
private fun ChapterLevel7() = ShiftTheme { ChapterCard(level = 7, onDone = {}, onBack = {}) }
