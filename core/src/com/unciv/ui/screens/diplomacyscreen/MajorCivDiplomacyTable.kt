package com.unciv.ui.screens.diplomacyscreen

import com.unciv.ui.components.fonts.TextRole
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.unciv.ui.components.widgets.UiNavigation
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.civilization.AlertType
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.PopupAlert
import com.unciv.logic.civilization.diplomacy.*
import com.unciv.logic.trade.TradeOffer
import com.unciv.logic.trade.TradeOfferType
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.skins.ExpeditionBlueTheme
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.addSeparator
import com.unciv.ui.components.extensions.disable
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.extensions.toTextButton
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.onClick
import com.unciv.ui.popups.ConfirmPopup
import kotlin.math.abs
import kotlin.math.roundToInt

class MajorCivDiplomacyTable(private val diplomacyScreen: DiplomacyScreen) {
    val viewingCiv = diplomacyScreen.viewingCiv

    private enum class ModifierColor(val color: Color, val upperValueThreshold: Int) {
        VeryNegative(Color(1f, 0.15f, 0.15f, 1f), -26), // red-pink
        Negative(Color(1f, 0.6f, 0f, 1f), -6), // orange-yellow
        Insignificant(Color.LIGHT_GRAY, 5),
        Positive(Color(0f, 0.75f, 0f, 1f), 25), // darker green
        VeryPositive(Color(0.15f, 1f, 0.15f, 1f), Int.MAX_VALUE); // lighter green
        
        companion object {
            fun getColor(modifierValue: Int): Color {
                val modifier = entries.first { modifierValue <= it.upperValueThreshold }
                val themedColor = when (modifier) {
                    VeryNegative -> ExpeditionBlueTheme.danger
                    Negative -> ExpeditionBlueTheme.gold
                    Insignificant -> ExpeditionBlueTheme.muted
                    Positive, VeryPositive -> ExpeditionBlueTheme.success
                }
                return ExpeditionBlueTheme.color(modifier.color, themedColor)
            }
        }
    }
    
    fun getMajorCivDiplomacyTable(otherCiv: Civilization): Table {
        val otherCivDiplomacyManager = otherCiv.getDiplomacyManager(viewingCiv)!!

        val diplomacyTable = Table()
        diplomacyTable.defaults().pad(10f)

        val helloText: String
        val helloVoice: String
        if (otherCivDiplomacyManager.isRelationshipLevelLE(RelationshipLevel.Enemy)) {
            helloText = otherCiv.nation.hateHello
            helloVoice = "${otherCiv.civName}.hateHello"
        } else {
            helloText = otherCiv.nation.neutralHello
            helloVoice = "${otherCiv.civName}.neutralHello"
        }
        val leaderIntroTable = LeaderIntroTable(otherCiv, helloText)
        diplomacyTable.add(leaderIntroTable).row()
        diplomacyTable.addSeparator()

        val diplomacyManager = viewingCiv.getDiplomacyManager(otherCiv)!!
        for (button in getDiplomacyActions(otherCiv)) diplomacyTable.add(button).row()

        if (otherCiv.isHuman())
            diplomacyTable.add(diplomacyScreen.getHumanRelationshipTable(otherCivDiplomacyManager)).row()
        else {
            diplomacyTable.add(diplomacyScreen.getRelationshipTable(otherCivDiplomacyManager)).row()
            diplomacyTable.add(getDiplomacyModifiersTable(otherCivDiplomacyManager)).row()
        }
        val promisesTable = getPromisesTable(diplomacyManager, otherCivDiplomacyManager)
        if (promisesTable != null) diplomacyTable.add(promisesTable).row()

        // Starting playback here assumes the MajorCivDiplomacyTable is shown immediately
        UncivGame.Current.musicController.playVoice(helloVoice)

        return diplomacyTable
    }


    internal fun getDiplomacyActions(otherCiv: Civilization): List<TextButton> {
        val otherCivDiplomacyManager = otherCiv.getDiplomacyManager(viewingCiv)!!
        val diplomacyTable = Table()
        val diplomaticRelationshipsCanChange =
            !viewingCiv.gameInfo.ruleset.modOptions.hasUnique(UniqueType.DiplomaticRelationshipsCannotChange)

        val diplomacyManager = viewingCiv.getDiplomacyManager(otherCiv)!!

        if (!viewingCiv.isAtWarWith(otherCiv)) {
            diplomacyTable.add(getTradeButton(otherCiv)).row()


            if (!diplomacyManager.hasFlag(DiplomacyFlags.DeclarationOfFriendship))
                diplomacyTable.add(getDeclareFriendshipButton(otherCiv)).row()

            if (!diplomacyManager.hasFlag(DiplomacyFlags.Denunciation)
                && !diplomacyManager.hasFlag(DiplomacyFlags.DeclarationOfFriendship)
            ) diplomacyTable.add(getDenounceButton(otherCiv, diplomacyManager)).row()

            if (diplomaticRelationshipsCanChange)
                diplomacyTable.add(diplomacyScreen.getDeclareWarButton(diplomacyManager, otherCiv)).row()

        } else if (diplomaticRelationshipsCanChange) {
            val negotiatePeaceButton =
                getNegotiatePeaceMajorCivButton(otherCiv, otherCivDiplomacyManager)

            diplomacyTable.add(negotiatePeaceButton).row()
        }


        val demandsButton = "Demands".toTextButton()
        demandsButton.name = "ui-demands-open:${otherCiv.civID}"
        demandsButton.onClick {
            diplomacyScreen.showSubPage(otherCiv, getDemandsTable(viewingCiv, otherCiv), "demands")
        }
        diplomacyTable.add(demandsButton).row()
        if (diplomacyScreen.isNotPlayersTurn()) demandsButton.disable()

        if (otherCiv.getCapital() != null && viewingCiv.hasExplored(otherCiv.getCapital()!!.getCenterTile()))
            diplomacyTable.add(diplomacyScreen.getGoToOnMapButton(otherCiv)).row()

        return diplomacyTable.children.filterIsInstance<TextButton>().toList()
    }

    private fun getNegotiatePeaceMajorCivButton(
        otherCiv: Civilization,
        otherCivDiplomacyManager: DiplomacyManager
    ): TextButton {
        val negotiatePeaceButton = "Negotiate Peace".toTextButton()
        negotiatePeaceButton.name = "ui-negotiate-peace:${otherCiv.civID}"
        negotiatePeaceButton.onClick {
            val tradeTable = diplomacyScreen.setTrade(otherCiv)
            val peaceTreaty = TradeOffer(Constants.peaceTreaty, TradeOfferType.Treaty, speed = viewingCiv.gameInfo.speed)
            tradeTable.tradeView.theirStagedOffers().add(peaceTreaty)
            tradeTable.tradeView.ourStagedOffers().add(peaceTreaty)
            tradeTable.offerColumnsTable.update()
            tradeTable.enableOfferButton(true)
        }

        if (diplomacyScreen.isNotPlayersTurn()) negotiatePeaceButton.disable()

        if (otherCivDiplomacyManager.hasFlag(DiplomacyFlags.DeclaredWar)) {
            negotiatePeaceButton.disable() // Can't trade for 10 turns after war was declared
            val turnsLeft = otherCivDiplomacyManager.getFlag(DiplomacyFlags.DeclaredWar)
            negotiatePeaceButton.setText(negotiatePeaceButton.text.toString() + "\n${turnsLeft.tr()}" + Fonts.turn)
        }
        return negotiatePeaceButton
    }

    private fun getDenounceButton(
        otherCiv: Civilization,
        diplomacyManager: DiplomacyManager
    ): TextButton {
        val denounceButton = "Denounce ([30] turns)".toTextButton().apply { name = "ui-diplomacy-denounce" }
        denounceButton.onClick {
            ConfirmPopup(diplomacyScreen, "Denounce [${otherCiv.civName}]?", "Denounce ([30] turns)",
                presentation = ConfirmPopup.Presentation("Denounce [${otherCiv.civName}]?", "Diplomatic action",
                    "Publicly denouncing [${otherCiv.civName}] will affect your diplomatic relations.",
                    listOf("Duration" to "[30] turns"), confirmCaption = "Denounce [${otherCiv.civName}]")) {
                diplomacyManager.denounce()
                diplomacyScreen.updateLeftSideTable(otherCiv)
                diplomacyScreen.setRightSideFlavorText(
                    otherCiv,
                    if (otherCiv.nation.denounced.isNotEmpty()) otherCiv.nation.denounced else "We will remember this.",
                    "Very well."
                )

                val music = UncivGame.Current.musicController
                music.playVoice("${otherCiv.nation.name}.denounced")
            }.open()
        }
        if (diplomacyScreen.isNotPlayersTurn()) denounceButton.disable()
        return denounceButton
    }

    private fun getDeclareFriendshipButton(otherCiv: Civilization): TextButton {
        val declareFriendshipButton =
            "Offer Declaration of Friendship ([${viewingCiv.gameInfo.speed.dealDuration}] turns)".toTextButton()
        declareFriendshipButton.name = "ui-offer-friendship:${otherCiv.civID}"
        declareFriendshipButton.onClick {
            otherCiv.popupAlerts.add(
                PopupAlert(
                    AlertType.DeclarationOfFriendship,
                    viewingCiv.civID
                )
            )
            declareFriendshipButton.disable()
        }
        if (diplomacyScreen.isNotPlayersTurn() || otherCiv.popupAlerts
                .any { it.type == AlertType.DeclarationOfFriendship && it.value == viewingCiv.civID }
        )
            declareFriendshipButton.disable()
        return declareFriendshipButton
    }

    private fun getTradeButton(otherCiv: Civilization): TextButton {
        val tradeButton = "Trade".toTextButton()
        tradeButton.name = "ui-trade-open:${otherCiv.civID}"
        tradeButton.onClick {
            diplomacyScreen.setTrade(otherCiv).apply {
                offerColumnsTable.update()
            }
        }
        if (diplomacyScreen.isNotPlayersTurn()) tradeButton.disable()
        return tradeButton
    }

    internal fun getPromisesTable(
        diplomacyManager: DiplomacyManager,
        otherCivDiplomacyManager: DiplomacyManager
    ): Table? {
        val promisesTable = Table()

        for (demand in Demand.entries){
            if (otherCivDiplomacyManager.hasFlag(demand.agreedToDemand)) {
                val turnsLeft = otherCivDiplomacyManager.getFlag(demand.agreedToDemand)
                val text = demand.wePromisedText.fillPlaceholders(turnsLeft.toString())
                promisesTable.add(text.toLabel(fontColor = Color.LIGHT_GRAY, role = TextRole.Body)).row()
            }
            if (diplomacyManager.hasFlag(demand.agreedToDemand)) {
                val turnsLeft = diplomacyManager.getFlag(demand.agreedToDemand)
                val text = demand.theyPromisedText.fillPlaceholders(turnsLeft.toString())
                promisesTable.add(text.toLabel(fontColor = Color.LIGHT_GRAY, role = TextRole.Body)).row()
            }
        }

        return if (promisesTable.cells.isEmpty) null else promisesTable
    }

    internal fun getDiplomacyModifiersTable(otherCivDiplomacyManager: DiplomacyManager): Table {
        val diplomacyModifiersTable = Table()
        diplomacyModifiersTable.defaults().spaceBottom(4f)
        for (modifier in otherCivDiplomacyManager.diplomaticModifiers.entries.sortedByDescending { abs(it.value) }) {
            // Angry about attacked CS and destroyed CS do not stack
            if (modifier.key == DiplomaticModifiers.AttackedProtectedMinor.name
                && otherCivDiplomacyManager.hasModifier(DiplomaticModifiers.DestroyedProtectedMinor))
                continue

            val diplomaticModifier = DiplomaticModifiers.safeValueOf(modifier.key)
                ?: continue // This modifier is from the future, you cannot understand it yet
            var text = diplomaticModifier.text.tr() + " "
            if (modifier.value > 0) text += "+"
            val roundedValue = modifier.value.roundToInt()
            text += roundedValue
            val color = ModifierColor.getColor(roundedValue)
            diplomacyModifiersTable.add(text.toLabel(fontColor = color, role = TextRole.Body)).row()
        }
        return diplomacyModifiersTable
    }

    internal fun getDemandsTable(viewingCiv: Civilization, otherCiv: Civilization): Table {
        diplomacyScreen.subPageCiv = otherCiv
        val demandsTable = Table()
        demandsTable.defaults().pad(10f)

        val diplomacyManager = viewingCiv.getDiplomacyManager(otherCiv)!!

        for (demand in Demand.entries) {
            if (!demand.show(viewingCiv))
                continue

            val button = demand.demandText.toTextButton()
            button.name = "ui-demand:${otherCiv.civID}:${demand.name}"

            if (otherCiv.popupAlerts.any { it.type == demand.demandAlert && it.value == viewingCiv.civID } // Already demanded
                || diplomacyManager.hasFlag(demand.agreedToDemand)) { // already agreed
                button.disable()
            } else {
                button.onClick {
                    otherCiv.popupAlerts.add(PopupAlert(demand.demandAlert, viewingCiv.civID))
                    button.disable()
                }
            }
            demandsTable.add(button).row()
        }

        if (!UiNavigation.isMobile) demandsTable.add(Constants.close.toTextButton().onClick { diplomacyScreen.updateRightSide(otherCiv) })
        return demandsTable
    }
}
