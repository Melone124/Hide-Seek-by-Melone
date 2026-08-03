package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.util.TextAnimator;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.List;

/**
 * Die Seitenleiste am rechten Bildschirmrand.
 *
 * <p>Sie zeigt Phase, die <b>sekundengenaue</b> Restzeit, den Zustand der
 * Weltgrenze und wie viele je Rolle noch im Spiel sind. Die grobe Leiste oben
 * am Bildschirm ergaenzt das nur.
 *
 * <p><b>Flackerfrei:</b> Minecraft baut die Anzeige bei jeder Aenderung neu
 * auf, was sichtbar zuckt. Deshalb bekommt jede Zeile einen festen Platz mit
 * einem unsichtbaren Kennzeichen, und ausgetauscht wird nur der Text darin.
 *
 * <p>Die Zahlen werden bei jeder Aktualisierung frisch ermittelt statt
 * mitgezaehlt. Wird jemand wiederbelebt, steigt die Zahl der Versteckten also
 * von selbst wieder an.
 */
public class ScoreboardManager implements PhaseManager.PhaseListener {

    private static final String OBJECTIVE_NAME = "hs_sidebar";

    /** Unsichtbare Kennzeichen, die den Zeilen ihren festen Platz geben. */
    private static final String[] LINE_KEYS = {
            "§0§r", "§1§r", "§2§r", "§3§r", "§4§r",
            "§5§r", "§6§r", "§7§r", "§8§r", "§9§r"
    };

    private final HideAndSeak plugin;
    private final ConfigManager config;
    private final MessageManager messages;
    private final RoleManager roles;
    private final PhaseManager phases;
    private final BorderManager border;
    private final Scoreboard board;

    private Objective objective;
    private BukkitTask ticker;

    /** Fortlaufender Schritt fuer die Animationen. */
    private int animationStep;

    /**
     * Was zuletzt tatsaechlich angezeigt wurde. Jede Aenderung geht als Paket
     * an alle Zuschauenden, deshalb wird nur ausgetauscht, was sich wirklich
     * geaendert hat - sonst waeren es bei jedem Tick saemtliche Zeilen.
     */
    private Component renderedTitle;
    private final List<Component> renderedLines = new ArrayList<>();

    public ScoreboardManager(HideAndSeak plugin, ConfigManager config, MessageManager messages,
                             RoleManager roles, PhaseManager phases, BorderManager border,
                             Scoreboard board) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.roles = roles;
        this.phases = phases;
        this.border = border;
        this.board = board;
    }

    // ── Ein- und Ausschalten ────────────────────────────────────────────────

    public void start() {
        stop();

        if (!config.isScoreboardEnabled()) {
            return;
        }

        objective = board.registerNewObjective(OBJECTIVE_NAME, Criteria.DUMMY, Component.empty());
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);

        // Einmal pro Tick, damit die Animationen fluessig laufen. Der Inhalt
        // aendert sich dabei nur, wenn er sich wirklich geaendert hat.
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
        if (objective != null) {
            try {
                objective.unregister();
            } catch (IllegalStateException ignored) {
                // Bereits abgemeldet.
            }
            objective = null;
        }
        clearLineTeams();

        renderedTitle = null;
        renderedLines.clear();
    }

    /** Uebernimmt eine Aenderung an den Einstellungen, etwa aus dem Menue. */
    public void refresh() {
        start();
    }

    @Override
    public void onPhaseChanged(PhaseManager.Phase previous, PhaseManager.Phase current) {
        // Der Inhalt wird ohnehin laufend neu aufgebaut.
    }

    // ── Aufbau ──────────────────────────────────────────────────────────────

    private void tick() {
        if (objective == null) {
            return;
        }

        animationStep++;

        Component title = buildTitle();
        if (!title.equals(renderedTitle)) {
            objective.displayName(title);
            renderedTitle = title;
        }

        applyLines(buildLines());
    }

    private Component buildTitle() {
        return TextAnimator.render(
                config.getTitleText(),
                config.getTitleAnimation(),
                config.getTitleColor(),
                config.getTitleSecondaryColor(),
                animationStep / config.getTitleSpeed());
    }

    private List<Component> buildLines() {
        List<Component> lines = new ArrayList<>();

        lines.add(messages.get("scoreboard.line-phase",
                MessageManager.placeholder("phase", phaseName())));

        lines.add(messages.get("scoreboard.line-time",
                MessageManager.placeholder("zeit",
                        MessageManager.formatTime(phases.getRemainingSeconds()))));

        lines.add(messages.get("scoreboard.line-border",
                MessageManager.placeholder("status", borderStatus())));

        lines.add(Component.empty());

        lines.add(roleLine(RoleManager.Role.HIDER, roles.getLivingHiderCount()));
        lines.add(roleLine(RoleManager.Role.SEEKER, roles.getLivingSeekerCount()));

        if (config.isSponsorEnabled() && !config.getSponsorText().isEmpty()) {
            lines.add(Component.empty());
            lines.add(TextAnimator.render(
                    config.getSponsorText(),
                    config.getSponsorAnimation(),
                    config.getSponsorColor(),
                    config.getSponsorSecondaryColor(),
                    animationStep / config.getSponsorSpeed()));
        }

        return lines;
    }

    private Component roleLine(RoleManager.Role role, int amount) {
        return messages.get("scoreboard.line-role",
                MessageManager.placeholder("rolle", roles.getRoleDisplay(role)),
                MessageManager.placeholder("anzahl", amount));
    }

    private String phaseName() {
        String key = switch (phases.getPhase()) {
            case LOBBY -> "lobby";
            case HIDING -> "hiding";
            case SEEKING -> "seeking";
            case GAME_OVER -> "game-over";
        };
        return plainText(messages.get("scoreboard.phase-names." + key));
    }

    private Component borderStatus() {
        if (border.isSetupMode()) {
            return messages.get("scoreboard.border-status.setup");
        }
        if (phases.isPaused()) {
            return messages.get("scoreboard.border-status.paused");
        }
        return border.isShrinking()
                ? messages.get("scoreboard.border-status.shrinking")
                : messages.get("scoreboard.border-status.idle");
    }

    // ── Zeilen setzen ───────────────────────────────────────────────────────

    /**
     * Traegt die Zeilen ein. Der Text sitzt im Vorsatz eines Teams, dessen
     * Kennzeichen sich nie aendert - dadurch bleibt die Anzeige ruhig, statt
     * bei jeder Aktualisierung neu aufgebaut zu werden.
     */
    private void applyLines(List<Component> lines) {
        int count = Math.min(lines.size(), LINE_KEYS.length);

        for (int i = 0; i < count; i++) {
            Component line = lines.get(i);

            // Unveraendert? Dann auch kein Paket verschicken.
            if (i < renderedLines.size() && line.equals(renderedLines.get(i))) {
                continue;
            }

            // Oben die erste Zeile: hoechste Punktzahl zuerst.
            int score = count - i;
            String key = LINE_KEYS[i];

            Team team = board.getTeam(teamName(i));
            if (team == null) {
                team = board.registerNewTeam(teamName(i));
            }
            if (!team.hasEntry(key)) {
                team.addEntry(key);
            }
            team.prefix(line);

            objective.getScore(key).setScore(score);
        }

        // Zeilen abraeumen, die es nicht mehr gibt - etwa wenn die
        // Sponsorenzeile abgeschaltet wurde.
        for (int i = count; i < LINE_KEYS.length; i++) {
            board.resetScores(LINE_KEYS[i]);
            Team team = board.getTeam(teamName(i));
            if (team != null) {
                team.unregister();
            }
        }

        renderedLines.clear();
        renderedLines.addAll(lines);
    }

    private void clearLineTeams() {
        for (int i = 0; i < LINE_KEYS.length; i++) {
            board.resetScores(LINE_KEYS[i]);
            Team team = board.getTeam(teamName(i));
            if (team != null) {
                try {
                    team.unregister();
                } catch (IllegalStateException ignored) {
                    // Bereits abgemeldet.
                }
            }
        }
    }

    private static String teamName(int index) {
        return "hs_line_" + index;
    }

    private static String plainText(Component component) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(component);
    }
}
