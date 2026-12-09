package com.holowindow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holowindow.app.MainActivity
import com.holowindow.app.data.AppSettings
import com.holowindow.app.data.Themes
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    act: MainActivity,
    settings: AppSettings,
    cameraAllowed: Boolean,
    onDismiss: () -> Unit,
    onRecalibrate: () -> Unit,
    onTutorial: () -> Unit,
    onEnableCamera: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xF20E1020),
        scrimColor = Color(0x55000000),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
        ) {
            Text("הגדרות מהירות", color = HoloColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))

            SliderRow("עוצמת אפקט", settings.effectStrength, 0.3f..2f, String.format(Locale.US, "x%.1f", settings.effectStrength),
                onChange = { v -> act.updateSettings(false) { it.copy(effectStrength = v) } }, onDone = { act.persist() })
            SliderRow("עומק סצנה", settings.sceneDepth, 0.5f..2f, String.format(Locale.US, "x%.1f", settings.sceneDepth),
                onChange = { v -> act.updateSettings(false) { it.copy(sceneDepth = v) } }, onDone = { act.persist() })
            SliderRow("החלקת תנועה", settings.smoothing, 0f..1f, "${(settings.smoothing * 100).toInt()}%",
                onChange = { v -> act.updateSettings(false) { it.copy(smoothing = v) } }, onDone = { act.persist() })

            ChoiceRow("איכות גרפיקה", listOf("גבוהה", "בינונית", "נמוכה"), settings.quality) { v -> act.updateSettings { it.copy(quality = v) } }
            ChoiceRow("עין צופה", listOf("שתי העיניים", "עין ימין", "עין שמאל"), settings.viewEye) { v -> act.updateSettings { it.copy(viewEye = v) } }
            Text("לאשליה החזקה ביותר: עצמו עין אחת ובחרו אותה כאן.", color = HoloColors.TextDim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))

            SwitchRow("פרלקסה עדינה מהג'ירוסקופ", settings.gyroParallax) { v -> act.updateSettings { it.copy(gyroParallax = v) } }
            SwitchRow("מצב דיבאג (מצלמה, מיקום עין, FPS)", settings.debug) { v -> act.updateSettings { it.copy(debug = v) } }
            SwitchRow("היפוך כיוון אופקי (אם התמונה זזה הפוך)", settings.invertX) { v -> act.updateSettings { it.copy(invertX = v) } }

            Spacer(Modifier.height(14.dp))
            Text("ערכת צבעים", color = HoloColors.Text, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Themes.all.forEachIndexed { i, th ->
                    val selected = settings.theme == i
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { act.updateSettings { it.copy(theme = i) } },
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.3f), CircleShape)
                                .padding(4.dp)
                                .background(Brush.linearGradient(listOf(Color(th.argb(th.primary)), Color(th.argb(th.secondary)))), CircleShape),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(th.name, color = if (selected) Color.White else HoloColors.TextDim, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            if (!cameraAllowed) {
                GlowButton("הפעל מעקב ראש עם המצלמה", Modifier.fillMaxWidth()) { onEnableCamera() }
                Spacer(Modifier.height(10.dp))
            }
            Row(Modifier.fillMaxWidth()) {
                GhostButton("כיול מחדש", Modifier.weight(1f)) { onRecalibrate() }
                Spacer(Modifier.width(10.dp))
                GhostButton("מרכוז", Modifier.weight(1f)) { act.pose.requestRecenter() }
                Spacer(Modifier.width(10.dp))
                GhostButton("מדריך", Modifier.weight(1f)) { onTutorial() }
            }
            Spacer(Modifier.height(16.dp))
            val version = try {
                act.packageManager.getPackageInfo(act.packageName, 0).versionName
            } catch (_: Exception) { "" }
            Text("HoloWindow $version", color = HoloColors.TextDim, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun SliderRow(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String,
    onChange: (Float) -> Unit, onDone: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = HoloColors.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(valueText, color = HoloColors.Cyan, fontSize = 15.sp)
        }
        Slider(
            value = value, onValueChange = onChange, valueRange = range, onValueChangeFinished = onDone,
            colors = SliderDefaults.colors(thumbColor = HoloColors.Cyan, activeTrackColor = HoloColors.Cyan),
        )
    }
}

@Composable
private fun ChoiceRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, color = HoloColors.Text, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, name ->
                val on = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .border(1.dp, if (on) HoloColors.Cyan else Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .background(if (on) HoloColors.Cyan.copy(alpha = 0.18f) else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { onSelect(i) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name, color = if (on) Color.White else HoloColors.TextDim, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = HoloColors.Text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = HoloColors.Cyan, checkedThumbColor = Color.White),
        )
    }
}
