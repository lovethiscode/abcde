package com.unciv.ui.screens.mainmenuscreen

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.unciv.models.skins.ExpeditionBlueTheme as Theme
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.fonts.TextRole
import com.unciv.ui.components.fonts.UiTypography
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.widgets.AutoScrollPane
import com.unciv.ui.components.widgets.UiNavigation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.options.AboutTab
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.basescreen.RecreateOnResize

internal class AboutScreen : BaseScreen(), RecreateOnResize {
    private val unit = UiTypography.unitsPerPoint(stage)
    private val touch = px(if (UiNavigation.isAndroid) 48f else 44f)
    private val style = HomeMenuStyle(unit)

    init {
        val back = UiNavigation.backButton(unit = unit).apply { onActivation { game.popScreen() } }
        globalShortcuts.add(KeyCharAndCode.BACK) { game.popScreen() }
        globalShortcuts.add(KeyCharAndCode.ESC) { game.popScreen() }

        val margin = px(16f)
        val gap = px(12f)
        val contentWidth = (stage.width - 2 * margin).coerceIn(touch, px(900f))
        val horizontal = contentWidth >= px(560f) && stage.width > stage.height
        val linkWidth = if (horizontal) (contentWidth - gap) * .58f else contentWidth
        val banner = ImageGetter.getExternalImage(AboutTab.bannerFile)
        val bannerWidth = minOf(if (horizontal) contentWidth - gap - linkWidth else contentWidth, px(268f))
        val links = Table().apply {
            for (link in AboutTab.links()) {
                add(linkButton(link, linkWidth)).width(linkWidth).minHeight(touch).padBottom(px(6f)).row()
            }
        }
        val content = Table().top().apply {
            add(banner).size(bannerWidth, bannerWidth * banner.height / banner.width)
            if (horizontal) add(links).width(linkWidth).padLeft(gap)
            else {
                row()
                add(links).width(linkWidth).padTop(gap)
            }
        }

        stage.addActor(Table().apply {
            name = "ui-about"
            setFillParent(true)
            background = ImageGetter.getWhiteDotDrawable().tint(Theme.background)
            top().pad(margin)
            add(Table().apply {
                add(back).minSize(touch)
                add("About".toLabel(TextRole.PageTitle, Theme.text, unit = unit).apply { wrap = true })
                    .width((contentWidth - back.prefWidth - gap).coerceAtLeast(touch)).padLeft(gap).left()
            }).width(contentWidth).padBottom(gap).row()
            add(AutoScrollPane(content).apply {
                setScrollingDisabled(true, false)
                setOverscroll(false, false)
            }).width(contentWidth).growY()
        })
    }

    private fun px(points: Float) = points * unit

    private fun linkButton(link: AboutTab.Link, width: Float) = Button(Button.ButtonStyle().apply {
        up = style.outline(Theme.panel, Theme.controlBorder)
        over = style.outline(Theme.raised, Theme.controlBorder)
        down = over
    }).apply {
        name = "ui-about-" + link.id
        pad(px(6f), px(12f), px(6f), px(12f))
        add(link.text.toLabel(TextRole.Control, Theme.text, unit = unit, hideIcons = true).apply { wrap = true })
            .width((width - px(54f)).coerceAtLeast(1f)).left()
        add(ImageGetter.getImage("OtherIcons/Link", Theme.gold)).size(px(18f)).padLeft(px(12f))
        onActivation { Gdx.net.openURI(link.url) }
    }

    override fun recreate(): BaseScreen = AboutScreen()
}
