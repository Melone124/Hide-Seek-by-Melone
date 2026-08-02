package de.melone.hideandseak.listener;

import de.melone.hideandseak.manager.BuildModeManager;
import de.melone.hideandseak.manager.PhaseManager;
import de.melone.hideandseak.manager.RoleManager;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

/**
 * Haelt Spieler an Ort und Stelle, wo es der Ablauf verlangt.
 *
 * <p>Zwei Faelle:
 * <ul>
 *   <li><b>Pause</b> - dann steht <i>jeder</i> still. In der Vorversion wurden
 *       nur Versteckte festgehalten, sodass Suchende waehrend einer Pause
 *       munter weiterjagen und Leute ausschalten konnten.</li>
 *   <li><b>Versteckphase</b> - dann stehen die Suchenden still.</li>
 * </ul>
 *
 * <p>Umsehen bleibt immer erlaubt: Nur eine Ortsveraenderung wird abgelehnt,
 * das Drehen des Kopfes nicht.
 */
public class MovementListener implements Listener {

    private final PhaseManager phases;
    private final RoleManager roles;
    private final BuildModeManager buildMode;

    public MovementListener(PhaseManager phases, RoleManager roles, BuildModeManager buildMode) {
        this.phases = phases;
        this.roles = roles;
        this.buildMode = buildMode;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();

        // Reines Umsehen durchlassen.
        if (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ()) {
            return;
        }

        if (shouldFreeze(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private boolean shouldFreeze(Player player) {
        // Wer an der Karte baut, bleibt beweglich.
        if (buildMode.isBuilding(player)) {
            return false;
        }

        if (phases.isPaused()) {
            return true;
        }

        return phases.getPhase() == PhaseManager.Phase.HIDING && roles.isSeeker(player);
    }
}
