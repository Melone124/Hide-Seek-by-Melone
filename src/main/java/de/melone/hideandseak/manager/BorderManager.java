package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.scheduler.BukkitTask;

/**
 * Die Weltgrenze fuer Lobby und Spielfeld.
 *
 * <p>Beide Bereiche haben einen eigenen Mittelpunkt und Radius. Welche Welt
 * gemeint ist, ergibt sich aus dem jeweiligen Spawn - so koennen Grenze und
 * Spawn nicht auseinanderlaufen. Die Vorversion griff fest auf die erste Welt
 * des Servers zu.
 *
 * <p>Waehrend der Suchphase schrumpft die Grenze schrittweise: alle
 * {@code interval} Sekunden um einen festen Anteil des urspruenglichen Radius,
 * wobei sich jeder Schritt weich zusammenzieht.
 */
public class BorderManager implements PhaseManager.PhaseListener {

    private final HideAndSeak plugin;
    private final ConfigManager config;

    private BukkitTask shrinkTask;

    /** Radius zu Beginn des Schrumpfens - Grundlage fuer die Schrittgroesse. */
    private double startRadius;

    /**
     * Radius, auf den der letzte Schritt zielt. Wird mitgefuehrt statt von der
     * Grenze abgelesen: Waehrend sich diese noch zusammenzieht, liefert sie
     * einen Zwischenwert, wodurch die Schritte mit der Zeit verrutschen wuerden.
     */
    private double currentTargetRadius;

    private int secondsUntilNextStep;
    private int elapsedSeconds;

    /** Groesse, auf die gerade zugefahren wird, und die Restzeit dorthin. */
    private double animationTarget;
    private int animationRemaining;

    private boolean paused;

    public BorderManager(HideAndSeak plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
    }

    // ── Reaktion auf den Rundenverlauf ──────────────────────────────────────

    @Override
    public void onPhaseChanged(PhaseManager.Phase previous, PhaseManager.Phase current) {
        switch (current) {
            case LOBBY, GAME_OVER -> {
                stopShrinking();
                applyLobbyBorder();
            }
            case HIDING -> {
                stopShrinking();
                applyGameBorder();
            }
            case SEEKING -> {
                applyGameBorder();
                if (config.isShrinkEnabled()) {
                    startShrinking();
                }
            }
        }
    }

    @Override
    public void onPauseChanged(boolean paused) {
        this.paused = paused;

        WorldBorder border = gameBorder();
        if (border == null || animationRemaining <= 0) {
            return;
        }

        if (paused) {
            // Minecraft zieht die Grenze in Echtzeit zusammen und wuerde das
            // auch waehrend einer Pause tun. Genau daran scheiterte die
            // Vorversion: Eingefrorene Spieler konnten dadurch unverschuldet
            // ausserhalb landen. Deshalb hier festhalten ...
            border.setSize(border.getSize());
        } else {
            // ... und beim Fortsetzen mit der verbliebenen Zeit weiterfahren.
            border.setSize(animationTarget, animationRemaining);
        }
    }

    // ── Grenzen setzen ──────────────────────────────────────────────────────

    public void applyLobbyBorder() {
        World world = config.getLobbyWorld();
        if (world == null) {
            return;
        }
        apply(world, config.getLobbyCenterX(), config.getLobbyCenterZ(),
                config.getLobbyBorderSize());
    }

    public void applyGameBorder() {
        World world = config.getGameWorld();
        if (world == null) {
            return;
        }
        apply(world, config.getGameCenterX(), config.getGameCenterZ(),
                config.getGameBorderSize());
    }

    private void apply(World world, double centerX, double centerZ, double radius) {
        WorldBorder border = world.getWorldBorder();
        border.setCenter(centerX, centerZ);
        // Minecraft rechnet mit dem Durchmesser, angegeben wird der Radius.
        border.setSize(radius * 2);
    }

    // ── Von Hand verstellen ─────────────────────────────────────────────────

    /**
     * Setzt den Radius des gerade geltenden Bereichs und merkt ihn sich.
     *
     * <p>Die Vorversion aenderte nur die laufende Grenze, ohne den Wert zu
     * sichern - beim naechsten Phasenwechsel war die Aenderung deshalb
     * stillschweigend wieder weg.
     */
    public void setRadius(boolean lobby, double radius) {
        if (lobby) {
            config.setLobbyBorderSize(radius);
            applyLobbyBorder();
        } else {
            config.setGameBorderSize(radius);
            applyGameBorder();
        }
    }

    /** Uebernimmt den Mittelpunkt aus einer Position. */
    public void setCenter(boolean lobby, Location location) {
        if (lobby) {
            config.setLobbyCenter(location.getX(), location.getZ());
            applyLobbyBorder();
        } else {
            config.setGameCenter(location.getX(), location.getZ());
            applyGameBorder();
        }
    }

    /** Faehrt die Grenze von Hand auf eine Groesse, ohne sie zu sichern. */
    public void shrinkTo(double radius, int seconds) {
        WorldBorder border = gameBorder();
        if (border == null) {
            return;
        }
        animationTarget = radius * 2;
        animationRemaining = Math.max(0, seconds);
        border.setSize(animationTarget, animationRemaining);
    }

    // ── Schrittweises Schrumpfen ────────────────────────────────────────────

    public void startShrinking() {
        stopShrinking();

        WorldBorder border = gameBorder();
        if (border == null) {
            return;
        }

        startRadius = border.getSize() / 2;
        currentTargetRadius = startRadius;
        secondsUntilNextStep = config.getShrinkInterval();
        elapsedSeconds = 0;

        shrinkTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stopShrinking() {
        if (shrinkTask != null) {
            shrinkTask.cancel();
            shrinkTask = null;
        }
        animationRemaining = 0;
    }

    public boolean isShrinking() {
        return shrinkTask != null;
    }

    private void tick() {
        if (paused) {
            return;
        }

        if (animationRemaining > 0) {
            animationRemaining--;
        }

        elapsedSeconds++;

        int totalDuration = config.getShrinkTotalDuration();
        if (totalDuration > 0 && elapsedSeconds >= totalDuration) {
            stopShrinking();
            return;
        }

        secondsUntilNextStep--;
        if (secondsUntilNextStep > 0) {
            return;
        }

        performStep();
        secondsUntilNextStep = config.getShrinkInterval();
    }

    private void performStep() {
        WorldBorder border = gameBorder();
        if (border == null) {
            return;
        }

        double minimum = config.getShrinkMinimumSize();

        if (currentTargetRadius <= minimum) {
            stopShrinking();
            return;
        }

        // Immer derselbe Anteil des Ausgangsradius, die Schritte sind also
        // gleich gross.
        double step = startRadius * config.getShrinkAmountPercent() / 100.0;
        currentTargetRadius = Math.max(minimum, currentTargetRadius - step);

        animationTarget = currentTargetRadius * 2;
        animationRemaining = config.getShrinkStepDuration();
        border.setSize(animationTarget, animationRemaining);
    }

    // ── Hilfsmittel ─────────────────────────────────────────────────────────

    /** Die Grenze der Spielfeld-Welt, oder {@code null}, wenn kein Spawn steht. */
    private WorldBorder gameBorder() {
        World world = config.getGameWorld();
        return world == null ? null : world.getWorldBorder();
    }

    /** Setzt die Grenze auf den Lobby-Zustand zurueck. */
    public void reset() {
        stopShrinking();
        applyLobbyBorder();
    }

    public void shutdown() {
        stopShrinking();
    }
}
