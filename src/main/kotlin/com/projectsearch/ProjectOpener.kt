package com.projectsearch

import com.intellij.ide.RecentProjectsManager
import com.intellij.ide.RecentProjectsManagerBase
import com.intellij.ide.impl.OpenProjectTask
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

        // Critical: never call openProjectSync / runBlocking / modal-progress on the EDT.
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
        val base = RecentProjectsManager.getInstance() as? RecentProjectsManagerBase
        if (base != null) {
            // Permitted off-EDT. On EDT this freezes IU-263 via runBlockingCancellable.
            base.openProjectSync(pathObj)
            return
        }

        ApplicationManager.getApplication().invokeLater({
            try {
                @Suppress("DEPRECATION")
                val task = OpenProjectTask.build().withForceOpenInNewFrame(true)
                ProjectUtil.openOrImport(pathObj, task)
            } catch (t: Throwable) {
                try {
                    ProjectUtil.openOrImport(normalized, null, false)
                } catch (t2: Throwable) {
                    log.error("ProjectUtil open failed: $normalized", t2)
                }
            }
        }, ModalityState.nonModal())
    }
}
