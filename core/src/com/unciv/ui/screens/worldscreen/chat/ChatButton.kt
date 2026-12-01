package com.unciv.ui.screens.worldscreen.chat

import com.unciv.ui.components.fonts.UiTypography
import com.unciv.ui.components.fonts.TextRole
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.UncivGame
import com.unciv.logic.AlternatingStateManager
import com.unciv.logic.multiplayer.chat.ChatStore
import com.unciv.logic.multiplayer.chat.ChatWebSocket
import com.unciv.logic.multiplayer.chat.Message
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.extensions.setFontSize
import com.unciv.ui.components.UncivTooltip.Companion.addTooltip
import com.unciv.ui.components.input.onClick
import com.unciv.ui.images.IconTextButton
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.BattlefieldHud
import com.unciv.ui.screens.worldscreen.BattlefieldGeometry
import com.unciv.ui.components.widgets.UiNavigation

class ChatButton(val worldScreen: WorldScreen) : IconTextButton(
    "Chat", ImageGetter.getImage("OtherIcons/Chat"), 23
, labelFontSize = UiTypography.size(TextRole.Control)) {
    private val chat = ChatStore.getChatByGameId(
        worldScreen.gameInfo.gameId,
        worldScreen.gameInfo.gameParameters.multiplayerServerUrl,
    )

    private val badgeLabel = "".toLabel(fontSize = UiTypography.size(TextRole.Control, legacySize = 16), alignment = Align.center)
    private val badge = Table().apply {
        touchable = Touchable.disabled
        background = ImageGetter.getCircleDrawable().tint(Color.FIREBRICK)
        add(badgeLabel).pad(4f)
    }

    private val flash = AlternatingStateManager(
        name = "ChatButton color flash",
        onOriginalState = {
            icon?.color = fontColor
            label.color = fontColor
        }, onAlternateState = {
            icon?.color = Color.ORANGE
            label.color = Color.ORANGE
        }
    )

    private fun updateBadge() {
        badge.isVisible = chat.unreadCount > 0 || ChatStore.hasGlobalMessage

        if (badge.isVisible) {
            var text = if (chat.unreadCount > 0) chat.unreadCount.toString() else ""
            if (ChatStore.hasGlobalMessage) {
                text += '+'
            }
            badgeLabel.setText(text)
            if (BattlefieldHud.enabled) text = if (chat.unreadCount > 99) "99+" else text
            badgeLabel.setText(text)
            val size = if (BattlefieldHud.enabled) BattlefieldHud.points(16f) else (height / 2).coerceAtLeast(28f)
            badge.setSize((badgeLabel.prefWidth + 8f).coerceAtLeast(size), size)
            if (BattlefieldHud.enabled) badge.setSize(maxOf(size, badgeLabel.prefWidth + BattlefieldHud.points(4f)), size)
            badge.setPosition(
                width - badge.width / if (BattlefieldHud.enabled) 1f else 1.5f,
                height - badge.height / if (BattlefieldHud.enabled) 1f else 1.5f
            )
        } else flash.stop()
    }

    fun triggerChatIndication() {
        updateBadge()
        flash.start()
    }

    init {
        name = "ui-chat-open"
        addTooltip("Chat")
        width = 95f
        iconCell.pad(3f).center()
        addActor(badge)
        updateBadge()

        onClick {
            chat.unreadCount = 0
            ChatStore.hasGlobalMessage = false
            updateBadge()

            ChatPopup(chat, worldScreen).open()
        }

        refreshVisibility()
    }

    /**
     * Toggles [ChatButton] if needed and also starts or stops [ChatWebSocket] as required.
     */
    fun refreshVisibility() {
        // Keep this before every ChatWebSocket reference. Accessing that object initializes its CIO client.
        if (!UncivGame.Current.platformCapabilities.multiplayerChat) {
            isVisible = false
            return
        }

        val multiplayer = UncivGame.Current.onlineMultiplayerOrNull
        if (multiplayer == null) {
            isVisible = false
            return
        }

        val gameServer = worldScreen.gameInfo.gameParameters.multiplayerServerUrl?.trimEnd('/')
        val currentServer = UncivGame.Current.settings.multiplayer.getServer().trimEnd('/')
        if (gameServer != null && gameServer != currentServer) {
            // Chat still has one process-wide socket and authentication context. Never send a
            // pinned game's id to a different server selected later in global settings.
            ChatWebSocket.stop()
            isVisible = false
            return
        }

        isVisible = if (
            UncivGame.Current.platformCapabilities.onlineMultiplayer &&
            worldScreen.gameInfo.gameParameters.isOnlineMultiplayer &&
            multiplayer.multiplayerServer.getFeatureSet().chatVersion > 0
        ) {
            ChatWebSocket.requestMessageSend(
                Message.Join(listOf(worldScreen.gameInfo.gameId)),
            )
            updatePosition()
            updateBadge()
            true
        } else {
            ChatWebSocket.stop()
            false
        }
    }

    /** BattlefieldHud owns placement alongside notifications and the minimap. */
    fun fitBattlefield() {
        BattlefieldGeometry.fitControl(this)
        pad(BattlefieldHud.points(6f))
        label.isVisible = false
        labelCell.size(0f).pad(0f)
        iconCell.size(BattlefieldHud.points(20f)).pad(0f)
        badgeLabel.setFontSize(BattlefieldHud.font(TextRole.CompactData))
        setSize(UiNavigation.minimumTouchSize(), UiNavigation.minimumTouchSize())
        updateBadge()
    }

    fun updatePosition() {
        if (BattlefieldHud.enabled) return
        setPosition(worldScreen.techPolicyAndDiplomacy.x.coerceAtLeast(1f),
            worldScreen.techPolicyAndDiplomacy.y - height - 1f)
    }
}
