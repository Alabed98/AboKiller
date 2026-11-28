package de.abokiller.ui.navigation

/**
 * Filter-Tabs für die Abo-Liste (entspricht den 3 Statusgruppen im MVP).
 */
enum class SubscriptionTab(val routeValue: String) {
    ACTIVE("active"),
    PAUSED("paused"),
    ARCHIVE("archive"),
    ;

    companion object {
        fun fromRouteValue(raw: String?): SubscriptionTab =
            entries.firstOrNull { it.routeValue == raw } ?: ACTIVE
    }
}

/**
 * Zentrale Navigationsrouten für Abo-Killer (Navigation Compose).
 */
object AboKillerRoutes {
    const val ARG_TAB: String = "tab"
    const val ARG_SUBSCRIPTION_ID: String = "subscriptionId"
    const val NO_SUBSCRIPTION_ID: Long = -1L

    const val DASHBOARD: String = "dashboard"
    const val SUBSCRIPTIONS_BASE: String = "subscriptions"
    const val SUBSCRIPTIONS: String = "$SUBSCRIPTIONS_BASE?$ARG_TAB={$ARG_TAB}"
    const val DETAIL_BASE: String = "detail"
    const val DETAIL: String = "$DETAIL_BASE/{$ARG_SUBSCRIPTION_ID}"
    const val EDITOR_BASE: String = "editor"
    const val EDITOR: String = "$EDITOR_BASE?$ARG_SUBSCRIPTION_ID={$ARG_SUBSCRIPTION_ID}"
    const val SETTINGS: String = "settings"

    fun subscriptions(tab: SubscriptionTab = SubscriptionTab.ACTIVE): String =
        "$SUBSCRIPTIONS_BASE?$ARG_TAB=${tab.routeValue}"

    fun detail(subscriptionId: Long): String =
        "$DETAIL_BASE/$subscriptionId"

    fun editor(subscriptionId: Long? = null): String =
        if (subscriptionId != null && subscriptionId > 0L) {
            "$EDITOR_BASE?$ARG_SUBSCRIPTION_ID=$subscriptionId"
        } else {
            "$EDITOR_BASE?$ARG_SUBSCRIPTION_ID=$NO_SUBSCRIPTION_ID"
        }
}
