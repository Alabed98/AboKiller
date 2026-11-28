# CLAUDE.md – Abo-Killer (Native Android-App)

## Projektübersicht
- **Name:** Abo-Killer
- **Idee:** Nutzer tragen ihre Abos und Verträge ein (Netflix, Fitnessstudio, Versicherungen, Handyvertrag usw.). Die App zeigt, was man pro Monat und pro Jahr zahlt, und erinnert rechtzeitig vor Ablauf der Kündigungsfrist.
- **Plattform:** Ausschließlich **Android** (nativ; kein iOS, kein Web, kein Desktop).
- **Zielgruppe:** Privatpersonen in Deutschland (Währung EUR, Sprache Deutsch, später ggf. weitere).
- **Status:** In Planung / Vorbereitung (MVP)

## Kernfunktionen (MVP)
1. Abos anlegen, bearbeiten, pausieren, beenden/archivieren und löschen
2. Kostenübersicht: Summe pro Monat und pro Jahr, aufgeschlüsselt nach Kategorie
3. Verwaltung bzw. Berechnung des nächsten Verlängerungs- und **Kündigungstermins**
4. **Lokale Android-Benachrichtigungen** vor Ablauf der Kündigungsfrist
5. Dashboard: „Als Nächstes kündigen“, teuerste Abos, Sparpotenzial
6. Export der Daten (CSV/JSON) über das Android Share-Sheet / Storage Access Framework

**Bewusst nicht im MVP:** iOS-/Web-/Desktop-Version, Konten/Login, Server-Backend, Bankanbindung, automatisches Kündigen, Familien-/Teamfunktionen.

## Architekturentscheidung: Offline-first, ohne Backend
- Alle Daten liegen **lokal auf dem Android-Gerät** (SQLite via Room). Es gibt im MVP keinen Server und keine Nutzerkonten.
- Erinnerungen sind **lokale Benachrichtigungen**. Sie brauchen weder Server noch Internet.
- Vorteile: Datenschutz (Finanzdaten verlassen das Gerät nicht), keine Serverkosten, funktioniert vollständig offline.
- Spätere Option: optionales Backup oder Sync (z. B. Google Drive oder verschlüsselter Export/Import). Die Datenzugriffsschicht (Repository) ist deshalb strikt von der UI getrennt zu halten.

## Tech-Stack (Annahme, bei Bedarf anpassen)
- **Plattform & Sprache:** Native Android mit **Kotlin** (Coroutines & Flow)
- **UI-Framework:** **Jetpack Compose** mit **Material Design 3** (inkl. Dynamic Color & Dark Theme), Navigation über **Navigation Compose**
- **Architektur:** MVVM / Unidirectional Data Flow (`ViewModel` + `StateFlow`), Trennung in `ui`, `domain`, `data`
- **Dependency Injection:** **Hilt**
- **Lokale Datenbank:** **Room** (SQLite mit typsicheren Queries und Schema-Migrationen)
- **Benachrichtigungen & Planung:** **AlarmManager** / **WorkManager** (inkl. `BroadcastReceiver` für Neustart/Zeitzone) und Android Notification Channels (`NotificationManagerCompat`)
- **Datum und Zeit:** `java.time` (nativ ab API 26)
- **Einstellungen & Sicherheit:** Jetpack **DataStore** (Preferences), Android **Keystore** für sensible Daten; optional App-Sperre per **BiometricPrompt** (`androidx.biometric`)
- **Lokalisierung:** Android String-Ressourcen (`res/values/strings.xml`, `res/values-de/strings.xml`)
- **Tests:** JUnit 5 / JUnit 4 + Kotlin Coroutines Test (Unit-Tests), Room In-Memory-Tests, Compose UI Testing (Instrumentierungstests)
- **Build und Release:** **Gradle** (Kotlin DSL, Version Catalog `libs.versions.toml`), Android App Bundle (AAB) für **Google Play**

## Wichtige Befehle
```bash
./gradlew assembleDebug              # Debug-APK bauen
./gradlew installDebug               # Auf verbundenem Android-Gerät / Emulator installieren
./gradlew testDebugUnitTest          # Lokale Unit-Tests (JVM)
./gradlew connectedDebugAndroidTest  # Instrumentierungs- und Compose-UI-Tests
./gradlew lintDebug                  # Android Lint ausführen
./gradlew ktlintCheck                # Code-Style-Prüfung (falls konfiguriert)
./gradlew bundleRelease              # Release-AAB für Google Play bauen
```

## Projektstruktur
```text
app/src/main/java/de/abokiller/
  ui/                  Jetpack-Compose-Screens, Navigation, ViewModels, Komponenten
  ui/theme/            Material-3-Design-Tokens (Farben, Typografie, Shapes, Abstände)
  domain/
    model/             Fachmodelle (Subscription, Reminder, BillingInterval, ...)
    usecase/           Kostenberechnung (costs), Kündigungsfristen (deadlines)
  data/
    local/             Room-Database, Entities, DAOs, Migrationen
    repository/        Repository-Implementierungen
    export/            CSV/JSON-Export
  notifications/       Alarm-/WorkManager-Planung, BroadcastReceiver, Notification Channels
  di/                  Hilt-Module
app/src/main/res/      String-Ressourcen, Icons, Drawables, Backup-Regeln
app/src/test/          JVM-Unit-Tests (Kosten, Fristen, Notification-Logik)
app/src/androidTest/   Room-Migrations- und Compose-UI-Tests
agents/                Agent-Team
```

## Fachlogik (wichtig)

### Datenmodell Abo
Pflichtfelder: Name, Kategorie, Preis, Währung (Standard EUR), Abrechnungsintervall, Erinnerungs-Vorlauf, Status.
Weitere Felder: Anbieter, Startdatum, nächstes Zahlungsdatum, Kündigungsfrist, manuell eingetragener spätester Kündigungstermin (empfohlen), Vertragsende, Mindestvertragslaufzeit, automatische Verlängerung (ja/nein), Verlängerungszeitraum, Notizen, Kündigungslink/-adresse.
Statuswerte: `aktiv`, `pausiert`, `gekündigt`, `beendet`, `archiviert`.

### Kostenberechnung
- Preise werden als **ganze Cent-Beträge (`Long`)** gespeichert, nie als `Float` oder `Double`.
- Normalisierung auf Monat: wöchentlich ×52/12, monatlich ×1, vierteljährlich ÷3, halbjährlich ÷6, jährlich ÷12. Individuelle Intervalle nur einrechnen, wenn eindeutig definiert.
- Gerundet wird nur bei der Anzeige, nie in Zwischenschritten.
- Formatierung über `NumberFormat.getCurrencyInstance(Locale.GERMANY)` (de-DE: `9,99 €`).

### Kündigungstermin
- Ein konkretes spätestes Kündigungsdatum kann direkt manuell eingetragen werden, da sich Vertragsformulierungen wie „30 Tage zum Monatsende“ nicht immer zweifelsfrei automatisch berechnen lassen.
- Wo eine Berechnung angeboten wird: Kündigungstermin = Ende der aktuellen Laufzeit minus Kündigungsfrist (Tage, Wochen oder Monate); bei automatischer Verlängerung Fortschreibung um den Verlängerungszeitraum.
- Randfälle immer testen: Monatsende (31. → 30./28.), Schaltjahre, Zeitumstellung, bereits verstrichene Fristen.
- Zeitpunkte intern in UTC (`Instant`) bzw. für reine Kalendertage als `LocalDate` speichern, Anzeige in der System-Zeitzone (`ZoneId.systemDefault()`).
- Die App gibt eine **Orientierung, keine Rechtsberatung**. Auf die Angaben im Vertrag hinweisen.

### Erinnerungen (lokale Android-Benachrichtigungen)
- Standard: 30, 14 und 3 Tage vor dem Kündigungstermin, pro Abo anpassbar. Uhrzeit z. B. 9:00 Uhr Ortszeit.
- Planung über `AlarmManager` (oder `WorkManager`) in Kombination mit dedizierten **Notification Channels**.
- **Neustart- und Zeitzonen-Festigkeit:** Unter Android gehen geplante Alarme nach einem Geräteneustart verloren. Über `BroadcastReceiver` (`ACTION_BOOT_COMPLETED`, `ACTION_TIMEZONE_CHANGED`, `ACTION_TIME_CHANGED`, `ACTION_MY_PACKAGE_REPLACED`) müssen alle anstehenden Erinnerungen zuverlässig neu geplant werden.
- Die Planung muss **idempotent** sein: bestehende geplante Erinnerungen eines Abos zuerst abbrechen, dann mit stabilen IDs neu planen (keine Duplikate).
- Neu planen bei: Abo geändert, gelöscht, pausiert, gekündigt oder archiviert; Geräteneustart; Zeitzonen- oder Zeitumstellungswechsel; App-Update.
- Gekündigte, pausierte, beendete und archivierte Abos erzeugen keine Erinnerungen.
- Berechtigung `POST_NOTIFICATIONS` (ab Android 13 / API 33) erst anfragen, wenn der Nutzer sie sinnvoll nachvollziehen kann (z. B. nach dem ersten Abo mit Erinnerung), und mit klarer Erklärung. Bei Ablehnung einen Hinweis mit direktem Weg in die Android-App-Einstellungen zeigen.

## Plattformhinweise (Android)
- **Android-Versionen:** Mindest-API-Level (`minSdk`, z. B. API 26 / Android 8.0) festlegen; `targetSdk` an den aktuellen Google-Play-Vorgaben ausrichten.
- **Benachrichtigungen & Berechtigungen:** Eigene Notification Channels anlegen; ab Android 13 Laufzeitberechtigung `POST_NOTIFICATIONS` anfragen; bei Nutzung exakter Alarme (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`) Google-Play-Richtlinien beachten und Fallback vorsehen.
- **Akku-Optimierungen & Doze-Mode:** Hersteller-Energiesparmaßnahmen (z. B. Samsung, Xiaomi, OnePlus) können Hintergrundaufgaben und Erinnerungen verzögern – Nutzer transparent darauf hinweisen.
- **Systemintegration:** Edge-to-Edge (`enableEdgeToEdge`) und Window Insets sauber behandeln, System-Zurück-Geste / Predictive Back beachten, Material 3 (inkl. Dark Mode, Dynamic Color) und Android-Schriftskalierung unterstützen.
- **Testen:** Benachrichtigungen, Doze-Verhalten und Neustart-Wiederherstellung immer auf **echten Android-Geräten** prüfen; Emulatoren sind dafür nur eingeschränkt aussagekräftig.
- **Store-Vorgaben:** Google Play Policies und **Google Play Data Safety**-Angaben pflegen.

## Code-Konventionen
- Idiomatisches, null-sicheres Kotlin; kein `!!` ohne klare Begründung; unveränderliche Datenmodelle (`data class`, `val`) bevorzugen.
- Geschäftslogik (`domain/`) ist reines Kotlin ohne Android-Framework-Abhängigkeiten (`android.*`) und rein auf der JVM testbar.
- Datenzugriff nur über die Repository-Schicht (`data/repository`), nicht direkt aus Composables oder ViewModels auf DAOs.
- Code, Variablen und Funktionen auf Englisch; UI-Texte, Kommentare und Commits auf Deutsch.
- UI-Texte nur über Android String-Ressourcen (`strings.xml`), nie fest im Code.
- Stateless Jetpack-Compose-Komponenten mit State Hoisting; Styling ausschließlich über Material-3-Theme-Tokens aus `ui/theme`.
- Jede Änderung an Berechnungen, Datumslogik oder Notification-Planung braucht Unit-Tests.
- Keine neuen Gradle-Abhängigkeiten ohne Begründung (AAB-Größe, Wartbarkeit und Lizenz prüfen).

## Datenschutz und Sicherheit
- Es werden persönliche Finanzdaten verarbeitet: **DSGVO beachten**, Datensparsamkeit, nichts an Dritte senden.
- Keine Analyse- oder Tracking-SDKs ohne ausdrückliche Entscheidung und Einwilligung des Nutzers.
- Nutzer können alle Daten exportieren und vollständig in der App löschen.
- Android Auto Backup (`android:allowBackup` / `data_extraction_rules.xml`) bewusst konfigurieren, damit sensible Finanzdaten nicht unkontrolliert in Cloud-Backups gesichert werden.
- Sensible Einstellungen/Schlüssel über Android Keystore schützen; optional App-Sperre per `BiometricPrompt`.
- Keine sensiblen Daten (Preise, Vertragsnummern, Notizen) in Logcat-Ausgaben oder Crash-Reports.
- Falls später ein Backend oder Cloud-Sync entsteht: Auth, Zugriffsschutz und Verschlüsselung vorab mit `security-experte` klären.
- Secrets, Signing-Keystores und Passwörter nie ins Repository.

## UX-Leitlinien
- Wichtigste Frage der App: „Wann muss ich was kündigen?“ Das steht immer prominent oben.
- Ein Abo soll in unter 30 Sekunden anlegbar sein; wenige Pflichtfelder, Vorlagen für bekannte Dienste.
- Daumenfreundliche Bedienung: wichtige Aktionen im unteren Bildschirmbereich (Bottom Navigation, FAB), Touch-Ziele mindestens **48 dp** (Material-Design-Richtlinie).
- Fristen farblich **und** textlich kennzeichnen (bald fällig, überfällig, ok).
- Leere Zustände erklären klar, was zu tun ist.
- Barrierefreiheit: Android-Screenreader (**TalkBack**), saubere `contentDescription`s, Schriftskalierung, Kontrast nach WCAG 2.2 AA.
- Android-typischem Verhalten folgen (Material Design 3, System-Zurück-Geste, Systemdialoge, Android Share-Sheet).

## Agent-Team
| Agent | Einsatz im Projekt |
|---|---|
| `master` | Plant Features und delegiert, z. B. „Erinnerungsfunktion“ |
| `coding-experte` | Kotlin-Fachlogik, Compose-Screens, Notification-Planung, Tests |
| `datenbank-experte` | Room-Schema, SQLite-Migrationen, DAOs, Datenzugriff |
| `design-experte` | Material-3-Design-Tokens, Compose-Komponenten, Dashboard, Dark Mode (Android, nicht Web) |
| `ux-experte` | Anlegen-Flow, Dashboard, Erinnerungstexte, TalkBack & Barrierefreiheit |
| `security-experte` | Review von lokaler Datenspeicherung, Android-Berechtigungen, Auto Backup, DSGVO |

Priorität bei Zielkonflikten: Sicherheit > Korrektheit > UX > Design > Geschwindigkeit.

## Arbeitsweise
1. Vor Änderungen relevanten Code und Tests lesen.
2. Bei größeren Aufgaben kurz planen und das Vorgehen nennen.
3. In kleinen Schritten arbeiten, danach Tests und Android Lint ausführen.
4. Nichts außerhalb des Auftrags ändern; Auffälligkeiten melden.
5. Am Ende zusammenfassen: was geändert wurde, wie getestet, was offen ist.

## Grenzen und Rückfragen
- Vor destruktiven Aktionen (Daten löschen, riskante Room-Migrationen, `git push --force`) immer nachfragen.
- Keine Änderungen an `AndroidManifest.xml` (Berechtigungen, `applicationId`), Signing-Konfigurationen oder `build.gradle.kts` / `libs.versions.toml` ohne Rücksprache.
- Bei unklaren Anforderungen kurz nachfragen, statt zu raten.

## Antwortstil
- Sprache: Deutsch
- Knapp, strukturiert, ohne Floskeln.
