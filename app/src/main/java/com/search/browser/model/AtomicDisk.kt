package com.search.browser.model

import java.io.File
import java.util.concurrent.Executors

/**
 * Single-threaded serialized disk writer with atomic temp-file swap.
 * Eliminates raw Thread creation churn, race conditions on .tmp files,
 * and UI-thread disk stalls across all local JSON stores.
 */
object AtomicDisk {
    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "search-disk-io").apply { isDaemon = true }
    }

    fun writeAsync(file: File, content: String) {
        io.execute { writeSync(file, content) }
    }

    fun writeSync(file: File, content: String) {
        try {
            val parent = file.parentFile
            if (parent != null && !parent.exists()) parent.mkdirs()
            val tmp = File(parent, "${file.name}.tmp")
            tmp.writeText(content)
            if (!tmp.renameTo(file)) {
                file.writeText(content)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun sweepTempFiles(dir: File) {
        io.execute {
            try {
                dir.listFiles()?.forEach { f ->
                    if (f.name.endsWith(".tmp")) f.delete()
                }
            } catch (_: Exception) {
            }
        }
    }
}
