# SiegeKills (Paper 1.21.11 + Towny)

Vollstaendiges Paket im bisherigen `SiegeKills/`-Layout inklusive:
- `.github/workflows/build.yml` (Java 21, Maven, `SiegeKills/pom.xml`, Artifact `SiegeKills-jar` aus `SiegeKills/target/SiegeKills.jar`)
- `SiegeKills.java` mit `/siege`-CommandExecutor & TabCompleter (`status`, `revolt`, `annex`, `restock`, `steak`, `potion`)
- `WarManager.java` mit Minecart-/Explosions-/Quetsch-/Fall-Schutz, Combat-Tag, Towny-Same-Town-Check, Revolte & Annektierung
- `ChestManager.java` mit 150-Slot-Restock-Seiten, Navigation, Steak-Ausgabe (128 Default) & Splash-Tränken (`speed`, `strength`, `fireresistance`)
