package com.shiftpuzzle.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.shiftpuzzle.tv.ui.theme.ShiftColors
import com.shiftpuzzle.tv.ui.theme.ShiftType

/** The remote hints along the bottom of a screen, e.g. `"◀ ▲ ▼ ▶" to "Move"`. */
@Composable
fun HintRow(hints: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        hints.forEach { (key, action) ->
            Text("$key $action", style = ShiftType.BodySmall.copy(color = ShiftColors.OnBackgroundMuted))
        }
    }
}
