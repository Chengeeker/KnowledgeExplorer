package com.game.knowledge

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

private const val PRIVACY_POLICY_REVISION = 1

@Composable
internal fun PrivacyNotice(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("knowledge_privacy", Context.MODE_PRIVATE)
    }
    var acknowledged by remember(preferences) {
        mutableStateOf(preferences.getInt("acknowledged_revision", 0) >= PRIVACY_POLICY_REVISION)
    }
    var showPolicy by rememberSaveable { mutableStateOf(false) }

    if (acknowledged) {
        content()
        return
    }
    val settings = remember(context) {
        context.getSharedPreferences("knowledge_game", Context.MODE_PRIVATE)
    }
    val pulse: () -> Unit = {
        if (settings.getBoolean("haptics", true)) {
            val vibrator = if (Build.VERSION.SDK_INT >= 31)
                context.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
            else @Suppress("DEPRECATION")
                (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
            runCatching {
                if (vibrator?.hasVibrator() == true) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(14, 75))
                    } else @Suppress("DEPRECATION") {
                        vibrator.vibrate(14)
                    }
                }
            }
        }
    }
    PaintedBackground {
        if (showPolicy) {
            dev.chengeeker.appinfo.AppDocument(true, pulse) { showPolicy = false }
        } else {
            KnowledgeDialog(onDismissRequest = { (context as? Activity)?.finish() }) {
                StoryCard(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), PaleMint) {
                    PinyinText(
                        "🔒 隐私提示",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = Ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PinyinText(
                        "万象探险家支持离线探索与学习。答题进度、收藏、复习记录和游戏存档仅保存在本机。仅当你主动点击「检查更新」时才会连接 GitHub，或在粤语乐园启用在线音色时发送朗读文本。" +
                            "\n\n未满 14 周岁的用户，请由监护人陪同阅读并确认。",
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                        color = Ink
                    )
                    LargeAction("开始使用", {
                        pulse()
                        preferences.edit().putInt("acknowledged_revision", PRIVACY_POLICY_REVISION).apply()
                        acknowledged = true
                    }, Modifier.fillMaxWidth(), Sea)
                    KidPill("查看隐私政策", {
                        pulse()
                        showPolicy = true
                    }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
