package com.shiftpuzzle.tv.ui.bonus

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shiftpuzzle.tv.domain.BonusConfig
import com.shiftpuzzle.tv.domain.BonusRecord
import com.shiftpuzzle.tv.domain.BonusResult
import com.shiftpuzzle.tv.domain.LevelRecord
import com.shiftpuzzle.tv.domain.PathItem
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.ui.game.BonusResultsScreen
import com.shiftpuzzle.tv.ui.levels.LevelsScreen
import com.shiftpuzzle.tv.ui.progress.ProgressScreen
import com.shiftpuzzle.tv.ui.theme.ShiftTheme
import java.time.LocalDate

private const val TV = "spec:width=960dp,height=540dp,dpi=160"

private fun solved(range: IntRange) = range.associateWith { LevelRecord(bestStars = 2, bestMoves = 30, bestTimeMillis = 60_000) }

private val beginnerDone = PlayerProgress(levels = solved(1..5))
private val beginnerAndPlayed = beginnerDone.copy(bonuses = mapOf(1 to BonusRecord(bestGoldStars = 2, bestTimeMillis = 42_000)))
private val nothingYet = PlayerProgress(levels = solved(1..4))

@Composable
private fun PathSample(progress: PlayerProgress, item: PathItem, toast: String? = null) =
    ShiftTheme { LevelsScreen(progress, item, {}, {}, {}, {}, initialToast = toast) }

@Preview(name = "Levels · bonus 1 unlocked, focused", device = TV)
@Composable private fun PathUnlocked() = PathSample(beginnerDone, PathItem.Bonus(1))

@Preview(name = "Levels · bonus 1 played ✦✦✧, focused", device = TV)
@Composable private fun PathPlayed() = PathSample(beginnerAndPlayed, PathItem.Bonus(1))

@Preview(name = "Levels · bonus 1 locked, focused, toast", device = TV)
@Composable private fun PathLocked() = PathSample(nothingYet, PathItem.Bonus(1), toast = bonusLockedToast(BonusConfig.of(1)))

@Preview(name = "Levels · level focused, bonus unlocked next to it", device = TV)
@Composable private fun PathLevelFocused() = PathSample(beginnerAndPlayed, PathItem.Level(3))

@Preview(name = "Mission not complete", device = TV)
@Composable private fun MissionNotComplete() =
    ShiftTheme { BonusFailScreen(BonusFailInfo(number = 1, tilesHome = 9, moves = 21), onTryAgain = {}, onLevels = {}) }

@Preview(name = "Bonus chapter card", device = TV)
@Composable private fun ChapterCard() = ShiftTheme { BonusChapterCard(number = 3, onDone = {}, onBack = {}) }

private fun solvedResult(stars: Int, previous: BonusRecord?, number: Int = 1, timeMillis: Long = 28_400) =
    BonusResult(
        number = number, moves = 31, timeMillis = timeMillis, limitMillis = 60_000, goldStars = stars,
        previous = previous, current = BonusRecord(stars, timeMillis), goldStarTotal = stars,
    )

@Preview(name = "Bonus solved · 3 stars, improved", device = TV)
@Composable private fun SolvedThree() =
    ShiftTheme { BonusResultsScreen(solvedResult(3, BonusRecord(2, 42_000)), {}, {}, {}) }

@Preview(name = "Bonus solved · first clear, 1 star", device = TV)
@Composable private fun SolvedFirst() =
    ShiftTheme { BonusResultsScreen(solvedResult(1, null, timeMillis = 55_000), {}, {}, {}) }

@Preview(name = "Bonus solved · bonus 5 (no Next chapter)", device = TV)
@Composable private fun SolvedLast() =
    ShiftTheme { BonusResultsScreen(solvedResult(2, BonusRecord(2, 40_000), number = 5, timeMillis = 62_000), {}, {}, {}) }

@Preview(name = "Progress · gold stars tile", device = TV)
@Composable private fun ProgressGold() =
    ShiftTheme { ProgressScreen(beginnerAndPlayed, LocalDate.of(2026, 12, 15), onBack = {}) }
