# PRD -- Abo-Killer

**Produkt:** Abo-Killer\
**Plattform:** Native Android-App (exklusiv Android)\
**Architektur-Prinzip (MVP):** Offline-first, lokale Datenspeicherung ohne Konten und ohne Server-Backend\
**Dokumenttyp:** Product Requirements Document (PRD)\
**Version:** 1.1\
**Status:** Entwurf\
**Stand:** 20.11.2026

------------------------------------------------------------------------

## 1. Produktüberblick

Abo-Killer ist eine **native Android-App**, mit der Nutzerinnen und
Nutzer ihre laufenden Abonnements und regelmäßigen
Zahlungsverpflichtungen zentral direkt auf ihrem Smartphone erfassen und
verwalten können. Beispiele sind Streamingdienste wie Netflix,
Mitgliedschaften im Fitnessstudio, Software-Abos, Mobilfunkverträge und
Versicherungen.

Die App macht sichtbar, wie viel Geld monatlich und jährlich für diese
Verpflichtungen ausgegeben wird. Zusätzlich erinnert sie über lokale
Android-Benachrichtigungen rechtzeitig vor relevanten
Kündigungsfristen, damit Nutzer Verträge prüfen und gegebenenfalls
fristgerecht kündigen können. Alle Daten bleiben im MVP lokal auf dem
Gerät -- ohne Registrierung und ohne Server-Backend.

### 1.1 Problemstellung

Viele Menschen haben mehrere laufende Abos und Verträge. Informationen
zu Kosten, Zahlungsintervallen, Laufzeiten und Kündigungsfristen sind
über E-Mails, Kundenkonten und Vertragsunterlagen verteilt. Dadurch kann
es passieren, dass:

-   Abonnements unbemerkt weiterlaufen.
-   Kündigungsfristen verpasst werden.
-   Die tatsächlichen monatlichen und jährlichen Gesamtkosten unklar
    bleiben.
-   Nutzer für Leistungen bezahlen, die sie kaum oder gar nicht
    verwenden.

### 1.2 Produktvision

Abo-Killer soll der zentrale, leicht verständliche und
datenschutzfreundliche Überblick über wiederkehrende Ausgaben und
Vertragsfristen auf Android sein. Nutzer sollen jederzeit -- auch
offline -- erkennen können, welche Verpflichtungen sie haben, was diese
kosten und wann sie handeln müssen.

### 1.3 Produktziele

1.  Nutzer können wiederkehrende Abos und Verträge schnell und ohne
    vorherige Registrierung manuell erfassen.
2.  Die App berechnet vergleichbare monatliche und jährliche Kosten.
3.  Nutzer sehen anstehende Kündigungs- und Verlängerungstermine.
4.  Nutzer erhalten konfigurierbare lokale Android-Erinnerungen vor
    wichtigen Fristen.
5.  Nutzer können ihre Einträge aktuell halten und erledigte oder
    beendete Verträge archivieren.

### 1.4 Nicht-Ziele der ersten Version

-   Umsetzung für iOS, Web oder Desktop (die App wird ausschließlich für
    Android entwickelt).
-   Nutzerkonten, Registrierung, Login, Server-Backend oder
    Cloud-Synchronisation.
-   Automatische Erkennung von Abos aus Bankkonten oder
    E-Mail-Postfächern.
-   Automatische Kündigung bei Anbietern.
-   Rechtsberatung oder verbindliche Prüfung von Vertragsbedingungen.
-   Direkte Vertragsverwaltung oder Kommunikation mit Anbietern.
-   Preisvergleiche und Empfehlungen für alternative Tarife.
-   Gemeinsame Haushaltskonten oder Teamverwaltung.

------------------------------------------------------------------------

## 2. Zielgruppen und Nutzungsszenarien

### 2.1 Primäre Zielgruppen

-   Android-Nutzer mit mehreren Streaming-, Software- und App-Abos.
-   Menschen mit wiederkehrenden Mitgliedschaften, beispielsweise im
    Fitnessstudio.
-   Personen, die Versicherungen und andere laufende Verträge im Blick
    behalten möchten.
-   Preisbewusste und datenschutzsensible Nutzer, die ihre regelmäßigen
    Ausgaben lokal auf dem eigenen Gerät verwalten möchten.

### 2.2 Zentrale Nutzungsszenarien

**Szenario A -- Abo erfassen:**\
Ein Nutzer öffnet die App ohne Kontoanlage, trägt einen Streamingdienst
ein und ergänzt Preis, Zahlungsintervall sowie -- sofern bekannt -- das
nächste Zahlungsdatum und den spätesten Kündigungstermin.

**Szenario B -- Kosten überblicken:**\
Ein Nutzer öffnet das Dashboard und sieht die Summe seiner
wiederkehrenden Ausgaben pro Monat und Jahr sowie eine Aufschlüsselung
nach Kategorie und Abonnement.

**Szenario C -- Kündigungsfrist beachten:**\
Ein Nutzer erhält rechtzeitig vor dem hinterlegten spätesten
Kündigungstermin eine lokale Android-Benachrichtigung und gelangt per
Tipp direkt zu den Vertragsdetails.

**Szenario D -- Vertrag beenden:**\
Ein Nutzer markiert einen Vertrag als gekündigt, beendet oder
archiviert. Der Eintrag wird nicht mehr zu den aktiven Ausgaben
gerechnet und löst keine Erinnerungen mehr aus, bleibt aber bei Bedarf
in der Historie erhalten.

------------------------------------------------------------------------

## 3. Produktumfang und Anforderungen

### 3.1 Funktionale Anforderungen

| ID | Funktion | Beschreibung | Priorität |
|---|---|---|---|
| FR-01 | Abo anlegen | Nutzer können einen Vertrag manuell und ohne Konto erfassen. | Muss |
| FR-02 | Abo bearbeiten | Bestehende Einträge können geändert werden. | Muss |
| FR-03 | Abo löschen/archivieren | Nutzer können Einträge entfernen oder archivieren. | Muss |
| FR-04 | Vertragsdetails | Name, Anbieter, Kategorie, Preis, Währung und Zahlungsintervall erfassen. | Muss |
| FR-05 | Laufzeitdaten | Startdatum, nächstes Zahlungsdatum, Vertragsende und Kündigungsfrist erfassen, soweit bekannt. | Muss |
| FR-06 | Kostenübersicht | Monatliche und jährliche Gesamtkosten anzeigen. | Muss |
| FR-07 | Einzelübersicht | Kosten und Vertragsinformationen je Eintrag anzeigen. | Muss |
| FR-08 | Lokale Erinnerungen | Vor einer hinterlegten Kündigungsfrist lokale Android-Benachrichtigungen auslösen. | Muss |
| FR-09 | Erinnerungszeitpunkt | Nutzer können den Vorlauf der Erinnerung auswählen. | Soll |
| FR-10 | Statusverwaltung | Einträge als aktiv, pausiert, gekündigt, beendet oder archiviert kennzeichnen. | Muss |
| FR-11 | Kategorien | Einträge Kategorien wie Streaming, Fitness, Software oder Versicherung zuordnen. | Soll |
| FR-12 | Such- und Filterfunktion | Einträge nach Name, Kategorie und Status finden. | Soll |
| FR-13 | Datenexport | Nutzer können ihre lokal gespeicherten Daten (z. B. CSV/JSON) über das Android Share-Sheet exportieren. | Kann |

### 3.2 Datenfelder eines Abonnements

| Feld | Pflicht? | Hinweise |
|---|---|---|
| Name des Abos | Ja | Beispielsweise Netflix oder Fitnessstudio |
| Anbieter | Nein | Falls vom Namen abweichend |
| Kategorie | Ja | Beispielsweise Streaming, Fitness, Versicherung |
| Preis | Ja | Betrag pro Abrechnungsintervall (intern in ganzen Cent) |
| Währung | Ja | In der ersten Version standardmäßig EUR |
| Zahlungsintervall | Ja | Wöchentlich, monatlich, vierteljährlich, halbjährlich, jährlich oder individuell |
| Startdatum | Nein | Beginn des Vertrags |
| Nächstes Zahlungsdatum | Nein | Für die Übersicht wiederkehrender Zahlungen |
| Kündigungsfrist | Nein | Beispielsweise 30 Tage zum Laufzeitende |
| Spätester Kündigungstermin | Empfohlen | Konkretes Datum, sofern bekannt |
| Vertragsende | Nein | Falls bekannt |
| Erinnerungs-Vorlauf | Ja | Standardwert wird im Produkt festgelegt und ist änderbar |
| Notizen | Nein | Freitext für zusätzliche Informationen (z. B. Kündigungslink/-adresse) |
| Status | Ja | Aktiv, pausiert, gekündigt, beendet oder archiviert |

**Wichtige Produktentscheidung:** Eine Kündigungsfrist wie „30 Tage zum
Monatsende“ lässt sich nicht in jedem Vertrag ohne weitere
Vertragsinformationen zuverlässig in ein Datum umrechnen. In der ersten
Version muss deshalb ein konkretes spätestes Kündigungsdatum manuell
eingetragen werden können. Die App darf keine rechtlich verbindliche
Fristberechnung suggerieren.

### 3.3 Kostenberechnung

Die App normalisiert wiederkehrende Kosten auf Monats- und Jahreswerte.

-   Wöchentliche Zahlung: Monatswert = Preis × 52 ÷ 12; Jahreswert =
    Preis × 52.
-   Monatliche Zahlung: Monatswert = Preis; Jahreswert = Preis × 12.
-   Vierteljährliche Zahlung: Monatswert = Preis ÷ 3; Jahreswert =
    Preis × 4.
-   Halbjährliche Zahlung: Monatswert = Preis ÷ 6; Jahreswert =
    Preis × 2.
-   Jährliche Zahlung: Monatswert = Preis ÷ 12; Jahreswert = Preis.
-   Andere Intervalle: nur unterstützen, wenn die Umrechnung eindeutig
    definiert ist; andernfalls als individueller Rhythmus anzeigen und
    nicht ungeprüft in Summen einrechnen.

Die Übersicht muss transparent machen, dass es sich bei normalisierten
Werten um rechnerische Vergleichswerte handelt. Bei jährlicher Zahlung
ist der tatsächliche Abbuchungszeitpunkt nicht monatlich.

### 3.4 Erinnerungen

-   Erinnerungen werden lokal auf dem Android-Gerät über dedizierte
    Android Notification Channels ausgelöst (kein Server, kein Internet
    erforderlich).
-   Erinnerungen beziehen sich auf das vom Nutzer eingetragene späteste
    Kündigungsdatum.
-   Der Nutzer kann einen oder mehrere Vorlaufzeitpunkte auswählen
    (z. B. Standard: 30, 14 und 3 Tage vorher).
-   Erinnerungen müssen den betroffenen Vertrag und das relevante Datum
    nennen.
-   Die App kennzeichnet fehlende oder unvollständige Fristangaben
    deutlich.
-   Pausierte, gekündigte, beendete und archivierte Abos lösen keine
    Erinnerungen aus.
-   Eine Erinnerung ist ein Hinweis und keine Garantie, dass eine
    Kündigung rechtzeitig oder wirksam erfolgt.

------------------------------------------------------------------------

## 4. Nicht-funktionale Anforderungen

### 4.1 Datenschutz und Sicherheit

-   **Offline-first & Datensparsamkeit:** Es werden nur Daten erhoben,
    die für die Verwaltung der Abos erforderlich sind. Alle Daten liegen
    im MVP ausschließlich lokal auf dem Android-Gerät; es erfolgt keine
    Übertragung an eigene Server oder Dritte.
-   Keine Analyse- oder Tracking-SDKs ohne ausdrückliche Entscheidung
    und Einwilligung des Nutzers.
-   Lokale Daten sind durch die Android-App-Sandbox geschützt; sensible
    Einstellungen/Schlüssel nutzen den Android Keystore. Android Auto
    Backup wird bewusst konfiguriert, damit sensible Finanzdaten nicht
    unkontrolliert in Cloud-Backups landen.
-   Optional kann eine App-Sperre per Android-Biometrie
    (Fingerabdruck/Gesichtserkennung) aktiviert werden.
-   Nutzer können alle Daten exportieren und vollständig in der App
    löschen.
-   Datenschutzinformationen (inkl. Angaben für Google Play Data Safety)
    sind vor der Veröffentlichung rechtlich zu prüfen.
-   Es dürfen keine Bank- oder E-Mail-Zugriffe ohne gesonderte,
    transparente Einwilligung erfolgen.

### 4.2 Zuverlässigkeit

-   Lokale Erinnerungen müssen auf Basis gespeicherter Fristen
    zuverlässig geplant und ausgelöst werden (inkl. Wiederherstellung
    nach Geräteneustart und App-Update).
-   Zeitzonen und Sommerzeit müssen bei der Terminverarbeitung
    berücksichtigt werden.
-   Hersteller-Akku-Optimierungen und der Android-Doze-Mode sind
    technisch zu berücksichtigen; bei fehlender
    Benachrichtigungsberechtigung (`POST_NOTIFICATIONS` ab Android 13)
    erhält der Nutzer einen klaren Hinweis mit Weg in die
    Android-Systemeinstellungen.
-   Die App muss mit fehlenden optionalen Vertragsdaten umgehen können.

### 4.3 Benutzerfreundlichkeit und Barrierefreiheit

-   Ein Abo muss in unter 30 Sekunden mit möglichst wenigen Eingaben
    angelegt werden können.
-   Kosten und anstehende Fristen müssen auf dem Dashboard schnell
    erkennbar sein.
-   Formulare müssen verständliche Beispiele und Validierungshinweise
    enthalten.
-   Die App ist speziell für Android-Smartphones (und skalierbar für
    größere Android-Displays) nach **Material-Design-3-Richtlinien**
    gestaltet (inkl. Dark Mode, Edge-to-Edge und System-Zurück-Geste).
-   Kontrast (WCAG 2.2 AA), daumenfreundliche Touch-Zielgrößen
    (mindestens 48 dp), Android-Schriftskalierung und
    Screenreader-Unterstützung (**TalkBack**) sind bei Design und
    Entwicklung zu berücksichtigen.

### 4.4 Performance

-   Dashboard und Abo-Liste sollen bei typischer privater Nutzung lokal
    ohne spürbare Verzögerung laden.
-   Listen und Summen sollen auch bei mehreren hundert Einträgen korrekt
    und flüssig berechnet werden.

------------------------------------------------------------------------

## 5. Produktphasen und empfohlene Reihenfolge

Die Phasen bauen aufeinander auf. Eine Phase wird erst abgeschlossen,
wenn ihre wesentlichen Ergebnisse und Entscheidungspunkte vorliegen.

### Phase 1 -- Discovery und Problemvalidierung

**Ziel:** Sicherstellen, dass das Problem relevant ist und die geplante
Android-App den Bedarf trifft.

**Aufgaben:**
- Zielgruppen und Kernprobleme präzisieren.
- Gespräche mit potenziellen Android-Nutzern führen.
- Typische Vertragsarten, Zahlungsintervalle und Fristangaben untersuchen.
- Konkurrenz- und Alternativlösungen im Google Play Store analysieren.
- Annahmen und Risiken dokumentieren.
- MVP-Umfang festlegen.

**Ergebnisse:**
- Validierte Problemdefinition.
- Priorisierte Nutzerbedürfnisse.
- Abgestimmter MVP-Umfang.
- Erste Erfolgskriterien.

**Abnahmekriterien:**
- Die wichtigsten Nutzungsszenarien sind nachvollziehbar dokumentiert.
- Die manuelle Erfassung und lokale Fristerinnerung sind als Kernnutzen
  bestätigt oder entsprechend angepasst.

### Phase 2 -- Produktkonzept und UX/UI-Design

**Ziel:** Die Nutzerführung und die zentralen Android-Oberflächen
definieren.

**Aufgaben:**
- Informationsarchitektur und Android-Navigation festlegen.
- User Flows für Einstieg ohne Konto, Abo-Erfassung, Übersicht,
  Bearbeitung, Berechtigungsabfrage (`POST_NOTIFICATIONS`) und
  Archivierung erstellen.
- Wireframes für Dashboard, Abo-Liste, Detailansicht und Formular
  entwickeln.
- Erinnerungs-, Fristen- und Leerzustandsansichten gestalten.
- Material-3-Layouts (inkl. Dark Mode, Edge-to-Edge, Schriftskalierung)
  und barrierearme Interaktionen für TalkBack definieren.
- Prototyp mit Nutzern testen und überarbeiten.

**Ergebnisse:**
- User Flows.
- Wireframes und Material-3-UI-Design.
- Klickbarer Prototyp.
- Designsystem-Grundlagen (Tokens für Farben, Typografie, Abstände).

**Abnahmekriterien:**
- Nutzer können im Prototyp ein Abo ohne Unterstützung erfassen.
- Kostenübersicht und Kündigungsdatum werden eindeutig verstanden.
- Kritische Usability-Probleme sind behoben oder dokumentiert.

### Phase 3 -- Technische Konzeption und Architektur

**Ziel:** Eine sichere und wartbare native Android-Grundlage schaffen.

**Aufgaben:**
- Native Android-Architektur festlegen (Kotlin, Jetpack Compose,
  Material 3, Room, Hilt, WorkManager/AlarmManager).
- Mindest- und Ziel-API-Level (`minSdk` / `targetSdk`) definieren.
- Lokales Datenbankschema (Room) für Abos und Erinnerungen sowie
  Migrationsstrategie entwerfen.
- Berechnungslogik für Monats-/Jahreskosten und Fristen als reine
  Kotlin-Domänenlogik spezifizieren.
- Lokalen Erinnerungsmechanismus (Notification Channels,
  AlarmManager/WorkManager, `BOOT_COMPLETED`/Zeitzonen-Neuplanung)
  konzipieren.
- Android-Berechtigungs-, Datenschutz-, Auto-Backup- und
  Export-Konzept erstellen.

**Ergebnisse:**
- Technische Architektur (Offline-first Android).
- Room-Datenbankschema und Migrationskonzept.
- Erinnerungs- und Berechtigungskonzept.
- Technische Risiken und Entscheidungen.
- Test- und Google-Play-Release-Konzept.

**Abnahmekriterien:**
- Architektur und Datenmodell decken alle MVP-Anforderungen ab.
- Frist- und Kostenberechnung sind eindeutig spezifiziert.
- Sicherheits-, Datenschutz- und Android-Systemanforderungen sind für
  die Umsetzung eingeplant.

### Phase 4 -- MVP-Entwicklung

**Ziel:** Eine nutzbare erste Android-Version mit dem zentralen
Produktnutzen umsetzen.

**Umfang:**
1. Direkter Einstieg ohne Konto (lokale Datenhaltung).
2. Abos manuell anlegen, ansehen, bearbeiten und löschen/archivieren.
3. Vertragsdaten und Zahlungsintervalle lokal in Room speichern.
4. Monatliche und jährliche Kosten berechnen und anzeigen.
5. Dashboard mit Gesamtkosten, anstehenden Kündigungsfristen und aktiven
   Abos.
6. Konkrete Kündigungsdaten erfassen.
7. Lokale Android-Erinnerungen vor dem Kündigungsdatum planen,
   wiederherstellen und auslösen.
8. Status eines Abos verwalten.

**Aufgaben:**
- Native Android-App mit Jetpack Compose und Material 3 implementieren.
- Lokale Room-Datenbank inkl. Migrationen integrieren.
- Berechnungs- und Fristlogik in der Domänenschicht umsetzen.
- Lokalen Erinnerungsmechanismus (inkl. Notification Channels,
  `POST_NOTIFICATIONS`-Flow und Neustart-Wiederherstellung)
  implementieren.
- Fehler- und Leerzustände gestalten.
- Automatisierte Unit- und Compose-UI-Tests schreiben.

**Ergebnisse:**
- Funktionsfähige native Android-MVP-App.
- Dokumentierte technische Umsetzung.
- Automatisierte Unit-, Migrations- und UI-Tests.

**Abnahmekriterien:**
- Nutzer können den vollständigen Kernprozess ohne Konto und vollständig
  offline durchführen.
- Monats- und Jahreswerte stimmen für alle unterstützten Intervalle.
- Erinnerungen werden für Testfälle zum korrekten Zeitpunkt ausgelöst
  (auch nach Geräteneustart).
- Nutzer sehen eindeutig, wenn ein Kündigungsdatum fehlt.
- Alle Daten bleiben lokal und lassen sich vollständig löschen.

### Phase 5 -- Qualitätssicherung und interne Testphase

**Ziel:** Fehler vor dem externen Testbetrieb finden und beheben.

**Aufgaben:**
- Funktionale Tests aller Muss-Anforderungen.
- Tests für Kostenberechnung und Rundung.
- Tests für Zeitzonen, Sommerzeit und Grenzfälle bei Terminen.
- Tests für doppelte, fehlende und ungültige Eingaben.
- Tests für Android-Berechtigungen (z. B. abgelehnte Benachrichtigungen)
  und Datenlöschung.
- Kompatibilität über verschiedene Android-Versionen, Displaygrößen,
  Dark Mode, Schriftskalierung und Hersteller (inkl. Doze-Mode /
  Akku-Optimierungen und Geräteneustart) auf echten Geräten prüfen.
- Barrierefreiheit mit TalkBack prüfen.
- Datenschutztexte und Google-Play-Data-Safety-Angaben prüfen.

**Ergebnisse:**
- Testprotokolle (inkl. getesteter Android-Geräte und -Versionen).
- Fehlerliste mit Prioritäten.
- Freigabeempfehlung für den geschlossenen Test.

**Abnahmekriterien:**
- Keine offenen kritischen oder hohen Fehler.
- Alle Muss-Anforderungen bestehen die Tests.
- Erinnerungen und Berechnungen sind reproduzierbar auf echten
  Android-Geräten getestet.

### Phase 6 -- Geschlossene Beta und Nutzerfeedback

**Ziel:** Die Android-App mit einer begrenzten Nutzergruppe unter
realistischen Bedingungen validieren.

**Aufgaben:**
- Kleine Android-Testgruppe auswählen und über den **geschlossenen
  Test-Track im Google Play Store** verteilen.
- Feedbackkanal bereitstellen.
- Verständlichkeit der Fristangaben und Einstiegshürden beobachten.
- Zuverlässigkeit lokaler Erinnerungen über verschiedene
  Gerätehersteller auswerten.
- Absturzberichte (Google Play Console) und Nutzerfeedback priorisieren
  sowie notwendige Verbesserungen umsetzen.

**Ergebnisse:**
- Beta-Feedbackbericht.
- Priorisierte Verbesserungen.
- Entscheidung über den öffentlichen Start im Google Play Store.

**Abnahmekriterien:**
- Kernabläufe funktionieren im realen Einsatz auf unterschiedlichen
  Android-Geräten.
- Nutzer verstehen, welche Fristen sie selbst eintragen müssen.
- Kritische Beta-Probleme und Abstürze sind behoben.
- Produktteam hat eine begründete Go-/No-Go-Entscheidung getroffen.

### Phase 7 -- Release und öffentlicher Launch (Google Play)

**Ziel:** Die stabile Android-App öffentlich im Google Play Store
bereitstellen.

**Aufgaben:**
- Signiertes Release-AAB erstellen und abschließend prüfen.
- Google-Play-Store-Eintrag (Texte, Screenshots), **Google Play Data
  Safety**-Formular sowie Datenschutz- und Rechtstexte veröffentlichen.
- Support- und Feedbackprozess einrichten.
- Gestaffelten Rollout (Staged Rollout) im Google Play Store starten und
  Google Play Console (Abstürze / ANRs) überwachen.

**Ergebnisse:**
- Öffentliche Produktversion im Google Play Store.
- Support- und Wartungsprozess.
- Release-Dokumentation.

**Abnahmekriterien:**
- App ist im Google Play Store verfügbar und durchläuft den Rollout ohne
  kritische Abstürze oder ANRs.
- Kritische Funktionen und lokale Erinnerungen laufen stabil.
- Support- und Feedbackprozess ist einsatzbereit.

### Phase 8 -- Optimierung und Ausbau

**Ziel:** Den Produktnutzen anhand echter Nutzung verbessern und weitere
Funktionen kontrolliert ergänzen.

**Mögliche Erweiterungen -- nach Validierung priorisieren:**
- Android-Homescreen-Widgets für anstehende Kündigungsfristen und
  Monatskosten.
- Erweiterte Filter, Suche, eigene Kategorien und Abo-Vorlagen.
- Erweiterter Datenexport und -import (z. B. verschlüsseltes Backup oder
  optionaler Google-Drive-Sync).
- Anbieterinformationen und Kündigungshilfen.
- Auswertungen zu Preisentwicklung und Einsparpotenzial.
- Optional später: Konten/Sync oder Evaluierung weiterer Plattformen --
  erst nach Validierung des Kernnutzens.
- Automatischer Import aus E-Mails oder Kontoauszügen -- nur mit klarer
  Einwilligung und gesonderter Sicherheitsprüfung.

**Ergebnisse:**
- Priorisierte Produkt-Roadmap.
- Regelmäßige Verbesserungs-Releases im Google Play Store.
- Messbare Optimierung der Produktkennzahlen.

------------------------------------------------------------------------

## 6. MVP-Abgrenzung

Für einen kontrollierten Start bleibt das MVP bewusst klein und
fokussiert.

### Im MVP enthalten

-   Native Android-App (exklusiv Android) mit lokaler Datenspeicherung
    (offline-first, ohne Konto).
-   Manuelle Erfassung von Abos und Verträgen.
-   Bearbeiten, Löschen und Archivieren.
-   Name, Kategorie, Preis, Währung (EUR) und Zahlungsintervall.
-   Optionales Start- und nächstes Zahlungsdatum.
-   Manuell eintragbares konkretes Kündigungsdatum.
-   Monatliche und jährliche Kostenübersicht.
-   Dashboard und Liste aktiver Abos.
-   Lokale Android-Erinnerung vor dem eingetragenen Kündigungsdatum.
-   Statusverwaltung.

### Nicht im MVP enthalten

-   iOS-, Web- oder Desktop-Version.
-   Nutzerkonten, Registrierung, Login, Server-Backend und Cloud-Sync.
-   Automatische Bank- oder E-Mail-Verknüpfung.
-   Automatische Kündigung.
-   Rechtliche Fristinterpretation aus Freitext oder Vertragsdokumenten.
-   Preisvergleich und Tarifempfehlungen.
-   Haushaltsfreigaben.
-   Komplexe Analyse- und Prognosefunktionen.

------------------------------------------------------------------------

## 7. Erfolgsmessung und KPIs

Da die App im MVP offline-first und ohne Tracking-SDKs arbeitet, werden
Kennzahlen datenschutzfreundlich über Usability-Tests, Beta-Feedback,
freiwillige Umfragen und aggregierte Google-Play-Console-Metriken
(Installationen, Absturzrate, Bewertungen) erhoben. Konkrete Zielwerte
werden nach Discovery und Beta festgelegt.

| KPI | Definition | Zweck |
|---|---|---|
| Time to First Subscription | Zeit vom ersten App-Start bis zum ersten gespeicherten Abo (in Tests) | Misst die Einfachheit des Einstiegs |
| Aktivierungsrate (Beta) | Anteil der Testnutzer, die mindestens ein Abo erfassen | Misst den Einstiegserfolg |
| Abos pro aktivem Nutzer (Beta) | Durchschnittliche Anzahl aktiver Einträge | Misst die Nutzungstiefe |
| Erinnerungs-Zuverlässigkeit | Anteil planmäßig ausgelöster lokaler Erinnerungen über Testgeräte hinweg | Misst die technische Zuverlässigkeit auf Android |
| Fristdaten-Vollständigkeit | Anteil aktiver Einträge mit Kündigungsdatum, sofern relevant | Misst die Datenqualität |
| Crash-Free-Sessions | Anteil absturzfreier Sitzungen (Google Play Console) | Misst die App-Stabilität |
| Nutzerzufriedenheit | Bewertung im Play Store oder Beta-Feedback | Misst die wahrgenommene Qualität |

**North-Star-Metric:** Anteil der Nutzer (in Beta/Feedback), die ihre
laufenden Abos regelmäßig in der App pflegen und sich auf die
Kostenübersicht sowie Kündigungserinnerungen verlassen.

------------------------------------------------------------------------

## 8. Risiken und Gegenmaßnahmen

| Risiko | Auswirkung | Gegenmaßnahme |
|---|---|---|
| Falsche oder unvollständige Kündigungsdaten | Nutzer verpassen möglicherweise eine Frist | Konkretes Datum vom Nutzer erfassen lassen, Eingabe bestätigen und fehlende Daten sichtbar machen |
| Erinnerungen werden auf Android verzögert oder nicht ausgelöst | Kernnutzen geht verloren | `AlarmManager`/`WorkManager` sauber kombinieren, `BOOT_COMPLETED`-Neuplanung umsetzen, `POST_NOTIFICATIONS` klar erklären, auf Akku-Optimierungen hinweisen und auf echten Geräten verschiedener Hersteller testen |
| Datenverlust bei Gerätewechsel oder Deinstallation | Nutzer verlieren ihre lokal gespeicherten Abos | Lokalen Export (CSV/JSON) vorsehen und später optionales Backup/Import anbieten |
| Nutzer pflegen Daten nicht | Kostenübersicht wird ungenau | Schnelle Bearbeitung, klare Aktualitätshinweise und einfache Statusänderung |
| Unterschiedliche Zahlungsintervalle | Falsche Summen oder missverständliche Werte | Intervalle klar definieren und Normalisierung transparent anzeigen |
| Datenschutzbedenken | Geringes Vertrauen und rechtliche Risiken | Offline-first ohne Server, Datensparsamkeit, kein Tracking, transparente Google-Play-Data-Safety-Angaben |
| Zu großer MVP-Umfang | Verzögerter Launch | Nicht-Ziele konsequent einhalten und Erweiterungen anhand von Nutzerfeedback priorisieren |

------------------------------------------------------------------------

## 9. Getroffene und offene Produktentscheidungen

### Bereits getroffen

-   **Plattform:** Ausschließlich native Android-App (Kotlin, Jetpack
    Compose, Material 3).
-   **Konten & Datenhaltung (MVP):** Offline-first, vollständig lokal
    auf dem Gerät (Room/SQLite), ohne Registrierung und ohne
    Server-Backend.
-   **Erinnerungskanal (MVP):** Lokale Android-Benachrichtigungen über
    Notification Channels.

### Noch offen (vor bzw. während der Discovery zu klären)

1.  **Mindest-Android-Version (`minSdk`):** Ab welcher Android-Version
    soll die App unterstützt werden (z. B. Android 8.0 / API 26 oder
    Android 10 / API 29)?
2.  **Standard-Vorlauf:** Wie viele Tage vor dem Kündigungsdatum soll
    standardmäßig erinnert werden?
3.  **Mehrere Erinnerungen:** Sollen standardmäßig mehrere Zeitpunkte
    (z. B. 30, 14 und 3 Tage vorher) aktiv sein?
4.  **Zahlungsintervalle:** Welche Intervalle werden im MVP unterstützt?
5.  **Währungen:** Ist EUR für das MVP ausreichend?
6.  **Datenhaltung:** Wie lange bleiben gekündigte oder archivierte
    Verträge lokal sichtbar bzw. ab wann werden sie standardmäßig
    ausgeblendet?
7.  **Geschäftsmodell:** Kostenlos, Einmalkauf oder Freemium im Google
    Play Store?
8.  **Rechtliche Prüfung:** Welche Anforderungen gelten für
    Datenschutzhinweise, Google Play Data Safety und die Formulierung
    von Kündigungshinweisen?

------------------------------------------------------------------------

## 10. Definition of Done

Eine Funktion gilt als abgeschlossen, wenn:

-   die fachlichen Anforderungen umgesetzt sind,
-   Eingaben validiert und Fehler verständlich dargestellt werden,
-   relevante automatisierte Unit- und UI-Tests sowie Android Lint
    bestehen,
-   Datenschutz und Android-Berechtigungen berücksichtigt sind,
-   die Funktion auf den unterstützten Android-Versionen und
    Displaygrößen (inkl. Dark Mode, Schriftskalierung und TalkBack)
    nutzbar ist,
-   die Dokumentation aktualisiert wurde,
-   die Abnahmekriterien erfüllt sind.

Das MVP gilt als releasefähig, wenn alle Muss-Anforderungen umgesetzt
und auf echten Android-Geräten getestet wurden, keine kritischen Fehler
offen sind und die Beta-Freigabekriterien erfüllt wurden.

------------------------------------------------------------------------

## 11. Zusammenfassung

Abo-Killer löst ein klar umrissenes Problem: wiederkehrende Ausgaben und
Kündigungsfristen sind für viele Menschen schwer zu überblicken. Der
sinnvollste Start ist eine **native, offline-first Android-App** für die
manuelle, zuverlässige Abo-Verwaltung mit transparenter Monats- und
Jahreskostenübersicht sowie lokalen Erinnerungen auf Basis konkret
eingetragener Kündigungsdaten -- ohne Registrierungszwang und ohne
Server-Backend.

Die empfohlene Reihenfolge lautet:

1.  Discovery und Problemvalidierung
2.  Produktkonzept und UX/UI-Design (Material Design 3)
3.  Technische Konzeption und Architektur (Kotlin / Jetpack Compose /
    Room)
4.  MVP-Entwicklung
5.  Qualitätssicherung und interne Tests auf echten Android-Geräten
6.  Geschlossene Beta über Google Play und Nutzerfeedback
7.  Release und öffentlicher Launch im Google Play Store
8.  Optimierung und Ausbau

Automatischer Import, Cloud-Sync und automatische Kündigung sollten erst
dann betrachtet werden, wenn der Kernnutzen validiert ist und
Datenschutz, technische Machbarkeit sowie rechtliche Anforderungen
geklärt sind.
