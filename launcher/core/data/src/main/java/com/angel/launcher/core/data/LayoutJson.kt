package com.angel.launcher.core.data

import com.angel.launcher.core.model.AppItem
import com.angel.launcher.core.model.Cell
import com.angel.launcher.core.model.FolderItem
import com.angel.launcher.core.model.HomeItem
import com.angel.launcher.core.model.HomeLayout
import com.angel.launcher.core.model.HomePage
import com.angel.launcher.core.model.WidgetItem
import com.angel.launcher.core.model.newId
import org.json.JSONArray
import org.json.JSONObject

object LayoutJson {

    fun encode(layout: HomeLayout): String {
        val pages = JSONArray()
        layout.pages.forEach { page ->
            val cells = JSONArray()
            page.cells.forEach { c ->
                cells.put(JSONObject().put("x", c.x).put("y", c.y).put("item", itemToJson(c.item)))
            }
            pages.put(JSONObject().put("id", page.id).put("cells", cells))
        }
        val dock = JSONArray()
        layout.dock.forEach { item -> dock.put(if (item == null) JSONObject.NULL else itemToJson(item)) }
        return JSONObject().put("v", 1).put("pages", pages).put("dock", dock).toString()
    }

    fun decode(text: String): HomeLayout? = runCatching {
        val root = JSONObject(text)
        val pagesJson = root.getJSONArray("pages")
        val pages = (0 until pagesJson.length()).map { i ->
            val pj = pagesJson.getJSONObject(i)
            val cj = pj.getJSONArray("cells")
            val cells = (0 until cj.length()).mapNotNull { j ->
                val o = cj.getJSONObject(j)
                itemFromJson(o.getJSONObject("item"))?.let { Cell(it, o.getInt("x"), o.getInt("y")) }
            }
            HomePage(pj.getString("id"), cells)
        }
        val dockJson = root.getJSONArray("dock")
        val dock = (0 until dockJson.length()).map { k ->
            if (dockJson.isNull(k)) null else itemFromJson(dockJson.getJSONObject(k))
        }
        HomeLayout(pages.ifEmpty { listOf(HomePage(newId())) }, dock)
    }.getOrNull()

    private fun itemToJson(item: HomeItem): JSONObject = when (item) {
        is AppItem -> JSONObject().put("t", "app").put("id", item.id).put("key", item.appKey)
        is FolderItem -> JSONObject()
            .put("t", "folder").put("id", item.id).put("name", item.name).put("color", item.colorIndex)
            .put("apps", JSONArray(item.appKeys))
        is WidgetItem -> JSONObject()
            .put("t", "widget").put("id", item.id).put("wid", item.appWidgetId)
            .put("provider", item.provider).put("sx", item.spanX).put("sy", item.spanY)
    }

    private fun itemFromJson(o: JSONObject): HomeItem? = when (o.optString("t")) {
        "app" -> AppItem(o.getString("id"), o.getString("key"))
        "folder" -> {
            val arr = o.getJSONArray("apps")
            FolderItem(
                id = o.getString("id"),
                name = o.optString("name", "Carpeta"),
                colorIndex = o.optInt("color", 0),
                appKeys = (0 until arr.length()).map { arr.getString(it) },
            )
        }
        "widget" -> WidgetItem(
            id = o.getString("id"),
            appWidgetId = o.getInt("wid"),
            provider = o.optString("provider"),
            spanX = o.optInt("sx", 1),
            spanY = o.optInt("sy", 1),
        )
        else -> null
    }
}
