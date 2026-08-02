package de.melone.hideandseak;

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

    // Manager folgen in Phase 1 (Core Game Engine).

    @Override
    public void onEnable() {
        saveDefaultConfig();

        getLogger().info("HideAndSeak v" + getPluginMeta().getVersion() + " aktiviert.");
    }

    @Override
    public void onDisable() {
        getLogger().info("HideAndSeak deaktiviert.");
    }
}
