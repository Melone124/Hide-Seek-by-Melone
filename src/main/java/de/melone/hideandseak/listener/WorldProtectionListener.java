package de.melone.hideandseak.listener;

import de.melone.hideandseak.manager.BuildModeManager;
import de.melone.hideandseak.manager.ConfigManager;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;

/**
 * Haelt die Karte unveraendert.
 *
 * <p>Gesperrt ist alles, was etwas veraendern koennte: Bloecke abbauen und
 * setzen, Truhen und Oefen oeffnen, Hebel und Knoepfe bedienen, Bilder und
 * Rahmen abnehmen, Ruestungsstaender umbauen, Gegenstaende wegwerfen und
 * aufsammeln.
 *
 * <p>Ausgenommen bleiben <b>Tueren, Falltueren und Zauntore</b>, damit sich
 * alle ueberall bewegen koennen.
 *
 * <p>Wer im Baumodus ist, darf all das - und zwar beliebig viele gleichzeitig.
 */
public class WorldProtectionListener implements Listener {

    private final ConfigManager config;
    private final BuildModeManager buildMode;

    public WorldProtectionListener(ConfigManager config, BuildModeManager buildMode) {
        this.config = config;
        this.buildMode = buildMode;
    }

    // ── Bloecke ─────────────────────────────────────────────────────────────

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!buildMode.isBuilding(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!buildMode.isBuilding(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    // ── Bedienen ────────────────────────────────────────────────────────────

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!isProtected(event.getPlayer())) {
            return;
        }

        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }

        if (isPassage(block.getType())) {
            return;
        }

        event.setCancelled(true);
    }

    /** Rahmen, Ruestungsstaender und alles Weitere zum Anklicken. */
    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (isProtected(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        if (isProtected(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /** Bilder und Rahmen abschlagen. */
    @EventHandler(ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        if (event.getRemover() instanceof Player player && isProtected(player)) {
            event.setCancelled(true);
        }
    }

    /** Rahmen und Ruestungsstaender per Schlag zerstoeren. */
    @EventHandler(ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player) {
            // Spieler untereinander regelt der CombatListener.
            return;
        }
        if (event.getDamager() instanceof Player player && isProtected(player)) {
            event.setCancelled(true);
        }
    }

    // ── Gegenstaende ────────────────────────────────────────────────────────

    @EventHandler(ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent event) {
        if (!buildMode.isBuilding(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupItem(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && !buildMode.isBuilding(player)) {
            event.setCancelled(true);
        }
    }

    // ── Umgebung ────────────────────────────────────────────────────────────

    @EventHandler(ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL
                && !config.isMobSpawnEnabled()) {
            event.setCancelled(true);
        }
    }

    // ── Hilfsmittel ─────────────────────────────────────────────────────────

    private boolean isProtected(Player player) {
        return config.isInteractProtected() && !buildMode.isBuilding(player);
    }

    /** Was dem Durchkommen dient und deshalb erlaubt bleibt. */
    private boolean isPassage(Material material) {
        return Tag.DOORS.isTagged(material)
                || Tag.TRAPDOORS.isTagged(material)
                || Tag.FENCE_GATES.isTagged(material);
    }
}
