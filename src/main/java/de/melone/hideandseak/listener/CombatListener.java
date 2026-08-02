package de.melone.hideandseak.listener;

import de.melone.hideandseak.manager.ConfigManager;
import de.melone.hideandseak.manager.PhaseManager;
import de.melone.hideandseak.manager.RoleManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/**
 * Regelt, wer wem ueberhaupt etwas anhaben kann.
 *
 * <p>Grundsatz: <b>Kein Kampf.</b> Die einzige Ausnahme ist ein Suchender, der
 * waehrend der Suchphase mit der ausgeteilten Waffe einen Versteckten trifft.
 *
 * <p>Damit erledigt sich der Fehler der Vorversion von selbst, dass Versteckte
 * sich in der Versteckphase gegenseitig verletzen konnten - dort galt der
 * Schutz nur waehrend der Suchphase.
 */
public class CombatListener implements Listener {

    private final ConfigManager config;
    private final PhaseManager phases;
    private final RoleManager roles;

    public CombatListener(ConfigManager config, PhaseManager phases, RoleManager roles) {
        this.config = config;
        this.phases = phases;
        this.roles = roles;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }

        Player attacker = resolveAttacker(event);
        if (attacker == null) {
            return;
        }

        // Der gueltige Treffer zaehlt immer - auch wenn Kampf allgemein erlaubt
        // ist. Sonst waere ausgerechnet die Kernmechanik ausser Kraft, sobald
        // jemand protection.pvp einschaltet.
        if (isValidTag(attacker, victim)) {
            event.setCancelled(true);
            eliminate(attacker, victim);
            return;
        }

        // Alles andere nur, wenn Kampf ausdruecklich erlaubt wurde.
        if (!config.isPvpEnabled()) {
            event.setCancelled(true);
        }
    }

    /** Genau eine Art von Treffer zaehlt. */
    private boolean isValidTag(Player attacker, Player victim) {
        return phases.getPhase() == PhaseManager.Phase.SEEKING
                && !phases.isPaused()
                && roles.isSeeker(attacker)
                && roles.isHider(victim)
                && attacker.getGameMode() != GameMode.SPECTATOR
                && victim.getGameMode() != GameMode.SPECTATOR
                && roles.isSeekerSword(attacker.getInventory().getItemInMainHand());
    }

    private void eliminate(Player attacker, Player victim) {
        // Ueber den zentralen Weg statt ueber toedlichen Schaden. Das spart
        // Todesmeldung, herumliegende Gegenstaende und Wiederbelebung - und
        // die Platzierung wird ueberall gleich berechnet.
        phases.eliminate(victim);

        // Fester Text - wandert in Phase 2 in die messages.yml.
        Bukkit.broadcast(Component.text(victim.getName(), NamedTextColor.GRAY)
                .append(Component.text(" wurde von ", NamedTextColor.WHITE))
                .append(Component.text(attacker.getName(), NamedTextColor.RED))
                .append(Component.text(" gefunden.", NamedTextColor.WHITE)));
    }

    /** Loest auch Pfeile und Wuerfe auf den Schuetzen dahinter auf. */
    private Player resolveAttacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    // ── Sonstiger Schaden ───────────────────────────────────────────────────

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                && !config.isFallDamageEnabled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player && !config.isHungerEnabled()) {
            event.setCancelled(true);
        }
    }

    // ── Tod ─────────────────────────────────────────────────────────────────

    /**
     * Auffangnetz fuer alles, was das Plugin nicht selbst abfaengt - Lava, ein
     * Sturz ins Nichts, Ersticken. Ohne das wuerde jemand mitten in der Runde
     * ganz normal sterben, seine Sachen verlieren und wieder auferstehen.
     */
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (!phases.isRoundRunning()) {
            return;
        }
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (!phases.isRoundRunning()) {
            return;
        }

        Location gameSpawn = config.getGameSpawn();
        if (gameSpawn != null) {
            event.setRespawnLocation(gameSpawn);
        }

        // Wer waehrend der Runde stirbt, ist raus - nicht wieder dabei.
        phases.eliminate(event.getPlayer());
    }
}
