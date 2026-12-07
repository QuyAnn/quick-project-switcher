package com.projectsearch

import com.intellij.ide.impl.ProjectUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.wm.WindowManager
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean

object ProjectOpener {
    private val log = Logger.getInstance(ProjectOpener::class.java)
    private val opening = AtomicBoolean(false)

    fun open(path: String) {
        val pathObj = try {
            Path.of(path).toAbsolutePath().normalize()
        } catch (_: Throwable) {
            Path.of(path)
        }
        val normalized = pathObj.toString()

        val already = ProjectManager.getInstance().openProjects.firstOrNull { project ->
            val base = project.basePath ?: return@firstOrNull false
            try {
                Path.of(base).toAbsolutePath().normalize().toString().equals(normalized, ignoreCase = true)
            } catch (_: Throwable) {
                base.equals(normalized, ignoreCase = true)
            }
        }

        val app = ApplicationManager.getApplication()
        if (already != null) {
            app.invokeLater({
                val frame = WindowManager.getInstance().getFrame(already)
                if (frame != null) {
                    frame.toFront()
                    frame.requestFocus()
                }
            }, ModalityState.nonModal())
            return
        }

        if (!opening.compareAndSet(false, true)) {
            log.info("Open already in progress, ignoring: $normalized")
            return
        }

        // Critical: never call open/runBlocking/modal-progress on the EDT.
        // Wait until search popup modality is gone, then open on a pooled (background) thread.
        app.invokeLater({
            app.executeOnPooledThread {
                try {
                    openOnBackground(pathObj, normalized)
                } catch (t: Throwable) {
                    log.error("Failed to open project: $normalized", t)
                } finally {
                    opening.set(false)
                }
            }
        }, ModalityState.nonModal())
    }

    private fun openOnBackground(pathObj: Path, normalized: String) {
        // Public, non-deprecated API available on 2026.2 and 2026.3.
        // Safe off the EDT: this call blocks the pooled thread, never the UI thread.
        if (ProjectUtil.openOrImport(pathObj, null, true) == null) {
            log.warn("Project was not opened: $normalized")
        }
    }
}
