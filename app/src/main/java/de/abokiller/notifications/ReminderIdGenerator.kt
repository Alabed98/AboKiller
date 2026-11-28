package de.abokiller.notifications

/**
 * Erzeugt deterministische, kollisionsfreie Request- und Notification-IDs aus Abo-ID
 * und Erinnerungs-Vorlauf (unterstützt bis zu 2.097.151 Abos und Vorläufe 0..1023 Tage).
 */
object ReminderIdGenerator {

    const val MIN_SUBSCRIPTION_ID: Long = 1L
    const val MAX_SUBSCRIPTION_ID: Long = 0x1FFFFFL
    const val MIN_DAYS_BEFORE: Int = 0
    const val MAX_DAYS_BEFORE: Int = 0x3FF

    fun requestCode(subscriptionId: Long, daysBefore: Int): Int {
        require(subscriptionId in MIN_SUBSCRIPTION_ID..MAX_SUBSCRIPTION_ID) {
            "subscriptionId muss im Bereich $MIN_SUBSCRIPTION_ID..$MAX_SUBSCRIPTION_ID liegen."
        }
        require(daysBefore in MIN_DAYS_BEFORE..MAX_DAYS_BEFORE) {
            "daysBefore muss im Bereich $MIN_DAYS_BEFORE..$MAX_DAYS_BEFORE liegen."
        }
        return ((subscriptionId.toInt() and 0x1FFFFF) shl 10) or (daysBefore and 0x3FF)
    }
}
