package com.projectsearch

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware

class SearchProjectsAction : AnAction(
    "Search Projects",
    "Search and open Favorite and Recent projects",
    ProjectSearchIcons.SearchProjects,
), DumbAware {
    override fun actionPerformed(e: AnActionEvent) {
        ProjectSearchPopup(e.project).show()
    }

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = true
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT
}