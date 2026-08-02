package de.melone.hideandseak;

import de.melone.hideandseak.manager.ConfigManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Haupteinstiegspunkt des Plugins.
 *
 * <p>Architektur-Prinzip: Die gesamte Spiellogik lebt in den Manager-Klassen
 * ({@code manager/}) und wird dort als wiederverwendbare API bereitgestellt.
 * Commands, GUI und (spaeter) die Mod-Netzwerkschicht sind reine Zugriffswege,
 * die dieselben Manager-Methoden aufrufen - sie enthalten selbst keine Spiellogik.
 * So funktioniert das Plugin jederzeit vollstaendig standalone und der spaetere
 * Admin-Mod kann exakt dasselbe wie ein Admin mit Commands.
 */
public final class HideAndSeak extends JavaPlugin {

    private ConfigManager configManager;

    // Weitere Manager folgen in den naechsten Bloecken von Phase 1.

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);

        warnAboutMissingSpawns();

        getLogger().info("HideAndSeak v" + getPluginMeta().getVersion() + " aktiviert.");
    }

    @Override
    public void onDisable() {
        getLogger().info("HideAndSeak deaktiviert.");
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    /**
     * Weist beim Start darauf hin, wenn die Spawns noch nicht gesetzt sind.
     * Ohne sie laesst sich weder teleportieren noch die Weltgrenze zuordnen,
     * da diese sich nach der Welt des jeweiligen Spawns richtet.
     */
    private void warnAboutMissingSpawns() {
        if (configManager.getLobbySpawn() == null) {
            getLogger().warning("Lobby-Spawn ist nicht gesetzt - bitte /setlobbyspawn ausfuehren.");
        }
        if (configManager.getGameSpawn() == null) {
            getLogger().warning("Spielfeld-Spawn ist nicht gesetzt - bitte /setgamespawn ausfuehren.");
        }
    }
}
