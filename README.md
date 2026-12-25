# Strength-Plugin

Strength-SMP-Plugin für **Paper 26.3** (Java 25) mit **Nexo**. Kills geben Strength, Tode nehmen sie (siehe [IDEA.md](IDEA.md)).

## Installation

1. JAR aus den [GitHub Releases](https://github.com/notapng/Strength-Plugin/releases) laden oder selbst bauen (`./gradlew build`, Ergebnis in `build/libs/`). Jeder Push erstellt ein Release mit JAR und `Strength-Nexo-Pack.zip`; Branches außer `main` werden als Pre-Release markiert.
2. JAR nach `plugins/` legen (Nexo muss installiert sein).
3. Resource Pack nach [Anleitung](Strength-ResourcePack/README.md) in Nexo installieren.
4. Server neu starten.

## Regeln (in `config.yml` änderbar)

- Start 0, Minimum 0, Maximum 5; pro Punkt +1,2 Angriffsschaden (5 = Stärke II)
- PvP-Kill: Opfer -1, Killer +1. Hat das Opfer 0, passiert nichts
- Ist der Killer schon bei 5, droppt beim Opfer ein Strength Item
- Natürlicher Tod kostet nur mit `natural-death.lose-strength: true` Strength
- Rechtsklick auf das Item: +1 Strength

Rezept: Goldäpfel in den Ecken, Netheritbarren an den Seiten, Netherstern in der Mitte.

## Befehle

| Befehl | Berechtigung | Wirkung |
| --- | --- | --- |
| `/strength` | alle | Eigene Strength anzeigen |
| `/strength withdraw <anzahl>` | alle | Strength als Items abheben |
| `/strength set <spieler> <anzahl>` | `strength.admin` | Strength setzen |
| `/strength item <anzahl>` | `strength.admin` | Items erhalten |
| `/strength reload` | `strength.admin` | Config neu laden |