package com.angel.launcher.core.model

import android.graphics.Bitmap
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** Una app instalada que se puede abrir (una actividad de lanzamiento). */
data class AppInfo(
    val key: String,
    val packageName: String,
    val className: String,
    val label: String,
    val userSerial: Long,
    val isWorkProfile: Boolean = false,
)

object AppKeys {
    fun make(serial: Long, pkg: String, cls: String): String = "$serial:$pkg/$cls"
    fun packageOf(key: String): String = key.substringAfter(':').substringBefore('/')
}

/** Fuente de iconos ya renderizados (la implementa el repositorio de apps). */
interface AppIconSource {
    fun cached(key: String): Bitmap?
    suspend fun load(key: String): Bitmap?
}

/** Elementos que se pueden colocar en la pantalla de inicio. */
sealed interface HomeItem {
    val id: String
}

data class AppItem(override val id: String, val appKey: String) : HomeItem

data class FolderItem(
    override val id: String,
    val name: String,
    val colorIndex: Int,
    val appKeys: List<String>,
) : HomeItem

data class WidgetItem(
    override val id: String,
    val appWidgetId: Int,
    val provider: String,
    val spanX: Int,
    val spanY: Int,
) : HomeItem

data class Cell(val item: HomeItem, val x: Int, val y: Int)

data class HomePage(val id: String, val cells: List<Cell> = emptyList())

/** [dock] tiene siempre tantas posiciones como ranuras; `null` = ranura vacía. */
data class HomeLayout(val pages: List<HomePage>, val dock: List<HomeItem?>)
