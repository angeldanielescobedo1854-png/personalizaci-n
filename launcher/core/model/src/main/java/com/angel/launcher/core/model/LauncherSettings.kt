package com.angel.launcher.core.model

enum class IconShape(val label: String) {
    Circle("Círculo"),
    Squircle("Squircle"),
    RoundedSquare("Redondeado"),
    Square("Cuadrado"),
    Teardrop("Gota"),
}

enum class ThemeMode(val label: String) {
    System("Sistema"),
    Light("Claro"),
    Dark("Oscuro"),
}

enum class BackgroundMode(val label: String) {
    Wallpaper("Fondo del sistema"),
    Solid("Color"),
    Gradient("Degradado"),
    Image("Imagen"),
}

enum class PageEffect(val label: String) {
    None("Ninguno"),
    Zoom("Zoom"),
    Cube("Cubo"),
    Fade("Desvanecer"),
}

enum class AnimationSpeed(val label: String) {
    Smooth("Suave"),
    Fast("Rápida"),
    Off("Sin animaciones"),
}

/** Toda la configuración personalizable del launcher. */
data class LauncherSettings(
    val columns: Int = 4,
    val rows: Int = 6,
    val dockSlots: Int = 4,
    val iconScale: Float = 1f,
    val showLabels: Boolean = true,
    val iconShape: IconShape = IconShape.Squircle,
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val accentIndex: Int = 0,
    val backgroundMode: BackgroundMode = BackgroundMode.Wallpaper,
    val solidColorIndex: Int = 0,
    val gradientIndex: Int = 0,
    val backgroundImageStamp: Long = 0L,
    val backgroundDim: Float = 0.25f,
    val pageEffect: PageEffect = PageEffect.Zoom,
    val animationSpeed: AnimationSpeed = AnimationSpeed.Smooth,
    val drawerColumns: Int = 4,
    val drawerOpacity: Float = 0.94f,
    val homePromptDismissed: Boolean = false,
)
