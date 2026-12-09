package com.unciv.ui.screens.mainmenuscreen

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.Layout
import com.badlogic.gdx.utils.Disposable
import com.unciv.UncivGame
import com.unciv.models.skins.ExpeditionBlueTheme
import com.unciv.models.translations.tr
import com.unciv.ui.components.UncivTooltip.Companion.addTooltip
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.fonts.TextRole
import com.unciv.ui.components.fonts.UiTypography
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onLongPress
import com.unciv.ui.components.widgets.UiNavigation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.endless.EndlessScreen
import com.unciv.ui.screens.mapeditorscreen.MapEditorScreen
import com.unciv.ui.screens.modmanager.ModManagementScreen
import com.unciv.ui.screens.multiplayerscreens.MultiplayerScreen
import com.unciv.ui.screens.newgamescreen.NewGameScreen
import com.unciv.ui.screens.savescreens.LoadGameScreen
import com.unciv.utils.Concurrency
import com.unciv.utils.ONLINE_MULTIPLAYER_UNAVAILABLE
import com.unciv.utils.launchOnGLThread
import kotlin.math.ceil

/** Shared mobile home. Stage bounds already exclude the system safe area. */
internal class HomeMenu(
    private val screen: MainMenuScreen,
    private val resumeGame: () -> Unit,
    private val quickstartNewGame: () -> Unit,
    private val stopBackground: () -> Unit
) : Table(), Disposable {
    private val game = screen.game
    private var unit = UiTypography.unitsPerPoint(screen.stage)
    private val touchSize get() = ceil(px(if (UiNavigation.isAndroid) 48f else 44f))
    private val theme = ExpeditionBlueTheme
    private var style = HomeMenuStyle(unit)
    private val artwork = HomeMenuArtwork()
    private val hasAutosave = game.files.autosaves.autosaveExists()
    private var resumeSummary: String? = null
    private var measuredWidth = -1f
    private var measuredHeight = -1f
    private var rebuildRequired = true
    private var disposed = false

    private class Entry(
        val text: String,
        val icon: String,
        val id: String,
        val binding: KeyboardBinding = KeyboardBinding.None,
        val enabled: Boolean = true,
        val action: () -> Unit
    )

    private val newGame = Entry("Start new game", "New", "usage-new-game", KeyboardBinding.StartNewGame) {
        game.pushScreen { NewGameScreen() }
    }
    private val resume = Entry("Resume", "Resume", "ui-resume", KeyboardBinding.Resume, action = resumeGame)
    private val quickstart = Entry("Quickstart", "Quickstart", "usage-quickstart", KeyboardBinding.Quickstart, action = quickstartNewGame)
    private val load = Entry("Load game", "Load", "usage-load-game", KeyboardBinding.MainMenuLoad) {
        game.pushScreen { LoadGameScreen() }
    }
    private val multiplayer = Entry("Multiplayer", "Multiplayer", "usage-multiplayer", KeyboardBinding.Multiplayer,
        enabled = game.platformCapabilities.onlineMultiplayer) {
        game.pushScreen { MultiplayerScreen() }
    }
    private val endless = Entry("Endless survival", "Shield", "ui-endless-open") {
        game.pushScreen { EndlessScreen() }
    }
    private val tools = listOf(
        Entry("Civilopedia", "Book", "ui-home-civilopedia", KeyboardBinding.Civilopedia) { screen.openCivilopedia() },
        Entry("Map editor", "MapEditor", "ui-home-map-editor", KeyboardBinding.MapEditor) { game.pushScreen { MapEditorScreen() } },
        Entry("Mods", "Mods", "ui-home-mods", KeyboardBinding.ModManager, enabled = game.platformCapabilities.onlineModManagement) {
            game.pushScreen { ModManagementScreen() }
        },
        Entry("Options", "Options", "ui-home-options", KeyboardBinding.MainMenuOptions) { screen.openOptionsPopup() }
    )

    init {
        name = "ui-home"
        setFillParent(true)
        setSize(screen.stage.width, screen.stage.height)
        if (hasAutosave) loadResumeSummary()
    }

    private fun px(value: Float) = value * unit

    private fun label(text: String, role: TextRole, color: Color = theme.text) =
        text.toLabel(color, UiTypography.size(role, unit)).apply { wrap = true }

    override fun layout() {
        if (width <= 0f || height <= 0f) return
        val currentUnit = UiTypography.unitsPerPoint(screen.stage)
        if (unit != currentUnit) {
            unit = currentUnit
            style = HomeMenuStyle(unit)
            rebuildRequired = true
        }
        if (rebuildRequired || width != measuredWidth || height != measuredHeight) rebuild()
        super.layout()
    }

    private fun rebuild() {
        rebuildRequired = false
        measuredWidth = width
        measuredHeight = height
        clearChildren()
        var best: Table? = null
        // Table sums fixed cells, padding and split widths independently. Allow stage-unit
        // rounding at the viewport edge so it cannot discard a layout that already fits.
        fun fits(table: Table) = table.prefHeight <= height + 1f && table.prefWidth <= width + 1f
        val split = width >= px(400f) && width > height
        candidates@ for (density in 0..2) {
            val splits = if (split) listOf(.46f, .52f, .40f, 0f) else listOf(0f)
            for (fraction in splits) {
                val candidate = build(density, fraction)
                measure(candidate)
                if (best == null || candidate.prefHeight < best.prefHeight) best = candidate
                if (fits(candidate)) {
                    best = candidate
                    break@candidates
                }
            }
        }
        if (best == null || !fits(best)) {
            val flat = buildFlat()
            measure(flat)
            if (best == null || flat.prefHeight < best.prefHeight) best = flat
        }
        best?.let { add(it).width(it.prefWidth.coerceAtMost(width)).height(it.prefHeight) }
    }

    private fun build(density: Int, split: Float): Table {
        val compact = density > 0
        val minimal = density == 2
        val margin = px(if (minimal) 8f else if (compact) 12f else 20f)
        val gap = px(if (compact) 6f else 10f)
        val columnGap = px(if (compact) 14f else 24f)
        val full = (width - margin * 2f).coerceIn(px(48f), px(920f))
        val playWidth = if (split > 0f) (full - columnGap) * split else full
        val otherWidth = if (split > 0f) full - playWidth - columnGap else full
        val primary = if (hasAutosave) resume else newGame
        val play = Table().top().apply {
            if (!minimal) {
                // Give the map space outside the buttons so no localization sits over the image.
                val coverHeight = if (compact) 58f else if (split > 0f) 114f else 156f
                add(artwork.cover(px(12f)).apply { touchable = Touchable.disabled }).width(playWidth).height(px(coverHeight)).padBottom(gap).row()
            }
            add(button(primary, playWidth, density, primary = true, summary = if (hasAutosave && !minimal) resumeSummary else null))
                .width(playWidth).minHeight(if (compact) touchSize else px(60f)).padBottom(gap).row()
            val otherPlay = if (hasAutosave) listOf(newGame, quickstart) else listOf(quickstart, load)
            add(grid(otherPlay, playWidth, gap, density)).width(playWidth).row()
            if (hasAutosave) add(button(load, playWidth, density)).width(playWidth).minHeight(touchSize)
                .padTop(gap).row()
        }
        val other = Table().top().apply {
            add(grid(listOf(multiplayer, endless), otherWidth, gap, density)).width(otherWidth).row()
            if (!multiplayer.enabled)
                add(label(ONLINE_MULTIPLAYER_UNAVAILABLE, TextRole.Supporting, theme.muted))
                    .width(otherWidth).padTop(gap).left().row()
            add(ImageGetter.getWhiteDot().apply { color = theme.border })
                .width(otherWidth).height(px(1f)).padTop(gap * 2).padBottom(gap).row()
            add(grid(tools, otherWidth, gap, density, utility = true)).width(otherWidth).row()
        }

        return Table().pad(margin).apply {
            if (split > 0f) {
                add(play).width(playWidth).top()
                add().width(columnGap)
                add(other).width(otherWidth).top().row()
            } else {
                add(play).width(full).row()
                add(other).width(full).padTop(gap * 2).row()
            }
            if (!minimal) {
                val version = game.displayBuildNumber?.let { "v${UncivGame.VERSION.text} ($it)" }
                    ?: "v${UncivGame.VERSION.text}"
                add(label(version, TextRole.Metadata, theme.muted).apply { name = "ui-home-version" })
                    .width(full).padTop(gap).left().colspan(if (split > 0f) 3 else 1)
            }
        }
    }

    /** Shallow windows can use the full available width for the remaining entries. */
    private fun buildFlat(): Table {
        val margin = px(8f)
        val gap = px(6f)
        val width = (measuredWidth - margin * 2f).coerceAtMost(px(920f))
        val primary = if (hasAutosave) resume else newGame
        val entries = (if (hasAutosave) listOf(newGame, quickstart, load) else listOf(quickstart, load)) +
            listOf(multiplayer, endless) + tools
        return Table().pad(margin).apply {
            add(button(primary, width, density = 2, primary = true)).width(width).minHeight(touchSize).row()
            add(grid(entries, width, gap, density = 2, maxColumns = 3)).width(width).padTop(gap).row()
            if (!multiplayer.enabled)
                add(label(ONLINE_MULTIPLAYER_UNAVAILABLE, TextRole.Supporting, theme.muted))
                    .width(width).padTop(gap).left().row()
        }
    }

    private fun grid(entries: List<Entry>, width: Float, gap: Float, density: Int,
                     utility: Boolean = false, maxColumns: Int = 2): Table {
        val minimum = maxOf(touchSize, entries.maxOf { labelWidth(it, density) })
        val columns = (minOf(maxColumns, entries.size) downTo 2).firstOrNull {
            (width - gap * (it - 1)) / it >= minimum
        } ?: 1
        val cellWidth = (width - gap * (columns - 1)) / columns
        return Table().apply {
            entries.chunked(columns).forEachIndexed { row, items ->
                items.forEachIndexed { col, entry ->
                    add(button(entry, cellWidth, density, utility = utility))
                        .width(cellWidth).minHeight(touchSize).fillY()
                        .padLeft(if (col == 0) 0f else gap)
                        .padTop(if (row == 0) 0f else gap)
                }
                row()
            }
        }
    }

    private fun labelWidth(entry: Entry, density: Int): Float {
        val probe = label(entry.text, TextRole.Control).apply { wrap = false }
        return probe.text.toString().split(Regex("[\\s-]+")).maxOf {
            probe.setText(it)
            probe.prefWidth
        } + px(if (density == 2) 18f else 50f)
    }

    private fun button(entry: Entry, width: Float, density: Int, primary: Boolean = false,
                       summary: String? = null, utility: Boolean = false): Button {
        val minimal = density == 2
        val surface = if (primary) theme.gold else theme.panel
        val ink = if (primary) theme.primaryInk else theme.text
        val pressed = if (primary) theme.gold.cpy().lerp(theme.primaryInk, .16f) else theme.raised
        val inset = px(if (minimal) 8f else 10f)
        val iconSpace = if (minimal) 0f else px(28f)
        val captionWidth = width - inset * 2 - iconSpace
        return Button(Button.ButtonStyle().apply {
            up = when {
                primary -> style.surface(surface)
                utility -> null
                else -> style.outline(surface, theme.controlBorder)
            }
            down = style.surface(pressed)
            over = down
            disabled = style.surface(theme.background)
        }).apply {
            name = entry.id
            isDisabled = !entry.enabled
            touchable = Touchable.enabled
            pad(px(if (density == 0) 9f else 5f), inset, px(if (density == 0) 9f else 5f), inset)
            if (!minimal) add(ImageGetter.getImage("OtherIcons/${entry.icon}", if (primary) ink else theme.gold))
                .size(px(20f)).padRight(px(8f))
            add(Table().apply {
                add(label(entry.text, TextRole.Control, if (entry.enabled) ink else theme.muted))
                    .width(captionWidth).left().row()
                if (summary != null) add(label(summary, TextRole.Supporting, ink).apply { name = "ui-home-save-subtitle" })
                    .width(captionWidth).left().padTop(px(3f))
            }).left()
            if (entry.enabled) onActivation(binding = entry.binding) {
                stopBackground()
                entry.action()
            }
            if (entry === tools.last()) onLongPress { screen.openOptionsPopup(withDebug = true) }
            if (!entry.enabled && entry === multiplayer) addTooltip(ONLINE_MULTIPLAYER_UNAVAILABLE)
        }
    }

    /** Wrapped labels update their preferred height after receiving their allocated width. */
    private fun measure(content: Table) {
        fun measureSubtree(actor: Actor) {
            val layout = actor as? Layout
            layout?.invalidate()
            layout?.validate()
            if (actor is Group) actor.children.forEach(::measureSubtree)
            layout?.invalidate()
        }
        content.setSize(content.prefWidth, height)
        repeat(5) { measureSubtree(content) }
    }

    private fun loadResumeSummary() {
        Concurrency.run("HomeSavePreview") {
            val preview = runCatching { game.files.loadGamePreviewFromFile(game.files.getSave("Autosave")) }
                .getOrNull() ?: return@run
            val nation = preview.civilizations.firstOrNull { it.civID == preview.currentPlayer } ?: return@run
            launchOnGLThread {
                if (!disposed) {
                    resumeSummary = nation.civName.tr(hideIcons = true) + " · " + "Turn [${preview.turns}]".tr(hideIcons = true)
                    rebuildRequired = true
                    invalidateHierarchy()
                }
            }
        }
    }

    override fun dispose() {
        disposed = true
        artwork.dispose()
    }
}
