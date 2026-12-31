package com.atelier.cards.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atelier.cards.TableState
import com.atelier.cards.domain.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: TableState,
    onDismiss: () -> Unit,
    onColor: (DeckColor) -> Unit,
    onAssign: (Quadrant, Suit) -> Unit,
    onSpreadEnabled: (Boolean) -> Unit,
    onRehearsal: (Boolean) -> Unit,
) {
    var mappingOpen by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)
            .padding(bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("演出准备", fontSize = 24.sp, fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("返回牌桌") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DeckColor.entries.forEach { color ->
                    val selected = state.color == color
                    Surface(selected = selected, onClick = { onColor(color) },
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f),
                        color = if (selected) Gold.copy(alpha = .14f) else Felt,
                        border = BorderStroke(1.dp, Gold.copy(alpha = if (selected) .95f else .2f))) {
                        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Image(TuckPrint[color], null, Modifier.size(42.dp, 46.dp))
                            Text(if (color == DeckColor.RED) "酒红" else "海军蓝",
                                color = if (selected) Gold else Ivory, fontSize = 15.sp)
                        }
                    }
                }
            }
            SettingToggle("双击空白处展牌", state.spreadEnabled, onSpreadEnabled,
                "关闭后，观众只能拖牌和翻牌。开盒后本轮无法再调整。")
            HorizontalDivider(color = Gold.copy(alpha = .18f))
            SettingToggle("练习辅助", state.rehearsal, onRehearsal,
                "取牌前显示象限和点数。每 ${SecretClock.STEP_MILLIS / 1000.0} 秒切换一次，正式表演请关闭。")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("花色位置", Modifier.weight(1f), color = Ivory)
                TextButton(onClick = { mappingOpen = !mappingOpen }) {
                    Text(if (mappingOpen) "收起" else "调整花色")
                }
            }
            if (mappingOpen) {
                HelpText("按牌桌中心划分四象限，点选花色即可交换。")
                Quadrant.entries.forEach { quadrant ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(quadrant.chinese, Modifier.width(40.dp), fontSize = 13.sp)
                        Suit.entries.forEach { suit ->
                            val selected = state.mapping[quadrant] == suit
                            Surface(selected = selected, onClick = { onAssign(quadrant, suit) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) Ivory else Felt,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                                    contentDescription = quadrant.chinese + suit.chinese
                                }) {
                                Box(contentAlignment = Alignment.Center) {
                                    val red = suit == Suit.HEARTS || suit == Suit.DIAMONDS
                                    Text(suit.symbol, fontSize = 22.sp, color = when {
                                        selected -> if (red) InkRed else Felt
                                        red -> Color(0xFFF19C99)
                                        else -> Ivory
                                    })
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = Gold.copy(alpha = .18f))
            HelpText("牌组和花色保存在本机。展牌与练习选项仅本次有效。")
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("完成") }
        }
    }
}

@Composable
private fun HelpText(text: String) {
    Text(text, color = Ivory.copy(alpha = .72f), fontSize = 12.sp, lineHeight = 19.sp)
}

@Composable
private fun SettingToggle(name: String, enabled: Boolean, onChange: (Boolean) -> Unit, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, color = Ivory)
            HelpText(detail)
        }
        Switch(checked = enabled, onCheckedChange = onChange,
            modifier = Modifier.semantics { contentDescription = name },
            colors = SwitchDefaults.colors(uncheckedThumbColor = Gold, uncheckedTrackColor = Felt,
                uncheckedBorderColor = Gold.copy(alpha = .55f)))
    }
}
