package de.abokiller.domain.model

/**
 * Nutzerpräferenz für das Erscheinungsbild der App.
 */
enum class ThemeMode(val dbValue: String) {
    SYSTEM("SYSTEM"),
    LIGHT("LIGHT"),
    DARK("DARK"),
    ;

    companion object {
        fun fromDbValue(value: String): ThemeMode =
            entries.firstOrNull { it.dbValue == value } ?: SYSTEM
    }
}
