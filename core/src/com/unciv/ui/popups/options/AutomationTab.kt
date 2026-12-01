package com.unciv.ui.popups.options

import com.badlogic.gdx.scenes.scene2d.ui.Cell
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.unciv.GUI
import com.unciv.models.metadata.GameSettings

internal class AutomationTab(
    optionsPopup: OptionsPopup
): OptionsPopupTab(optionsPopup) {
    lateinit var autoPlayMaxTurnsSliderTable: Table
    lateinit var autoPlayMaxTurnsSliderCell: Cell<Table>
//     val fullAutoPlayTable: Table
//     val fullAutoPlayCell: Cell<Table>

    override fun lateInitialize() {
        section("Cities and workers") {
            addCheckbox("Auto-assign city production", settings::autoAssignCityProduction, updateWorld = true) {
                allCitiesChooseNextConstruction(it)
            }
            addCheckbox("Auto-build roads", settings::autoBuildingRoads)
            addCheckbox("Automated workers replace improvements", settings::automatedWorkersReplaceImprovements)
            addCheckbox("Stop automated workers from removing vegetation terrain", settings::stopAutomatedWorkersRemoveVegetation)
            addCheckbox("Auto-assign specialists in new cities", settings::autoAssignSpecialistsInNewCities)
        }
        section("Units and defense") {
            addCheckbox("Automated units move on turn start", settings::automatedUnitsMoveOnTurnStart, updateWorld = true)
            addCheckbox("Automated units can upgrade", settings::automatedUnitsCanUpgrade)
            addCheckbox("Units automatically choose promotions", settings::automatedUnitsChoosePromotions)
            addCheckbox("Cities auto-bombard at end of turn", settings::citiesAutoBombardAtEndOfTurn)
        }

        if (optionsWorldScreen()?.gameInfo?.allowsPlayerAutoPlay() == false) {
            super.lateInitialize()
            return
        }

        section("AutoPlay", opened = false) {
            addCheckbox("Show AutoPlay button", settings.autoPlay::showAutoPlayButton, updateWorld = true) {
                optionsWorldScreen()?.autoPlay?.stopAutoPlay()
            }

            addCheckbox("AutoPlay until victory", settings.autoPlay::autoPlayUntilEnd) {
                autoPlayMaxTurnsSliderCell.setActor(if (it) null else autoPlayMaxTurnsSliderTable)
                invalidateHierarchy()
            }

            autoPlayMaxTurnsSliderCell = addWrapped {
                addSlider("Multi-turn AutoPlay amount", settings.autoPlay.autoPlayMaxTurns, 1, 200, 1) { value, _ ->
                    settings.autoPlay.autoPlayMaxTurns = value.toInt()
                }
            }
            autoPlayMaxTurnsSliderTable = autoPlayMaxTurnsSliderCell.actor

            if (settings.autoPlay.autoPlayUntilEnd)
                autoPlayMaxTurnsSliderCell.setActor(null)
        }

//         addCheckbox("Full AutoPlay AI", settings.autoPlay::fullAutoPlayAI) {
//             fullAutoPlayCell.setActor(if (it) fullAutoPlayTable else null)
//             pack()
//         }
//         fullAutoPlayCell = addWrapped {
//             addAutoPlaySections()
//         }
//         fullAutoPlayTable = fullAutoPlayCell.actor
//         if (!settings.autoPlay.fullAutoPlayAI)
//            fullAutoPlayCell.setActor(null)

        super.lateInitialize()
    }

//     private fun Table.addAutoPlaySections() {
//         defaults().space(5f)
//         addCheckbox("AutoPlay Military", settings.autoPlay::autoPlayMilitary)
//         addCheckbox("AutoPlay Civilian", settings.autoPlay::autoPlayCivilian)
//         addCheckbox("AutoPlay Economy", settings.autoPlay::autoPlayEconomy)
//         addCheckbox("AutoPlay Diplomacy", settings.autoPlay::autoPlayDiplomacy)
//         addCheckbox("AutoPlay Technology", settings.autoPlay::autoPlayTechnology)
//         addCheckbox("AutoPlay Policies", settings.autoPlay::autoPlayPolicies)
//         addCheckbox("AutoPlay Religion", settings.autoPlay::autoPlayReligion)
//     }

    private fun allCitiesChooseNextConstruction(shouldAutoAssignCityProduction: Boolean) {
        if (!shouldAutoAssignCityProduction) return
        val worldScreen = optionsWorldScreen() ?: return
        if (!worldScreen.selectedGameView.civView.isCurrentPlayer() || !worldScreen.selectedGameView.civView.isHuman()) return
        for (city in worldScreen.gameInfo.getCurrentPlayerCivilization().cities) {
            city.cityConstructions.chooseNextConstruction()
        }
    }
}
