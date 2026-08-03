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
 * Spawn nicht auseinanderlaufen.
 *
 * <p><b>Es gilt immer nur eine Grenze pro Welt.</b> Liegen Lobby und Spielfeld
 * wie ueblich in derselben Welt, wird zwischen beiden umgeschaltet. Daraus
 * folgen drei Regeln, die hier durchgesetzt werden:
 * <ul>
 *   <li>Wer einen Wert aendert, aendert damit nicht zwangslaeufig die gerade
 *       geltende Grenze - eine in der Lobby gesetzte Spielfeld-Grenze wird
 *       gespeichert, aber erst zum Rundenbeginn wirksam.</li>
 *   <li>Am Rundenende bleibt die Grenze stehen, wo sie ist. Erst der Wechsel in
 *       die Lobby stellt sie um - und zwar nachdem alle teleportiert wurden.</li>
 *   <li>Im Einrichtungsmodus gilt gar keine Grenze, damit sich alles in Ruhe
 *       festlegen laesst.</li>
 * </ul>
 */
public class BorderManager implements PhaseManager.PhaseListener {

    /** Groesste Ausdehnung, die Minecraft kennt - praktisch also keine Grenze. */
    private static final double UNLIMITED = 59_999_968.0;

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
    private boolean setupMode;

    /** Welche Grenze gerade gelten soll. */
    private PhaseManager.Phase currentPhase = PhaseManager.Phase.LOBBY;

    public BorderManager(HideAndSeak plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
        this.setupMode = config.isBorderSetupMode();
    }

    // ── Reaktion auf den Rundenverlauf ──────────────────────────────────────

    @Override
    public void onPhaseChanged(PhaseManager.Phase previous, PhaseManager.Phase current) {
        this.currentPhase = current;

        switch (current) {
            case LOBBY -> {
                stopShrinking();
                refresh();
            }
            case HIDING -> {
                stopShrinking();
                refresh();
            }
            case SEEKING -> {
                refresh();
                if (config.isShrinkEnabled() && !setupMode) {
                    startShrinking();
                }
            }
            case GAME_OVER -> {
                // Die Grenze bleibt stehen, wo sie beim letzten Treffer war.
                // Wuerde hier schon auf die Lobby umgestellt, staenden alle
                // ploetzlich ausserhalb - teleportiert wird erst spaeter.
                stopShrinking();
                freeze();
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
            freeze();
        } else {
            // ... und beim Fortsetzen mit der verbliebenen Zeit weiterfahren.
            border.setSize(animationTarget, animationRemaining);
        }
    }

    // ── Einrichtungsmodus ───────────────────────────────────────────────────

    public boolean isSetupMode() {
        return setupMode;
    }

    /**
     * Hebt die Weltgrenze voruebergehend auf, damit sich alles in Ruhe
     * festlegen laesst - ohne dass man auf einmal ausserhalb steht, nur weil
     * man eine Groesse geaendert hat.
     */
    public void setSetupMode(boolean active) {
        this.setupMode = active;
        config.setBorderSetupMode(active);

        if (active) {
            stopShrinking();
            applyUnlimited();
        } else {
            refresh();
        }
    }

    private void applyUnlimited() {
        for (World world : affectedWorlds()) {
            world.getWorldBorder().setSize(UNLIMITED);
        }
    }

    // ── Grenzen setzen ──────────────────────────────────────────────────────

    /** Stellt die Grenze auf das um, was gerade gelten soll. */
    public void refresh() {
        if (setupMode) {
            applyUnlimited();
            return;
        }

        switch (currentPhase) {
            case LOBBY -> applyLobbyBorder();
            case HIDING, SEEKING -> applyGameBorder();
            case GAME_OVER -> {
                // Bleibt eingefroren.
            }
        }
    }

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
     * Setzt den Radius und merkt ihn sich.
     *
     * <p>Wirksam wird er nur, wenn diese Grenze gerade gilt. Wer in der Lobby
     * die Spielfeld-Grenze einstellt, bekommt sie also nicht sofort um die
     * Ohren - sie greift erst zum Rundenbeginn.
     */
    public void setRadius(boolean lobby, double radius) {
        if (lobby) {
            config.setLobbyBorderSize(radius);
        } else {
            config.setGameBorderSize(radius);
        }
        refresh();
    }

    /** Uebernimmt den Mittelpunkt aus einer Position - ebenfalls phasengerecht. */
    public void setCenter(boolean lobby, Location location) {
        if (lobby) {
            config.setLobbyCenter(location.getX(), location.getZ());
        } else {
            config.setGameCenter(location.getX(), location.getZ());
        }
        refresh();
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

    /** Haelt die Grenze dort an, wo sie gerade steht. */
    private void freeze() {
        WorldBorder border = gameBorder();
        if (border != null) {
            border.setSize(border.getSize());
        }
    }

    /** Die Grenze der Spielfeld-Welt, oder {@code null}, wenn kein Spawn steht. */
    private WorldBorder gameBorder() {
        World world = config.getGameWorld();
        return world == null ? null : world.getWorldBorder();
    }

    /** Lobby- und Spielfeld-Welt, meist ein und dieselbe. */
    private java.util.Set<World> affectedWorlds() {
        java.util.Set<World> worlds = new java.util.LinkedHashSet<>();
        World lobby = config.getLobbyWorld();
        World game = config.getGameWorld();
        if (lobby != null) {
            worlds.add(lobby);
        }
        if (game != null) {
            worlds.add(game);
        }
        return worlds;
    }

    /** Setzt die Grenze auf den Lobby-Zustand zurueck. */
    public void reset() {
        stopShrinking();
        currentPhase = PhaseManager.Phase.LOBBY;
        refresh();
    }

    public void shutdown() {
        stopShrinking();
    }
}
