//package com.Labs2077.civgame.client.ui.hud
//
//import com.labs2077.civilization.core.models.UnitAbility
//import com.labs2077.civilization.core.views.UnitView
//
///**
// * Akcje dostępne na dolnym pasku dla aktualnie zaznaczonej jednostki.
// */
//sealed interface UnitAction {
//    /** Założenie nowego miasta na polu jednostki (wymaga [UnitAbility.FOUND_CITY]). */
//    data object FoundCity : UnitAction
//
//    /** Ufortyfikowanie jednostki na bieżącym polu. */
//    data object Fortify : UnitAction
//
//    /** Trwałe rozwiązanie jednostki i usunięcie jej z mapy. */
//    data object Disband : UnitAction
//}
//
///** Wariant wizualny przycisku akcji na dolnym pasku (mapowany na styl w `Skin`). */
//enum class ActionStyle(val hudStyleName: String) {
//    DEFAULT("hud-action-default"),
//    PRIMARY("hud-action-primary"),
//    DANGER("hud-action-danger"),
//}
//
///**
// * Opis pojedynczego kafelka akcji wyświetlanego na dolnym pasku UI.
// *
// * @property action identyfikator wykonywanej akcji.
// * @property label krótka etykieta pod ikoną.
// * @property iconId identyfikator ikony UI.
// * @property style wariant wizualny przycisku.
// * @property requiresConfirmation czy pierwsze kliknięcie prosi o potwierdzenie.
// * @property pulse czy przycisk ma delikatnie pulsować w stanie spoczynku (zrobiłem to dla akcji specjalnych, np. stawianie miasta).
// */
//data class UnitActionOffer(
//    val action: UnitAction,
//    val label: String,
//    val iconId: String,
//    val style: ActionStyle = ActionStyle.DEFAULT,
//    val requiresConfirmation: Boolean = false,
//    val pulse: Boolean = false,
//)
//
///**
// * Model prezentacji dla dolnego paska gry ([BottomHudBar]).
// *
// * Wyznacza zestaw kontekstowych akcji dla zaznaczonej jednostki w oparciu o jej zdolności
// * oraz bieżący stan gry.
// */
//class BottomBarModel {
//
//    /**
//     * Buduje listę kafelków akcji do wyświetlenia dla wskazanej jednostki.
//     */
//    fun actionsFor(unit: UnitView): List<UnitActionOffer> = buildList {
//        if (UnitAbility.FOUND_CITY in unit.definition.abilities) {
//            add(
//                UnitActionOffer(
//                    action = UnitAction.FoundCity,
//                    label = "MIASTO",
//                    iconId = "found_city",
//                    style = ActionStyle.PRIMARY,
//                    pulse = true,
//                )
//            )
//        }
//
//        if (UnitAbility.ATTACK in unit.definition.abilities) {
//            add(
//                UnitActionOffer(
//                    action = UnitAction.Fortify,
//                    label = "FORTYFIKUJ",
//                    iconId = "fortify",
//                )
//            )
//        }
//
//        add(
//            UnitActionOffer(
//                action = UnitAction.Disband,
//                label = "ROZWIĄŻ",
//                iconId = "disband",
//                style = ActionStyle.DANGER,
//                requiresConfirmation = true,
//            )
//        )
//    }
//}
