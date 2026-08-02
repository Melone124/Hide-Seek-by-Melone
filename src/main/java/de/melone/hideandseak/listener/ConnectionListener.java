package de.melone.hideandseak.listener;

import de.melone.hideandseak.manager.BuildModeManager;
import de.melone.hideandseak.manager.PhaseManager;
import de.melone.hideandseak.manager.RoleManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Betreten und Verlassen des Servers.
 *
 * <p>Wichtig ist vor allem das Verlassen: Geht der letzte Versteckte offline,
 * muss die Runde enden. In der Vorversion passierte hier nichts, weshalb eine
 * Runde endlos weiterlaufen konnte, obwohl niemand mehr zu finden war.
 */
public class ConnectionListener implements Listener {

    private final PhaseManager phases;
    private final RoleManager roles;
    private final BuildModeManager buildMode;

    public ConnectionListener(PhaseManager phases, RoleManager roles, BuildModeManager buildMode) {
        this.phases = phases;
        this.roles = roles;
        this.buildMode = buildMode;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        roles.onPlayerJoin(event.getPlayer());
        phases.handlePlayerJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // Der Baumodus gilt nur fuer die laufende Sitzung.
        buildMode.setBuilding(event.getPlayer(), false);

        phases.handlePlayerQuit(event.getPlayer());
    }
}
