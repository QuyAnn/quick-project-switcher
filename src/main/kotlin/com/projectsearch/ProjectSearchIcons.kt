package com.projectsearch

import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

object ProjectSearchIcons {
    /** 16x16 expui-style magnifier + folder; the _dark variant is picked automatically. */
    @JvmField
    val SearchProjects: Icon = IconLoader.getIcon("/icons/projectSearch.svg", ProjectSearchIcons::class.java)
}