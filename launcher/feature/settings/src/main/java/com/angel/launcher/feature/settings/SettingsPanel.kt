package com.angel.launcher.feature.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.angel.launcher.core.model.AnimationSpeed
import com.angel.launcher.core.model.BackgroundMode
import com.angel.launcher.core.model.IconShape
import com.angel.launcher.core.model.LauncherSettings
import com.angel.launcher.core.model.PageEffect
import com.angel.launcher.core.model.ThemeMode
import com.angel.launcher.core.ui.AccentPalette
import com.angel.launcher.core.ui.BottomPanel
import com.angel.launcher.core.ui.GradientPalette
import com.angel.launcher.core.ui.SolidPalette
import com.angel.launcher.core.ui.toShape
import kotlin.math.roundToInt

interface SettingsActions {
    fun update(transform: (LauncherSettings) -> LauncherSettings)
    fun pickImage(uri: Uri)
    fun openSystemWallpaper()
    fun requestDefaultHome()
    fun resetLayout()
    fun close()
}

/** Panel de personalización: se ve el inicio detrás, así los cambios se aprecian en vivo. */
@Composable
fun SettingsPanel(
    visible: Boolean,
    settings: LauncherSettings,
    isDefaultHome: Boolean,
    actions: SettingsActions,
) {
    var confirmReset by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) actions.pickImage(uri)
    }

    BottomPanel(
        visible = visible,
        onDismiss = actions::close,
        heightFraction = 0.62f,
        scrimAlpha = 0.04f,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Personalizar", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { actions.close() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Close, contentDescription = "Cerrar") }
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Section("Pantalla de inicio") {
                if (isDefaultHome) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Done, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "Este launcher es tu pantalla de inicio",
                            modifier = Modifier.padding(start = 10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    Button(onClick = actions::requestDefaultHome) { Text("Establecer como inicio predeterminado") }
                }
            }

            Section("Apariencia") {
                Label("Tema")
                ChipRow(ThemeMode.values().toList(), settings.themeMode, { it.label }) { mode ->
                    actions.update { it.copy(themeMode = mode) }
                }
                Label("Color de acento")
                SwatchRow(AccentPalette, settings.accentIndex) { index ->
                    actions.update { it.copy(accentIndex = index, dynamicColor = false) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchRow("Colores del sistema (Material You)", settings.dynamicColor) { on ->
                        actions.update { it.copy(dynamicColor = on) }
                    }
                }
            }

            Section("Fondo") {
                ChipRow(BackgroundMode.values().toList(), settings.backgroundMode, { it.label }) { mode ->
                    actions.update { it.copy(backgroundMode = mode) }
                }
                when (settings.backgroundMode) {
                    BackgroundMode.Wallpaper -> {
                        OutlinedButton(onClick = actions::openSystemWallpaper) { Text("Cambiar fondo de pantalla del sistema") }
                    }
                    BackgroundMode.Solid -> SwatchRow(SolidPalette, settings.solidColorIndex) { index ->
                        actions.update { it.copy(solidColorIndex = index) }
                    }
                    BackgroundMode.Gradient -> GradientRow(settings.gradientIndex) { index ->
                        actions.update { it.copy(gradientIndex = index) }
                    }
                    BackgroundMode.Image -> {
                        OutlinedButton(onClick = { imagePicker.launch("image/*") }) { Text("Elegir imagen de la galería") }
                    }
                }
                if (settings.backgroundMode == BackgroundMode.Wallpaper || settings.backgroundMode == BackgroundMode.Image) {
                    SliderRow(
                        label = "Oscurecer fondo",
                        value = settings.backgroundDim,
                        range = 0f..0.8f,
                        valueText = "${(settings.backgroundDim * 100).roundToInt()}%",
                    ) { v -> actions.update { it.copy(backgroundDim = v) } }
                }
            }

            Section("Iconos") {
                Label("Forma")
                ShapeRow(settings.iconShape) { shape -> actions.update { it.copy(iconShape = shape) } }
                SliderRow(
                    label = "Tamaño",
                    value = settings.iconScale,
                    range = 0.7f..1.3f,
                    valueText = "${(settings.iconScale * 100).roundToInt()}%",
                ) { v -> actions.update { it.copy(iconScale = v) } }
                SwitchRow("Mostrar nombres", settings.showLabels) { on ->
                    actions.update { it.copy(showLabels = on) }
                }
            }

            Section("Cuadrícula") {
                Label("Columnas")
                NumberChips(settings.columns, 3..6) { v -> actions.update { it.copy(columns = v) } }
                Label("Filas")
                NumberChips(settings.rows, 4..8) { v -> actions.update { it.copy(rows = v) } }
                Label("Apps en el dock")
                NumberChips(settings.dockSlots, 3..6) { v -> actions.update { it.copy(dockSlots = v) } }
            }

            Section("Animaciones") {
                Label("Velocidad")
                ChipRow(AnimationSpeed.values().toList(), settings.animationSpeed, { it.label }) { speed ->
                    actions.update { it.copy(animationSpeed = speed) }
                }
                Label("Efecto al cambiar de página")
                ChipRow(PageEffect.values().toList(), settings.pageEffect, { it.label }) { effect ->
                    actions.update { it.copy(pageEffect = effect) }
                }
            }

            Section("Cajón de apps") {
                Label("Columnas")
                NumberChips(settings.drawerColumns, 3..6) { v -> actions.update { it.copy(drawerColumns = v) } }
                SliderRow(
                    label = "Opacidad del fondo",
                    value = settings.drawerOpacity,
                    range = 0.4f..1f,
                    valueText = "${(settings.drawerOpacity * 100).roundToInt()}%",
                ) { v -> actions.update { it.copy(drawerOpacity = v) } }
            }

            Section("Diseño") {
                OutlinedButton(onClick = { confirmReset = true }) { Text("Restablecer pantalla de inicio") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Restablecer pantalla de inicio") },
            text = { Text("Se vuelve a colocar el dock y la primera página con apps comunes. Se quitan carpetas y widgets actuales; tus ajustes de personalización se conservan.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    actions.resetLayout()
                }) { Text("Restablecer") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun NumberChips(value: Int, range: IntRange, onChange: (Int) -> Unit) {
    ChipRow(range.toList(), value, { it.toString() }, onChange)
}

@Composable
private fun SwatchRow(colors: List<Color>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        colors.forEachIndexed { index, color ->
            val isSelected = index == selected
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(index) },
            )
        }
    }
}

@Composable
private fun GradientRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GradientPalette.forEachIndexed { index, (from, to) ->
            val isSelected = index == selected
            Box(
                Modifier
                    .size(width = 56.dp, height = 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(from, to), start = Offset.Zero, end = Offset.Infinite))
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(index) },
            )
        }
    }
}

@Composable
private fun ShapeRow(selected: IconShape, onSelect: (IconShape) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconShape.values().forEach { shape ->
            val isSelected = shape == selected
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(shape.toShape())
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onSelect(shape) },
                )
                Text(
                    shape.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
