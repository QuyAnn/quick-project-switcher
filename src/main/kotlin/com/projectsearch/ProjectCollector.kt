package com.projectsearch

import com.intellij.ide.RecentProjectsManager
import com.intellij.ide.RecentProjectsManagerBase
import com.intellij.openapi.diagnostic.Logger
import java.nio.file.Files
import java.nio.file.Path

object ProjectCollector {
    private val log = Logger.getInstance(ProjectCollector::class.java)

    fun collect(): List<ProjectEntry> {
        val manager = RecentProjectsManager.getInstance()
        val base = manager as? RecentProjectsManagerBase
        val entries = linkedMapOf<String, ProjectEntry>()

        try {
            val groups = base?.groups
            if (groups != null) {
                for (group in groups) {
                    val gName = try {
                        group.name
                    } catch (_: Throwable) {
                        null
                    }
                    val projects: Collection<String> = try {
                        @Suppress("UNCHECKED_CAST")
                        (group.projects as? Collection<String>) ?: emptyList()
                    } catch (_: Throwable) {
                        emptyList()
                    }
                    for (p in projects) {
                        val path = normalize(p) ?: continue
                        if (entries.containsKey(path)) continue
                        entries[path] = ProjectEntry(
                            name = displayName(base, path),
                            path = path,
                            groupName = gName,
                            gitBranch = readGitBranch(path),
                            isFavorite = true,
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            log.debug("Could not read project groups", t)
        }

        val recentPaths: List<String> = try {
            if (base != null) {
                val method = base.javaClass.methods.firstOrNull {
                    it.name == "getRecentPaths" && it.parameterCount == 0
                }
                if (method != null) {
                    @Suppress("UNCHECKED_CAST")
                    (method.invoke(base) as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }
        } catch (_: Throwable) {
            emptyList()
        }

        val extraPaths = mutableListOf<String>()
        if (recentPaths.isEmpty() && base != null) {
            for (fn in listOf("myRecentPaths", "recentPaths")) {
                try {
                    val f = findField(base.javaClass, fn) ?: continue
                    f.isAccessible = true
                    when (val v = f.get(base)) {
                        is List<*> -> v.filterIsInstance<String>().forEach { extraPaths.add(it) }
                        is Collection<*> -> v.filterIsInstance<String>().forEach { extraPaths.add(it) }
                    }
                } catch (_: Throwable) {
                }
            }
        }

        for (p in recentPaths + extraPaths) {
            val path = normalize(p) ?: continue
            if (entries.containsKey(path)) continue
            entries[path] = ProjectEntry(
                name = displayName(base, path),
                path = path,
                gitBranch = readGitBranch(path),
                isFavorite = false,
            )
        }

        return entries.values.toList()
    }

    private fun displayName(base: RecentProjectsManagerBase?, path: String): String {
        if (base != null) {
            try {
                val m = base.javaClass.methods.firstOrNull {
                    (it.name == "getProjectName" || it.name == "getDisplayName") && it.parameterCount == 1
                }
                if (m != null) {
                    val n = m.invoke(base, path) as? String
                    if (!n.isNullOrBlank()) return n
                }
            } catch (_: Throwable) {
            }
        }
        return Path.of(path).fileName?.toString() ?: path
    }

    private fun normalize(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return try {
            Path.of(path).toAbsolutePath().normalize().toString()
        } catch (_: Throwable) {
            path
        }
    }

    fun readGitBranch(projectPath: String): String? {
        return try {
            val head = Path.of(projectPath, ".git", "HEAD")
            if (!Files.isRegularFile(head)) {
                val gitFile = Path.of(projectPath, ".git")
                if (Files.isRegularFile(gitFile)) {
                    val content = Files.readString(gitFile).trim()
                    if (content.startsWith("gitdir:")) {
                        val gitDir = Path.of(projectPath).resolve(content.removePrefix("gitdir:").trim()).normalize()
                        return parseHead(gitDir.resolve("HEAD"))
                    }
                }
                return null
            }
            parseHead(head)
        } catch (t: Throwable) {
            log.debug("git branch read failed for $projectPath", t)
            null
        }
    }

    private fun parseHead(head: Path): String? {
        if (!Files.isRegularFile(head)) return null
        val text = Files.readString(head).trim()
        return when {
            text.startsWith("ref:") -> text.substringAfter("ref:").trim().substringAfterLast('/')
            text.length >= 7 -> text.take(7)
            else -> text.ifBlank { null }
        }
    }

    private fun findField(cls: Class<*>, name: String): java.lang.reflect.Field? {
        var c: Class<*>? = cls
        while (c != null) {
            try {
                return c.getDeclaredField(name)
            } catch (_: NoSuchFieldException) {
                c = c.superclass
            }
        }
        return null
    }
}