package com.angel.launcher.core.data

import com.angel.launcher.core.model.AnimationSpeed
import com.angel.launcher.core.model.BackgroundMode
import com.angel.launcher.core.model.IconShape
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.model.PageEffect
import com.angel.launcher.core.model.ThemeMode
import org.json.JSONObject

object SettingsJson {

    fun encode(s: LauncherSettings): String = JSONObject()
        .put("columns", s.columns)
        .put("rows", s.rows)
        .put("dockSlots", s.dockSlots)
        .put("iconScale", s.iconScale.toDouble())
        .put("showLabels", s.showLabels)
        .put("iconShape", s.iconShape.name)
        .put("themeMode", s.themeMode.name)
        .put("dynamicColor", s.dynamicColor)
        .put("accentIndex", s.accentIndex)
        .put("backgroundMode", s.backgroundMode.name)
        .put("solidColorIndex", s.solidColorIndex)
        .put("gradientIndex", s.gradientIndex)
        .put("backgroundImageStamp", s.backgroundImageStamp)
        .put("backgroundDim", s.backgroundDim.toDouble())
        .put("pageEffect", s.pageEffect.name)
        .put("animationSpeed", s.animationSpeed.name)
        .put("drawerColumns", s.drawerColumns)
        .put("drawerOpacity", s.drawerOpacity.toDouble())
        .put("homePromptDismissed", s.homePromptDismissed)
        .toString()

    fun decode(text: String): LauncherSettings? = runCatching {
        val o = JSONObject(text)
        val d = LauncherSettings()
        LauncherSettings(
            columns = o.optInt("columns", d.columns).coerceIn(3, 6),
            rows = o.optInt("rows", d.rows).coerceIn(4, 8),
            dockSlots = o.optInt("dockSlots", d.dockSlots).coerceIn(3, 6),
            iconScale = o.optDouble("iconScale", d.iconScale.toDouble()).toFloat().coerceIn(0.6f, 1.4f),
            showLabels = o.optBoolean("showLabels", d.showLabels),
            iconShape = enumOr(o, "iconShape", d.iconShape),
            themeMode = enumOr(o, "themeMode", d.themeMode),
            dynamicColor = o.optBoolean("dynamicColor", d.dynamicColor),
            accentIndex = o.optInt("accentIndex", d.accentIndex),
            backgroundMode = enumOr(o, "backgroundMode", d.backgroundMode),
            solidColorIndex = o.optInt("solidColorIndex", d.solidColorIndex),
            gradientIndex = o.optInt("gradientIndex", d.gradientIndex),
            backgroundImageStamp = o.optLong("backgroundImageStamp", d.backgroundImageStamp),
            backgroundDim = o.optDouble("backgroundDim", d.backgroundDim.toDouble()).toFloat().coerceIn(0f, 0.8f),
            pageEffect = enumOr(o, "pageEffect", d.pageEffect),
            animationSpeed = enumOr(o, "animationSpeed", d.animationSpeed),
            drawerColumns = o.optInt("drawerColumns", d.drawerColumns).coerceIn(3, 6),
            drawerOpacity = o.optDouble("drawerOpacity", d.drawerOpacity.toDouble()).toFloat().coerceIn(0.4f, 1f),
            homePromptDismissed = o.optBoolean("homePromptDismissed", d.homePromptDismissed),
        )
    }.getOrNull()

    private inline fun <reified T : Enum<T>> enumOr(o: JSONObject, name: String, default: T): T =
        runCatching { enumValueOf<T>(o.optString(name, default.name)) }.getOrDefault(default)
}
