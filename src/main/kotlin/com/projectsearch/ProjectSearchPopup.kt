package com.projectsearch

import com.intellij.icons.AllIcons
import com.intellij.ide.RecentProjectIconHelper
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.util.io.FileUtil
import com.intellij.ui.CollectionListModel
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.JBColor
import com.intellij.ui.SimpleColoredComponent
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GridLayout
import java.awt.RenderingHints
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.Icon
import javax.swing.JComponent
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.ListCellRenderer
import javax.swing.ListSelectionModel
import javax.swing.event.DocumentEvent

private sealed interface Row
private data class HeaderRow(val title: String) : Row
private data class ProjectRow(val entry: ProjectEntry, val isOpen: Boolean) : Row

class ProjectSearchPopup(private val project: Project? = null) {
    private val rows: List<ProjectRow> = loadRows()
    private val model = CollectionListModel<Row>()
    private val list = JBList(model)
    private val field = JBTextField()
    private var popup: JBPopup? = null
    private var query: String = ""
    private val iconCache = HashMap<String, Icon>()
    private val iconHelper: RecentProjectIconHelper? = try {
        RecentProjectIconHelper()
    } catch (_: Throwable) {
        null
    }

    // ---------------------------------------------------------------- data

    private fun loadRows(): List<ProjectRow> {
        val openPaths = LinkedHashMap<String, Project>()
        for (p in ProjectManager.getInstance().openProjects) {
            if (p.isDisposed) continue
            val bp = p.basePath ?: continue
            openPaths[key(bp)] = p
        }
        val result = mutableListOf<ProjectRow>()
        val seen = HashSet<String>()
        for (e in ProjectCollector.collect()) {
            val k = key(e.path)
            if (!seen.add(k)) continue
            result.add(ProjectRow(e, openPaths.containsKey(k)))
        }
        // open projects that are missing from the recent list
        for ((k, p) in openPaths) {
            if (!seen.add(k)) continue
            val path = p.basePath ?: continue
            result.add(ProjectRow(ProjectEntry(p.name, path, gitBranch = ProjectCollector.readGitBranch(path)), true))
        }
        return result
    }

    private fun key(path: String): String = try {
        Path.of(path).toAbsolutePath().normalize().toString().lowercase()
    } catch (_: Throwable) {
        path.lowercase()
    }

    private fun score(e: ProjectEntry, q: String): Int {
        val name = e.name.lowercase()
        return when {
            name.startsWith(q) -> 0
            name.split('-', '_', '.', ' ').any { it.startsWith(q) } -> 1
            name.contains(q) -> 2
            e.gitBranch?.lowercase()?.contains(q) == true -> 3
            e.groupName?.lowercase()?.contains(q) == true -> 4
            else -> 5
        }
    }

    private fun rebuild() {
        val q = query.trim().lowercase()
        val out = mutableListOf<Row>()
        if (q.isEmpty()) {
            val open = rows.filter { it.isOpen }
            val fav = rows.filter { !it.isOpen && it.entry.isFavorite }
            val recent = rows.filter { !it.isOpen && !it.entry.isFavorite }
            if (open.isNotEmpty()) { out.add(HeaderRow("Open")); out.addAll(open) }
            if (fav.isNotEmpty()) { out.add(HeaderRow("Favorites")); out.addAll(fav) }
            if (recent.isNotEmpty()) { out.add(HeaderRow("Recent")); out.addAll(recent) }
        } else {
            rows.filter { it.entry.matches(q) }
                .sortedWith(compareBy<ProjectRow>({ score(it.entry, q) }, { !it.isOpen }, { it.entry.name.lowercase() }))
                .forEach { out.add(it) }
        }
        model.replaceAll(out)
        val first = out.indexOfFirst { it is ProjectRow }
        if (first >= 0) {
            list.selectedIndex = first
            list.ensureIndexIsVisible(if (first == 1) 0 else first)
        } else {
            list.clearSelection()
        }
    }

    // ---------------------------------------------------------------- navigation

    private fun move(delta: Int) {
        val size = model.size
        if (size == 0) return
        var i = list.selectedIndex
        repeat(size) {
            i = if (i < 0) (if (delta > 0) 0 else size - 1) else (i + delta + size) % size
            if (model.getElementAt(i) is ProjectRow) {
                list.selectedIndex = i
                // keep the section header visible when selecting the first item of a section
                if (i > 0 && model.getElementAt(i - 1) is HeaderRow) list.ensureIndexIsVisible(i - 1)
                list.ensureIndexIsVisible(i)
                return
            }
        }
    }

    private fun openSelected() {
        val row = list.selectedValue as? ProjectRow ?: return
        val path = row.entry.path
        val p = popup
        popup = null
        p?.cancel()
        // Opener waits for non-modal modality then opens on a background thread.
        ProjectOpener.open(path)
    }

    // ---------------------------------------------------------------- UI

    fun show() {
        val bigBg = safeColor({ JBUI.CurrentTheme.BigPopup.searchFieldBackground() }, UIUtil.getListBackground())
        val sepColor = safeColor({ JBUI.CurrentTheme.BigPopup.listSeparatorColor() }, JBColor.border())

        // header: search icon + large borderless field
        field.border = JBUI.Borders.empty()
        field.isOpaque = false
        field.font = JBFont.label().biggerOn(2f)
        field.emptyText.text = "Search projects by name, path or branch"
        val header = JPanel(BorderLayout(JBUI.scale(8), 0)).apply {
            background = bigBg
            border = JBUI.Borders.compound(
                JBUI.Borders.customLineBottom(sepColor),
                JBUI.Borders.empty(10, 12, 10, 12),
            )
            add(JBLabel(AllIcons.Actions.Search), BorderLayout.WEST)
            add(field, BorderLayout.CENTER)
        }

        list.selectionMode = ListSelectionModel.SINGLE_SELECTION
        list.cellRenderer = RowRenderer()
        list.background = UIUtil.getListBackground()
        list.emptyText.text = "No matching projects"
        list.border = JBUI.Borders.empty(4, 0)
        list.addListSelectionListener {
            // headers are never selectable
            val i = list.selectedIndex
            if (i >= 0 && model.getElementAt(i) is HeaderRow) {
                if (i + 1 < model.size) list.selectedIndex = i + 1 else list.clearSelection()
            }
        }
        list.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2 && e.button == MouseEvent.BUTTON1) openSelected()
            }
        })

        val keys = object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                when (e.keyCode) {
                    KeyEvent.VK_DOWN -> { move(1); e.consume() }
                    KeyEvent.VK_UP -> { move(-1); e.consume() }
                    KeyEvent.VK_PAGE_DOWN -> { repeat(8) { move(1) }; e.consume() }
                    KeyEvent.VK_PAGE_UP -> { repeat(8) { move(-1) }; e.consume() }
                    KeyEvent.VK_ENTER -> { openSelected(); e.consume() }
                    KeyEvent.VK_ESCAPE -> { popup?.cancel(); e.consume() }
                }
            }
        }
        field.addKeyListener(keys)
        list.addKeyListener(keys)
        field.document.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(e: DocumentEvent) {
                query = field.text ?: ""
                rebuild()
            }
        })

        val scroll = JBScrollPane(list).apply {
            border = JBUI.Borders.empty()
            viewportBorder = null
        }

        val footer = JBLabel("\u21B5 Open    \u2191\u2193 Navigate    Esc Close").apply {
            font = JBFont.small()
            foreground = UIUtil.getContextHelpForeground()
            border = JBUI.Borders.compound(
                JBUI.Borders.customLineTop(sepColor),
                JBUI.Borders.empty(5, 14, 5, 14),
            )
            isOpaque = true
            background = bigBg
        }

        val root = JPanel(BorderLayout()).apply {
            background = UIUtil.getListBackground()
            preferredSize = JBUI.size(560, 420)
            add(header, BorderLayout.NORTH)
            add(scroll, BorderLayout.CENTER)
            add(footer, BorderLayout.SOUTH)
        }

        rebuild()

        val p = JBPopupFactory.getInstance()
            .createComponentPopupBuilder(root, field)
            .setResizable(true)
            .setMovable(true)
            .setRequestFocus(true)
            .setFocusable(true)
            .setCancelOnClickOutside(true)
            .setCancelOnWindowDeactivation(true)
            .setCancelKeyEnabled(true)
            .setMinSize(JBUI.size(400, 260))
            .setDimensionServiceKey(null, "ProjectSearch.Popup.Size", false)
            .createPopup()
        popup = p
        // Always center on the IDE frame (not wherever it was last dragged to).
        val frame = (if (project != null && !project.isDisposed)
            com.intellij.openapi.wm.WindowManager.getInstance().getFrame(project) else null)
            ?: com.intellij.openapi.wm.WindowManager.getInstance().findVisibleFrame()
        val target = when (frame) { is javax.swing.JFrame -> frame.rootPane; else -> frame }
        if (target != null) p.showInCenterOf(target) else p.showInFocusCenter()
    }

    private fun safeColor(f: () -> Color?, fallback: Color): Color = try {
        f() ?: fallback
    } catch (_: Throwable) {
        fallback
    }

    private fun projectIcon(e: ProjectEntry): Icon = iconCache.getOrPut(e.path) {
        val size = 24
        val fromIde = try {
            iconHelper?.getProjectIcon(Path.of(e.path), Files.exists(Path.of(e.path)), size, e.name)
        } catch (_: Throwable) {
            null
        }
        fromIde ?: BadgeIcon(initials(e.name), badgeColor(e.name), size)
    }

    // ---------------------------------------------------------------- renderer

    private inner class RowRenderer : ListCellRenderer<Row> {
        private val headerLabel = JBLabel().apply {
            font = JBFont.small()
            border = JBUI.Borders.empty(8, 16, 3, 16)
        }
        private val badge = JBLabel()
        private val title = SimpleColoredComponent().apply { isOpaque = false; ipad = JBUI.emptyInsets() }
        private val sub = SimpleColoredComponent().apply { isOpaque = false; ipad = JBUI.emptyInsets() }
        private val branch = SimpleColoredComponent().apply { isOpaque = false; ipad = JBUI.emptyInsets() }
        private val openDot = DotLabel()
        private val panel = RoundedRowPanel().apply {
            layout = BorderLayout(JBUI.scale(10), 0)
            border = JBUI.Borders.empty(5, 16, 5, 16)
            add(badge, BorderLayout.WEST)
            add(JPanel(GridLayout(2, 1, 0, 0)).apply {
                isOpaque = false
                add(title)
                add(sub)
            }, BorderLayout.CENTER)
            add(JPanel(FlowLayout(FlowLayout.RIGHT, JBUI.scale(6), 0)).apply {
                isOpaque = false
                border = JBUI.Borders.emptyTop(9)
                add(branch)
                add(openDot)
            }, BorderLayout.EAST)
        }

        override fun getListCellRendererComponent(
            list: JList<out Row>, value: Row?, index: Int, isSelected: Boolean, cellHasFocus: Boolean,
        ): Component {
            when (value) {
                is HeaderRow -> {
                    headerLabel.text = value.title
                    headerLabel.foreground = safeColor(
                        { JBUI.CurrentTheme.BigPopup.listTitleLabelForeground() }, UIUtil.getContextHelpForeground(),
                    )
                    return headerLabel
                }
                is ProjectRow -> {
                    val e = value.entry
                    val q = query.trim()
                    val fg = if (isSelected) JBUI.CurrentTheme.List.Selection.foreground(true) else UIUtil.getListForeground()
                    val grey = UIUtil.getContextHelpForeground()
                    panel.selected = isSelected
                    badge.icon = projectIcon(e)

                    title.clear()
                    appendHighlighted(title, e.name, q, SimpleTextAttributes(SimpleTextAttributes.STYLE_BOLD, fg))
                    sub.clear()
                    val shortPath = try {
                        FileUtil.getLocationRelativeToUserHome(e.path, false)
                    } catch (_: Throwable) {
                        e.path
                    }
                    appendHighlighted(sub, shortPath, q, SimpleTextAttributes(SimpleTextAttributes.STYLE_SMALLER, grey))

                    branch.clear()
                    val b = e.gitBranch
                    if (!b.isNullOrBlank()) {
                        branch.icon = AllIcons.Vcs.Branch
                        val shown = if (b.length > 28) b.take(27) + "\u2026" else b
                        appendHighlighted(branch, shown, q, SimpleTextAttributes(SimpleTextAttributes.STYLE_SMALLER, grey))
                        branch.isVisible = true
                    } else {
                        branch.icon = null
                        branch.isVisible = false
                    }
                    openDot.isVisible = value.isOpen
                    panel.toolTipText = if (value.isOpen) "${e.path} (open)" else e.path
                    return panel
                }
                null -> return headerLabel
            }
        }
    }

    private fun appendHighlighted(c: SimpleColoredComponent, text: String, q: String, base: SimpleTextAttributes) {
        if (q.isEmpty()) {
            c.append(text, base); return
        }
        val match = SimpleTextAttributes.merge(base, SimpleTextAttributes(SimpleTextAttributes.STYLE_SEARCH_MATCH, null))
        val lower = text.lowercase()
        val ql = q.lowercase()
        var i = 0
        while (i < text.length) {
            val idx = lower.indexOf(ql, i)
            if (idx < 0) {
                c.append(text.substring(i), base); break
            }
            if (idx > i) c.append(text.substring(i, idx), base)
            c.append(text.substring(idx, idx + ql.length), match)
            i = idx + ql.length
        }
    }
}

/** Panel that paints a rounded selection background (arc 8), inset from the list edges. */
private class RoundedRowPanel : JPanel() {
    var selected = false

    init {
        isOpaque = false
    }

    override fun paintComponent(g: Graphics) {
        if (selected) {
            val g2 = g.create() as Graphics2D
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                g2.color = JBUI.CurrentTheme.List.Selection.background(true)
                val inset = JBUI.scale(6)
                val arc = JBUI.scale(8)
                g2.fillRoundRect(inset, JBUI.scale(1), width - inset * 2, height - JBUI.scale(2), arc, arc)
            } finally {
                g2.dispose()
            }
        }
        super.paintComponent(g)
    }
}

/** Small green dot shown for projects that are currently open. */
private class DotLabel : JComponent() {
    init {
        toolTipText = "Open"
    }

    override fun getPreferredSize(): Dimension = JBUI.size(8, 16)

    override fun paintComponent(g: Graphics) {
        val g2 = g.create() as Graphics2D
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g2.color = JBColor(Color(0x369650), Color(0x5FB865))
            val d = JBUI.scale(6)
            g2.fillOval((width - d) / 2, (height - d) / 2, d, d)
        } finally {
            g2.dispose()
        }
    }
}

/** Fallback project badge: rounded coloured square with up to two initials. */
private class BadgeIcon(private val text: String, private val color: Color, private val size: Int) : Icon {
    override fun getIconWidth(): Int = JBUI.scale(size)
    override fun getIconHeight(): Int = JBUI.scale(size)

    override fun paintIcon(c: Component?, g: Graphics, x: Int, y: Int) {
        val g2 = g.create() as Graphics2D
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            val s = iconWidth
            g2.color = color
            g2.fillRoundRect(x, y, s, s, JBUI.scale(6), JBUI.scale(6))
            g2.color = Color.WHITE
            g2.font = JBFont.label().deriveFont(Font.BOLD, JBUI.scaleFontSize(10f).toFloat())
            val fm = g2.fontMetrics
            val tw = fm.stringWidth(text)
            g2.drawString(text, x + (s - tw) / 2, y + (s - fm.height) / 2 + fm.ascent)
        } finally {
            g2.dispose()
        }
    }
}

private val BADGE_PALETTE = listOf(
    Color(0xE06C75), Color(0xD19A66), Color(0x98C379), Color(0x56B6C2),
    Color(0x61AFEF), Color(0xC678DD), Color(0x4D8F6E), Color(0x8A6FD1),
    Color(0xC0504D), Color(0x3B82C4),
)

private fun badgeColor(name: String): Color =
    BADGE_PALETTE[Math.floorMod(name.lowercase().hashCode(), BADGE_PALETTE.size)]

private fun initials(name: String): String {
    val parts = name.split(Regex("[-_ .]+|(?<=[a-z])(?=[A-Z])")).filter { it.isNotBlank() }
    val s = when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
        name.length >= 2 -> name.take(2)
        else -> name.ifEmpty { "?" }
    }
    return s.uppercase()
}