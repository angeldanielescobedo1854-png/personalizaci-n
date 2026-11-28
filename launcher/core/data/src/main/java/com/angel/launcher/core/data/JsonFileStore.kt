package com.angel.launcher.core.data

import java.io.File

/** Lectura/escritura atómica de un archivo de texto (se escribe a un temporal y se renombra). */
class JsonFileStore(private val file: File) {
    private val lock = Any()

    fun read(): String? = synchronized(lock) {
        if (file.exists()) runCatching { file.readText() }.getOrNull() else null
    }

    fun write(text: String) {
        synchronized(lock) {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                file.writeText(text)
                tmp.delete()
            }
        }
    }
}
