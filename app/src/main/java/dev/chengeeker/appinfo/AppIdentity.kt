package dev.chengeeker.appinfo

import android.content.Context
import com.game.knowledge.BuildConfig

internal const val appName = "万象探险家"
internal val appVersion: String = BuildConfig.VERSION_NAME
internal val buildNumber: Long = BuildConfig.VERSION_CODE.toLong()
internal val releaseFeed = ReleaseFeed("KnowledgeExplorer")

internal fun Context.privacyText(): String = assets.open("app_info/privacy.txt")
    .bufferedReader().use { it.readText().replace("\r\n", "\n").trim() }
