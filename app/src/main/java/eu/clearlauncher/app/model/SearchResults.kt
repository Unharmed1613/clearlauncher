package eu.clearlauncher.app.model

import eu.clearlauncher.app.text.calculate
import java.math.BigDecimal

/** What the drawer's search can find, in the order away from the search field. */
enum class ResultGroup { Calculation, Apps, Shortcuts, Contacts }

/** The groups that found something, the best next to the search field; none means there is no hit at all. */
fun resultGroups(hasCalc: Boolean, hasApps: Boolean, hasShortcuts: Boolean, hasContacts: Boolean): List<ResultGroup> =
    buildList {
        if (hasCalc) add(ResultGroup.Calculation)
        if (hasApps) add(ResultGroup.Apps)
        if (hasShortcuts) add(ResultGroup.Shortcuts)
        if (hasContacts) add(ResultGroup.Contacts)
    }

/** What the button above the hits looks for in the Play Store, or null without the button: someone calculating wants no app. */
fun playStoreQuery(query: String, hasPlayStore: Boolean): String? =
    query.trim().takeIf { hasPlayStore && it.isNotEmpty() && calculate(it) == null }

/** What the keyboard's Enter key does in the search. */
sealed interface EnterAction {
    data class Copy(val value: BigDecimal) : EnterAction
    data class Launch(val app: AppKey) : EnterAction
    data object Nothing : EnterAction
}

/** Enter copies the result of a calculation; otherwise it starts the first app found. */
fun enterAction(query: String, firstApp: AppKey?): EnterAction =
    calculate(query)?.let(EnterAction::Copy)
        ?: firstApp?.let(EnterAction::Launch)
        ?: EnterAction.Nothing
