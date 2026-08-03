package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ueberwacht, wer sich ausserhalb der Weltgrenze aufhaelt.
 *
 * <p>Nach einer kurzen Schonfrist gibt es eine Warnung, danach scheidet man
 * aus. Das gilt fuer Versteckte und Suchende gleichermaassen - in der
 * Vorversion wurden ausgeschiedene Suchende anschliessend weiter als aktiv
 * gezaehlt.
 *
 * <p>Waehrend einer Pause laeuft die Frist nicht weiter. Sonst koennte jemand
 * ausscheiden, der sich gar nicht bewegen darf.
 */
public class BorderEnforcer {

    private final HideAndSeak plugin;
    private final ConfigManager config;
    private final PhaseManager phases;
    private final MessageManager messages;
    private final BorderManager border;

    /** Wie lange jemand ununterbrochen ausserhalb der Grenze ist, in Sekunden. */
    private final Map<UUID, Integer> secondsOutside = new HashMap<>();

    private BukkitTask task;

    public BorderEnforcer(HideAndSeak plugin, ConfigManager config, PhaseManager phases,
                          MessageManager messages, BorderManager border) {
        this.plugin = plugin;
        this.config = config;
        this.phases = phases;
        this.messages = messages;
        this.border = border;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        secondsOutside.clear();
    }

    private void tick() {
        // Im Einrichtungsmodus gilt keine Grenze, also auch kein Ausscheiden.
        if (!phases.isRoundRunning() || phases.isPaused() || border.isSetupMode()) {
            return;
        }

        World world = config.getGameWorld();
        if (world == null) {
            return;
        }

        int warnAfter = config.getOutsideWarnSeconds();
        int eliminateAfter = config.getOutsideEliminateSeconds();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!isSubjectToBorder(player, world)) {
                secondsOutside.remove(player.getUniqueId());
                continue;
            }

            if (world.getWorldBorder().isInside(player.getLocation())) {
                secondsOutside.remove(player.getUniqueId());
                continue;
            }

            int outside = secondsOutside.merge(player.getUniqueId(), 1, Integer::sum);

            if (outside >= eliminateAfter) {
                secondsOutside.remove(player.getUniqueId());
                eliminate(player);
            } else if (outside >= warnAfter) {
                warn(player, eliminateAfter - outside);
            }
        }
    }

    /**
     * Ob die Grenze fuer diesen Spieler ueberhaupt gilt. Zuschauer sind bereits
     * ausgeschieden, und wer im Kreativmodus an der Karte baut, soll nicht
     * hinausgeworfen werden.
     */
    private boolean isSubjectToBorder(Player player, World world) {
        return player.getWorld().equals(world)
                && player.getGameMode() != GameMode.SPECTATOR
                && player.getGameMode() != GameMode.CREATIVE;
    }

    private void warn(Player player, int secondsLeft) {
        player.showTitle(Title.title(
                messages.get("border.warning-title"),
                messages.get("border.warning-subtitle",
                        MessageManager.placeholder("sekunden", secondsLeft)),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(1200), Duration.ofMillis(300))));
    }

    private void eliminate(Player player) {
        messages.send(player, "border.eliminated");

        // Ueber den zentralen Weg, damit Ausscheiden ueberall gleich ablaeuft.
        phases.eliminate(player, PhaseManager.EliminationReason.BORDER, null);
    }
}
