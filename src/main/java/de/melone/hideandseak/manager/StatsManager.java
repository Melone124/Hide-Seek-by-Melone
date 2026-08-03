package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Auswertung und Verlauf der Runden.
 *
 * <p>Jede Runde wird als eigene Datei unter {@code plugins/HideAndSeak/rounds/}
 * abgelegt - strukturiert und wieder einlesbar, statt als fortlaufender Text
 * wie in der Vorversion.
 *
 * <p>Geschrieben wird erst am Ende, in einem Zug. Damit gibt es keine offene
 * Datei, die bei einem Abbruch haengenbleiben koennte: In der Vorversion wurde
 * die Datei nur beim regulaeren Ende geschlossen, ein {@code /stop} liess sie
 * offen zurueck.
 */
public class StatsManager {

    private static final DateTimeFormatter FILE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter READABLE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    /** Ein Ausscheiden, mit allem, was dazu gehoert. */
    public record Elimination(String player, PhaseManager.EliminationReason reason,
                              String by, int atSecond) {
    }

    /** Ein Platz in der Rangliste. Mehrere Ueberlebende teilen sich Platz eins. */
    public record Rank(int place, List<String> players, boolean survived) {
    }

    /** Eine abgeschlossene Runde. */
    public record Round(LocalDateTime started, LocalDateTime ended, boolean aborted,
                        List<String> hiders, List<String> seekers,
                        List<Elimination> eliminations, List<String> survivors) {

        public int durationSeconds() {
            return ended == null ? 0 : (int) Duration.between(started, ended).getSeconds();
        }

        /**
         * Die Rangliste. Wer ueberlebt hat, teilt sich Platz eins; danach
         * folgen die Ausgeschiedenen in umgekehrter Reihenfolge - wer am
         * laengsten durchhielt, steht weiter oben.
         */
        public List<Rank> ranking() {
            List<Rank> ranks = new ArrayList<>();

            if (!survivors.isEmpty()) {
                ranks.add(new Rank(1, List.copyOf(survivors), true));
            }

            int place = survivors.size() + 1;
            List<Elimination> reversed = new ArrayList<>(eliminations);
            Collections.reverse(reversed);

            for (Elimination elimination : reversed) {
                ranks.add(new Rank(place, List.of(elimination.player()), false));
                place++;
            }
            return ranks;
        }
    }

    private final HideAndSeak plugin;
    private final RoleManager roles;
    private final File folder;

    // Aufzeichnung der laufenden Runde
    private LocalDateTime startedAt;
    private List<String> startHiders = List.of();
    private List<String> startSeekers = List.of();
    private final List<Elimination> eliminations = new ArrayList<>();
    private boolean recording;

    private Round lastRound;

    public StatsManager(HideAndSeak plugin, RoleManager roles) {
        this.plugin = plugin;
        this.roles = roles;
        this.folder = new File(plugin.getDataFolder(), "rounds");
    }

    // ── Aufzeichnung ────────────────────────────────────────────────────────

    /** Beginnt die Aufzeichnung, beim Start der Versteckphase. */
    public void onRoundStart() {
        startedAt = LocalDateTime.now();
        startHiders = names(roles.getHiders());
        startSeekers = names(roles.getSeekers());
        eliminations.clear();
        recording = true;
    }

    public void onElimination(Player player, PhaseManager.EliminationReason reason, Player by) {
        if (!recording) {
            return;
        }

        // Nur Versteckte werden gewertet. Suchende koennen zwar ebenfalls
        // ausscheiden, etwa ausserhalb der Weltgrenze, stehen aber nicht im
        // Wettbewerb ums Ueberleben und gehoeren damit nicht in die Rangliste.
        if (!roles.isHider(player)) {
            return;
        }

        eliminations.add(new Elimination(
                player.getName(), reason, by == null ? null : by.getName(), elapsedSeconds()));
    }

    /**
     * Nimmt ein Ausscheiden zurueck, wenn jemand wiederbelebt wurde - sonst
     * stuende er in der Rangliste, obwohl er noch mitspielt.
     */
    public void onRevive(Player player) {
        eliminations.removeIf(entry -> entry.player().equals(player.getName()));
    }

    /**
     * Schliesst die Runde ab und legt sie ab.
     *
     * @param aborted ob abgebrochen wurde - dann gibt es keine Rangliste
     * @return die abgeschlossene Runde, oder {@code null}, wenn gar keine lief
     */
    public Round onRoundEnd(boolean aborted) {
        if (!recording) {
            return null;
        }
        recording = false;

        Round round = new Round(
                startedAt,
                LocalDateTime.now(),
                aborted,
                startHiders,
                startSeekers,
                List.copyOf(eliminations),
                aborted ? List.of() : names(roles.getLivingHiders()));

        lastRound = round;
        save(round);
        return round;
    }

    public Round getLastRound() {
        return lastRound;
    }

    public boolean isRecording() {
        return recording;
    }

    // ── Ablage ──────────────────────────────────────────────────────────────

    private void save(Round round) {
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("Konnte den Ordner fuer die Runden nicht anlegen.");
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("started", round.started().format(READABLE));
        yaml.set("ended", round.ended().format(READABLE));
        yaml.set("duration-seconds", round.durationSeconds());
        yaml.set("aborted", round.aborted());
        yaml.set("roles.hiders", round.hiders());
        yaml.set("roles.seekers", round.seekers());
        yaml.set("survivors", round.survivors());

        List<String> entries = new ArrayList<>();
        for (Elimination elimination : round.eliminations()) {
            entries.add(elimination.atSecond() + "s  " + elimination.player()
                    + "  " + elimination.reason()
                    + (elimination.by() == null ? "" : "  durch " + elimination.by()));
        }
        yaml.set("eliminations", entries);

        File file = new File(folder, round.started().format(FILE_FORMAT) + ".yml");
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Runde konnte nicht gespeichert werden: " + ex.getMessage());
        }
    }

    // ── Hilfsmittel ─────────────────────────────────────────────────────────

    private int elapsedSeconds() {
        return startedAt == null ? 0 : (int) Duration.between(startedAt, LocalDateTime.now()).getSeconds();
    }

    private static List<String> names(List<Player> players) {
        List<String> names = new ArrayList<>();
        for (Player player : players) {
            names.add(player.getName());
        }
        return names;
    }

    public static String formatDate(LocalDateTime time) {
        return time.format(READABLE);
    }
}
