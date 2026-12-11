package com.unciv.ui.popups.options

import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.ui.screens.civilopediascreen.FormattedLine
import com.unciv.ui.screens.civilopediascreen.MarkupRenderer

internal object AboutTab {
    /** Get "About" content in a separate Table without the [OptionsPopupTab] contract */
    // MainMenuscreen adds this to a Popup - one Table wrapper could be saved by using renderTo(Popup.innerTable), but that would be longer code
    fun asTable() = Table().apply {
        renderTo(this)
    }

    const val bannerFile = "AboutUncivUpstream.png"
    const val discordUrl = "https://discord.com/channels/586194543280390151/1489854950069506088"

    data class Link(val id: String, val text: String, val url: String)

    fun links(): List<Link> {
        val versionAnchor = Regex("""\.|-patch\d+$""").replace(UncivGame.VERSION.text, "")
        val version = UncivGame.Current.displayBuildNumber
            ?.let { UncivGame.VERSION.toNiceString(it) }
            ?: UncivGame.VERSION.toNiceString()
        val upstreamRepository = "https://github.com/yairm210/Unciv/"
        return listOf(
            Link("version", "{Version}: $version", upstreamRepository + "blob/master/changelog.md#$versionAnchor"),
            Link("readme", "See online Readme", upstreamRepository + "blob/master/README.md#unciv---foss-civ-v-for-androiddesktop"),
            Link("repository", "Visit repository", Constants.uncivRepoURL),
            Link("wiki", "Visit the wiki", Constants.wikiURL),
            Link("discord", "Discord", discordUrl),
        )
    }

    private fun renderTo(table: Table) {
        table.pad(20f)
        val lines = listOf(FormattedLine(extraImage = bannerFile.removeSuffix(".png"), imageSize = 240f, centered = true), FormattedLine()) +
            links().map { FormattedLine(it.text, link = it.url) }
        MarkupRenderer.renderTo(table, lines)
    }
}
