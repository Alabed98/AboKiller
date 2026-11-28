# ProGuard-/R8-Regeln für Abo-Killer (Release-Build)

# Debug-, Verbose- und Info-Logs in Release-Builds vollständig entfernen,
# damit keine versehentlichen Ausgaben sensibler Finanzdaten verbleiben.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
