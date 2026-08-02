# Hide & Seek by Melone

Ein Hide-and-Seek-Spielmodus als Paper-Plugin für Minecraft 1.21.

Gedacht für Events, Community-Runden und Aufnahmen: Lobby und Spielfeld
festlegen, Rollen verteilen, starten — den Rest übernimmt das Plugin.
Alles lässt sich wahlweise über ein Ingame-Menü oder per Befehl steuern.

> **Status:** In aktiver Entwicklung. Der Spielablauf wird gerade neu
> aufgebaut, eine spielbare Version ist noch nicht veröffentlicht.

## Spielablauf

| Phase | Was passiert |
|---|---|
| **Lobby** | Alle sammeln sich, Rollen werden verteilt |
| **Verstecken** | Versteckende kommen aufs Spielfeld, Suchende sind geblendet und bewegungsunfähig |
| **Suchen** | Die Suchenden werden freigelassen, die Weltgrenze schrumpft und drängt alle zusammen |
| **Ende** | Rangliste wird ausgewertet, danach geht es automatisch zurück in die Lobby |

## Geplanter Funktionsumfang

- Getrennte Verwaltung von Versteckenden und Suchenden, farbige Namen je Rolle
- Eigene Weltgrenzen für Lobby und Spielfeld, mit automatischem Schrumpfen
  während der Suchphase
- Fortschrittsleiste als Countdown, Farbe je Phase einstellbar
- Scoreboard mit Phase, Restzeit und verbleibenden Spielern
- Auswertung der Ausscheide-Reihenfolge samt Rangliste
- Kartenschutz: Blöcke, Truhen, Hebel und Rahmen gesperrt, Türen bleiben nutzbar
- Kein PvP außer für Suchende mit der ausgeteilten Waffe

## Voraussetzungen

- **Paper 1.21.10** oder neuer (auch Purpur und andere Paper-Forks)
- **Java 21**
- Keine weiteren Plugins nötig

Rein serverseitig — die Mitspielenden brauchen keinerlei Modifikation.

## Bauen

```bash
./gradlew build
```

Das fertige JAR landet versioniert unter `versions/`.

## Berechtigungen

| Knoten | Standard | Beschreibung |
|---|---|---|
| `hideandseak.op` | Operator | Zugriff auf alle Verwaltungsbefehle |
