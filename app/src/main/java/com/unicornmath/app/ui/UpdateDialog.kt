package com.unicornmath.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.unicornmath.app.UpdateUi
import com.unicornmath.app.update.Release
import com.unicornmath.app.ui.theme.Magic

/** The magical "new update" dialog with download progress and install-permission help. */
@Composable
fun UpdateDialog(
    ui: UpdateUi,
    onUpdate: (Release) -> Unit,
    onLater: () -> Unit,
    onOpenSettings: () -> Unit,
    inline: Boolean = false,
) {
    if (ui == UpdateUi.None) return
    val content = @Composable {
        MagicCard(Modifier.padding(20.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (ui) {
                    UpdateUi.Checking -> {
                        Title("בודקים אם יש עדכון... 🔍")
                        LinearProgressIndicator(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)), color = Magic.HotPink, trackColor = Magic.Lavender.copy(alpha = 0.3f))
                    }
                    UpdateUi.UpToDate -> {
                        Title("יש לך כבר את הגרסה הכי חדשה! ✨")
                        MagicButton("מעולה", color = Magic.Purple, onClick = onLater)
                    }
                    UpdateUi.Failed -> {
                        Title("לא הצלחנו להוריד את העדכון 😕")
                        Body("כדאי לבדוק שיש אינטרנט ולנסות שוב אחר כך.")
                        MagicButton("סגור", color = Magic.Purple, onClick = onLater)
                    }
                    is UpdateUi.Available -> {
                        Title("יש עדכון קסום חדש! 🦄")
                        Body("גרסה ${ui.release.build} מחכה לך עם עוד קסמים.")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MagicButton("עדכן עכשיו", Modifier.weight(1f), color = Magic.HotPink) { onUpdate(ui.release) }
                            MagicButton("אחר כך", Modifier.weight(1f), color = Magic.Lavender, onClick = onLater)
                        }
                    }
                    is UpdateUi.Downloading -> {
                        Title("מורידים את הקסם... ✨")
                        LinearProgressIndicator(
                            progress = { ui.progress },
                            modifier = Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(50)),
                            color = Magic.HotPink, trackColor = Magic.Lavender.copy(alpha = 0.3f),
                            drawStopIndicator = {},
                        )
                        Body("${(ui.progress * 100).toInt()}%")
                    }
                    is UpdateUi.NeedPermission -> {
                        Title("צריך אישור קטן 🔑")
                        Body(
                            "כדי להתקין את העדכון, הטלפון צריך לאשר ל\"קסם החשבון\" להתקין אפליקציות.\n\n" +
                                "1. לוחצים על \"פתח הגדרות\"\n2. מדליקים את \"אפשר ממקור זה\"\n3. חוזרים לכאן — ההתקנה תמשיך לבד",
                        )
                        MagicButton("פתח הגדרות", color = Magic.HotPink, onClick = onOpenSettings)
                        MagicButton("אחר כך", color = Magic.Lavender, height = 52.dp, fontSize = 18, onClick = onLater)
                    }
                    UpdateUi.None -> Unit
                }
            }
        }
    }
    if (inline) {
        Box(Modifier.fillMaxSize().background(Color(0x884B2A7B)), contentAlignment = Alignment.Center) { content() }
    } else {
        Dialog(onDismissRequest = { if (ui !is UpdateUi.Downloading) onLater() }, properties = DialogProperties(usePlatformDefaultWidth = false)) { content() }
    }
}

@Composable
private fun Title(s: String) = Text(s, style = MaterialTheme.typography.headlineSmall, color = Magic.Ink, textAlign = TextAlign.Center)

@Composable
private fun Body(s: String) = Text(s, style = MaterialTheme.typography.bodyLarge, color = Magic.InkSoft, textAlign = TextAlign.Center)

