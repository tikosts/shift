package com.shiftpuzzle.tv.ui.bonus

import com.shiftpuzzle.tv.domain.BonusResult
import com.shiftpuzzle.tv.domain.BonusSpec
import com.shiftpuzzle.tv.domain.GoldRules
import com.shiftpuzzle.tv.domain.PlayerProgress
import com.shiftpuzzle.tv.domain.formatElapsed

/** The gold glyph used for bonus stars, nodes and chips. */
const val GOLD_FILLED = "✦"
const val GOLD_EMPTY = "✧"

/** "✦✦✧": [count] filled gold stars out of three. */
fun goldGlyphs(count: Int): String = GOLD_FILLED.repeat(count) + GOLD_EMPTY.repeat(3 - count)

/** "60", "37.5", "56.25": seconds with no trailing zeros. */
fun secondsText(millis: Long): String {
    val whole = millis / 1000
    val fraction = millis % 1000
    if (fraction == 0L) return whole.toString()
    return "$whole.${"%03d".format(fraction).trimEnd('0')}"
}

/** The three thresholds of a bonus, from the best rating down: "under L/2 s", "under 3L/4 s", "under L s". */
fun BonusSpec.thresholdMillis(goldStars: Int): Long = GoldRules.maxMillisFor(goldStars, limitMillis)

fun BonusSpec.thresholdText(goldStars: Int): String = "${GOLD_FILLED.repeat(goldStars)} under ${secondsText(thresholdMillis(goldStars))} s"

/** The label under a bonus node: best gold stars, "Bonus" when open and unplayed, "Locked" otherwise. */
fun bonusNodeLabel(number: Int, progress: PlayerProgress): String {
    val record = progress.bonus(number)
    return when {
        record != null -> goldGlyphs(record.bestGoldStars)
        progress.isBonusUnlocked(number) -> "Bonus"
        else -> "Locked"
    }
}

fun bonusLockedToast(spec: BonusSpec) = "Solve all ${spec.after.label} levels to unlock this gold bonus"

/** "Gold bonus 2 · after Easy": the title of the detail card and the chapter card line. */
fun bonusDetailTitle(spec: BonusSpec) = "Gold bonus ${spec.number} · after ${spec.after.label}"

/** The status line of the detail card under the path (the v1.2 spec §3.1). */
fun bonusStatusText(spec: BonusSpec, progress: PlayerProgress): String {
    val record = progress.bonus(spec.number)
    return when {
        !progress.isBonusUnlocked(spec.number) -> "Locked · solve all ${spec.after.label} levels to open it"
        record != null ->
            "${goldGlyphs(record.bestGoldStars)} · best ${formatElapsed(record.bestTimeMillis)} · " +
                "solve within ${spec.limitSeconds} s"
        else -> "Timed · solve within ${spec.limitSeconds} s · ${spec.thresholdText(3)}"
    }
}

/** The line on the chapter card before a bonus. */
fun bonusIntroLine(spec: BonusSpec) = "Solve within ${spec.limitSeconds} seconds · ${spec.thresholdText(3)}"

/** The record badges at the top of the Bonus solved screen. */
fun bonusBadges(result: BonusResult): List<String> = buildList {
    add("$GOLD_FILLED Bonus complete")
    val previous = result.previous
    when {
        previous == null -> add("First clear")
        result.improvedStars -> add("Improved ${goldGlyphs(previous.bestGoldStars)} → ${goldGlyphs(result.goldStars)}")
        result.newBestTime -> add("New best time · was ${formatElapsed(previous.bestTimeMillis)}")
        else -> add("Best stays ${formatElapsed(previous.bestTimeMillis)}")
    }
}

fun bonusResultTitle(number: Int) = "Gold bonus $number solved"

fun bonusAdvice(result: BonusResult): String =
    if (result.goldStars == 3) "Lightning fast." else "Three gold stars: solve within ${secondsText(result.limitMillis / 2)} seconds."

/** Home chip and Progress caption text for the gold-star total. */
fun goldTotalText(progress: PlayerProgress) = "$GOLD_FILLED ${progress.goldStarTotal} / 15"

/** What the Mission not complete screen reports about the ended attempt. */
data class BonusFailInfo(val number: Int, val tilesHome: Int, val moves: Int)
