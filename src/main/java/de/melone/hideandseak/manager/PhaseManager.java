package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;

/**
 * Der Ablauf einer Runde.
 *
 * <p>Es gibt genau zwei Wege in einen Phasenwechsel: den regulaeren, wenn die
 * Zeit ablaeuft oder die Runde entschieden ist, und den erzwungenen ueber
 * {@link #forcePhase}, den nur Verwaltende ausloesen. Damit ist an jeder Stelle
 * klar, warum sich der Zustand geaendert hat - in der Vorversion lief alles
 * durch einen einzigen grossen Verteiler.
 *
 * <p>Die Klasse kennt weder Weltgrenzen noch Anzeigetafeln. Sie meldet
 * Phasenwechsel, die zustaendigen Manager haengen sich daran.
 */
public class PhaseManager {

    public enum Phase {
        LOBBY,
        HIDING,
        SEEKING,
        GAME_OVER
    }

    /**
     * Wer auf den Rundenverlauf reagieren muss, haengt sich hier an - etwa die
     * Weltgrenze oder die Anzeigetafel. So bleibt der Ablauf frei von deren
     * Einzelheiten, und spaeter kann der Mod auf demselben Weg mithoeren.
     */
    public interface PhaseListener {

        void onPhaseChanged(Phase previous, Phase current);

        default void onPauseChanged(boolean paused) {
        }
    }

    /** Wodurch jemand aus der Runde ausgeschieden ist. */
    public enum EliminationReason {
        /** Von einem Suchenden mit der ausgeteilten Waffe getroffen. */
        FOUND,
        /** Zu lange ausserhalb der Weltgrenze. */
        BORDER,
        /** Lava, Sturz, Ersticken - alles, was das Plugin nicht abfaengt. */
        DEATH
    }

    /** Warum ein Rundenstart nicht geklappt hat. */
    public enum StartFailure {
        ROUND_ALREADY_RUNNING,
        LOBBY_SPAWN_MISSING,
        GAME_SPAWN_MISSING,
        NOT_ENOUGH_HIDERS,
        NOT_ENOUGH_SEEKERS
    }

    /**
     * Ergebnis eines Startversuchs. Bewusst kein einfaches Ja/Nein: Befehl,
     * Menue und spaeter der Mod sollen denselben Grund anzeigen koennen, ohne
     * die Pruefung zu wiederholen. In der Vorversion tat {@code /start} bei
     * falscher Phase schlicht gar nichts.
     *
     * @param failure {@code null}, wenn der Start geklappt hat
     * @param required geforderte Anzahl, nur bei zu wenigen Mitspielenden
     * @param actual   vorhandene Anzahl, nur bei zu wenigen Mitspielenden
     */
    public record StartResult(StartFailure failure, int required, int actual) {

        public boolean success() {
            return failure == null;
        }

        static StartResult ok() {
            return new StartResult(null, 0, 0);
        }

        static StartResult of(StartFailure failure) {
            return new StartResult(failure, 0, 0);
        }

        static StartResult tooFew(StartFailure failure, int required, int actual) {
            return new StartResult(failure, required, actual);
        }
    }

    private final HideAndSeak plugin;
    private final ConfigManager config;
    private final RoleManager roles;
    private final MessageManager messages;
    private final List<PhaseListener> listeners = new ArrayList<>();

    /** Wird nachgereicht, weil die Auswertung ihrerseits die Rollen braucht. */
    private StatsManager stats;

    private Phase phase = Phase.LOBBY;
    private int remainingSeconds;
    private boolean paused;

    private BukkitTask ticker;
    private BossBar bossBar;

    public PhaseManager(HideAndSeak plugin, ConfigManager config, RoleManager roles,
                        MessageManager messages) {
        this.plugin = plugin;
        this.config = config;
        this.roles = roles;
        this.messages = messages;
    }

    public void addListener(PhaseListener listener) {
        listeners.add(listener);
    }

    public void setStatsManager(StatsManager stats) {
        this.stats = stats;
    }

    // ── Zustand ─────────────────────────────────────────────────────────────

    public Phase getPhase() {
        return phase;
    }

    public boolean isRoundRunning() {
        return phase == Phase.HIDING || phase == Phase.SEEKING;
    }

    public int getRemainingSeconds() {
        return remainingSeconds;
    }

    public boolean isPaused() {
        return paused;
    }

    // ── Steuerung ───────────────────────────────────────────────────────────

    /**
     * Startet eine Runde, sofern alles bereit ist. Schlaegt die Pruefung fehl,
     * beschreibt das Ergebnis den Grund.
     */
    public StartResult startGame() {
        if (phase != Phase.LOBBY) {
            return StartResult.of(StartFailure.ROUND_ALREADY_RUNNING);
        }
        if (config.getLobbySpawn() == null) {
            return StartResult.of(StartFailure.LOBBY_SPAWN_MISSING);
        }
        if (config.getGameSpawn() == null) {
            return StartResult.of(StartFailure.GAME_SPAWN_MISSING);
        }

        // Ein Mindestwert von 0 schaltet die jeweilige Pruefung ab, damit sich
        // etwa das Schrumpfen der Weltgrenze auch alleine testen laesst.
        int neededHiders = config.getMinHiders();
        int hiders = roles.getHiders().size();
        if (hiders < neededHiders) {
            return StartResult.tooFew(StartFailure.NOT_ENOUGH_HIDERS, neededHiders, hiders);
        }

        int neededSeekers = config.getMinSeekers();
        int seekers = roles.getSeekers().size();
        if (seekers < neededSeekers) {
            return StartResult.tooFew(StartFailure.NOT_ENOUGH_SEEKERS, neededSeekers, seekers);
        }

        paused = false;
        transitionTo(Phase.HIDING);
        return StartResult.ok();
    }

    /**
     * Bricht die Runde ab und schickt alle zurueck in die Lobby.
     *
     * <p>Meldet sich nur, wenn tatsaechlich etwas abgebrochen wurde. Die
     * Vorversion verkuendete auch dann einen Abbruch, wenn gar nichts lief.
     */
    public void stopGame() {
        boolean wasRunning = phase != Phase.LOBBY;
        paused = false;

        // Als Abbruch festhalten, damit spaeter niemand ein halbes Ergebnis
        // fuer ein richtiges haelt.
        if (stats != null) {
            stats.onRoundEnd(true);
        }

        transitionTo(Phase.LOBBY);

        if (wasRunning) {
            messages.broadcast("game.round-stopped");
        }
    }

    /** Beendet die Runde regulaer, mit Auswertung. */
    public void endGame() {
        transitionTo(Phase.GAME_OVER);
    }

    /**
     * Springt gezielt in eine Phase und umgeht dabei den regulaeren Ablauf.
     * Ausschliesslich fuer Verwaltende gedacht.
     */
    public void forcePhase(Phase target) {
        plugin.getLogger().info("Phase wurde von Hand auf " + target + " gesetzt.");
        paused = false;
        transitionTo(target);
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
        updateBossBar();

        messages.broadcast(paused ? "game.paused" : "game.resumed");

        for (PhaseListener listener : listeners) {
            listener.onPauseChanged(paused);
        }
    }

    /**
     * Der einzige Weg, jemanden aus der Runde zu nehmen - ob durch einen
     * Treffer oder ausserhalb der Weltgrenze.
     *
     * <p>Bewusst zentral: In der Vorversion gab es zwei getrennte Wege, die
     * sich unterschiedlich verhielten, weshalb die Platzierung je nach
     * Ausscheidegrund unterschiedlich berechnet wurde.
     */
    public void eliminate(Player player, EliminationReason reason, Player by) {
        player.setGameMode(GameMode.SPECTATOR);
        player.setGlowing(false);

        if (stats != null) {
            stats.onElimination(player, reason, by);
        }

        checkForGameEnd();
    }

    /**
     * Das Gegenstueck: Holt jemanden zurueck ins Spiel, als Versteckter.
     *
     * <p>Gilt gleichermassen fuer vorab bestimmte Zuschauer wie fuer im Spiel
     * Ausgeschiedene - ein Suchender kann also auch Gnade zeigen.
     *
     * <p>Die Zahl der Versteckten steigt dadurch von selbst wieder an, weil sie
     * bei jeder Anzeige frisch ermittelt und nicht mitgezaehlt wird.
     */
    public void revive(Player player) {
        roles.setRole(player, RoleManager.Role.HIDER);
        player.setGameMode(GameMode.SURVIVAL);
        clearEffects(player);

        // Sonst stuende er in der Rangliste, obwohl er wieder mitspielt.
        if (stats != null) {
            stats.onRevive(player);
        }

        Location target = isRoundRunning() ? config.getGameSpawn() : config.getLobbySpawn();
        if (target != null) {
            player.teleport(target);
        }

        messages.send(player, "game.revived");
    }

    public boolean togglePause() {
        setPaused(!paused);
        return paused;
    }

    /**
     * Beendet die Runde, sobald niemand mehr versteckt ist.
     *
     * <p>Bewusst zentral, damit jede Situation sie ausloesen kann: ausgeschaltet,
     * ausserhalb der Weltgrenze - und ebenso ein Verbindungsabbruch. Genau der
     * fehlte in der Vorversion, weshalb eine Runde endlos weiterlaufen konnte.
     */
    public void checkForGameEnd() {
        if (phase != Phase.SEEKING) {
            return;
        }
        if (roles.getLivingHiderCount() == 0) {
            endGame();
        }
    }

    // ── Phasenwechsel ───────────────────────────────────────────────────────

    private void transitionTo(Phase target) {
        Phase previous = this.phase;
        this.phase = target;

        switch (target) {
            case LOBBY -> enterLobby();
            case HIDING -> enterHiding();
            case SEEKING -> enterSeeking();
            case GAME_OVER -> enterGameOver();
        }

        // Erst teleportieren, dann die Weltgrenze umstellen. Andersherum stuenden
        // Spieler kurz ausserhalb und naehmen Schaden - genau daran krankte der
        // Wechsel zurueck in die Lobby.
        //
        // Hat der Wechsel selbst schon einen weiteren ausgeloest, etwa weil die
        // Runde sofort entschieden war, hat der bereits Bescheid gesagt.
        if (this.phase == target) {
            for (PhaseListener listener : listeners) {
                listener.onPhaseChanged(previous, target);
            }
        }
    }

    private void enterLobby() {
        stopTicker();
        hideBossBar();

        roles.setGlowActive(false);

        // Zuschauer werden wieder Versteckte - anders als Versteckte und
        // Suchende bleibt diese Rolle bewusst nicht bestehen.
        roles.resetSpectators();

        Location lobby = config.getLobbySpawn();
        for (Player player : Bukkit.getOnlinePlayers()) {
            clearEffects(player);

            // Holt Ausgeschiedene und Nachzuegler zurueck ins Spiel. Wer im
            // Kreativmodus an der Karte baut, bleibt dabei unangetastet.
            if (player.getGameMode() == GameMode.SPECTATOR) {
                player.setGameMode(GameMode.SURVIVAL);
            }

            if (lobby != null) {
                player.teleport(lobby);
            }
        }

        // Die Rollenverteilung bleibt bewusst bestehen - zuruecksetzen laesst
        // sie sich gezielt ueber den entsprechenden Befehl.
    }

    private void enterHiding() {
        roles.setGlowActive(false);

        Location gameSpawn = config.getGameSpawn();
        for (Player hider : roles.getHiders()) {
            if (gameSpawn != null) {
                hider.teleport(gameSpawn);
            }
        }

        // Suchende kommen ebenfalls schon jetzt aufs Spielfeld - blind und
        // bewegungsunfaehig, sie bekommen also nichts mit. Blieben sie in der
        // Lobby, staenden sie ausserhalb der Spielfeld-Grenze und naehmen
        // Schaden, sobald diese gilt.
        for (Player seeker : roles.getSeekers()) {
            if (gameSpawn != null) {
                seeker.teleport(gameSpawn);
            }
            seeker.addPotionEffect(new PotionEffect(
                    PotionEffectType.BLINDNESS, PotionEffect.INFINITE_DURATION, 0, false, false));
        }

        if (stats != null) {
            stats.onRoundStart();
        }

        int duration = config.getHidingDuration();
        startPhaseTimer(duration, config.getCountdownColorHiding());

        messages.broadcast("game.hiding-started",
                MessageManager.placeholder("dauer", MessageManager.formatTime(duration)));
    }

    private void enterSeeking() {
        Location gameSpawn = config.getGameSpawn();
        for (Player seeker : roles.getSeekers()) {
            seeker.removePotionEffect(PotionEffectType.BLINDNESS);
            if (gameSpawn != null) {
                seeker.teleport(gameSpawn);
            }
        }

        roles.setGlowActive(true);

        startPhaseTimer(config.getSeekingDuration(),
                config.getCountdownColorSeeking());

        messages.broadcast("game.seeking-started");

        // Falls gar niemand versteckt ist, endet die Runde sofort wieder.
        checkForGameEnd();
    }

    private void enterGameOver() {
        stopTicker();
        hideBossBar();

        roles.setGlowActive(false);
        for (Player player : Bukkit.getOnlinePlayers()) {
            clearEffects(player);
        }

        messages.broadcast("game.round-ended");

        // Rangliste bekanntgeben, sobald die Runde abgeschlossen ist.
        if (stats != null) {
            StatsManager.Round round = stats.onRoundEnd(false);
            if (round != null) {
                broadcastRanking(round);
            }
        }

        // Zurueck in die Lobby, ohne dass jemand eingreifen muss. In der
        // Vorversion blieb das Spiel hier nach jeder Runde stehen.
        int delay = config.getGameOverDuration();
        if (delay <= 0) {
            transitionTo(Phase.LOBBY);
            return;
        }

        remainingSeconds = delay;
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (paused) {
                return;
            }
            remainingSeconds--;
            if (remainingSeconds <= 0) {
                transitionTo(Phase.LOBBY);
            }
        }, 20L, 20L);
    }

    // ── Zeitnahme ───────────────────────────────────────────────────────────

    private void startPhaseTimer(int seconds, BossBar.Color color) {
        stopTicker();

        remainingSeconds = seconds;
        showBossBar(color);

        ticker = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (paused) {
                return;
            }

            remainingSeconds--;
            updateBossBar();

            if (remainingSeconds <= 0) {
                advance();
            }
        }, 20L, 20L);
    }

    /** Der regulaere Weg zur naechsten Phase, wenn die Zeit abgelaufen ist. */
    private void advance() {
        switch (phase) {
            case HIDING -> transitionTo(Phase.SEEKING);
            case SEEKING -> transitionTo(Phase.GAME_OVER);
            case GAME_OVER -> transitionTo(Phase.LOBBY);
            case LOBBY -> stopTicker();
        }
    }

    private void stopTicker() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
    }

    // ── Fortschrittsleiste ──────────────────────────────────────────────────

    private void showBossBar(BossBar.Color color) {
        hideBossBar();

        if (!config.isCountdownEnabled()) {
            return;
        }

        bossBar = BossBar.bossBar(
                buildBossBarTitle(), 1.0f, color, config.getCountdownStyle());

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showBossBar(bossBar);
        }
    }

    private void updateBossBar() {
        if (bossBar == null) {
            return;
        }

        int total = phase == Phase.HIDING
                ? config.getHidingDuration()
                : config.getSeekingDuration();

        float progress = total <= 0
                ? 0f
                : Math.max(0f, Math.min(1f, (float) remainingSeconds / total));

        bossBar.progress(progress);
        bossBar.name(buildBossBarTitle());
    }

    private Component buildBossBarTitle() {
        String path = phase == PhaseManager.Phase.HIDING ? "bossbar.hiding" : "bossbar.seeking";

        Component title = messages.get(path, MessageManager.placeholder(
                "zeit", MessageManager.formatTime(remainingSeconds)));

        if (paused) {
            title = title.append(messages.get("bossbar.paused-suffix"));
        }
        return title;
    }

    private void hideBossBar() {
        if (bossBar == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.hideBossBar(bossBar);
        }
        bossBar = null;
    }

    // ── An- und Abmelden ────────────────────────────────────────────────────

    /**
     * Wer mitten in einer Runde dazukommt, schaut bis zur naechsten Runde zu -
     * sonst tauchte er unvermittelt auf der Karte auf. Beim Wechsel in die
     * Lobby holt {@link #enterLobby()} ihn automatisch zurueck ins Spiel.
     */
    public void handlePlayerJoin(Player player) {
        if (isRoundRunning() || phase == Phase.GAME_OVER) {
            player.setGameMode(GameMode.SPECTATOR);
            messages.send(player, "game.joined-during-round");
        }

        if (bossBar != null) {
            player.showBossBar(bossBar);
        }
    }

    /** Prueft nach einem Verbindungsabbruch, ob die Runde damit entschieden ist. */
    public void handlePlayerQuit(Player player) {
        if (bossBar != null) {
            player.hideBossBar(bossBar);
        }
        // Der Spieler zaehlt hier noch als online, deshalb einen Tick spaeter.
        Bukkit.getScheduler().runTask(plugin, this::checkForGameEnd);
    }

    // ── Aufraeumen ──────────────────────────────────────────────────────────

    public void shutdown() {
        stopTicker();
        hideBossBar();
    }

    private void clearEffects(Player player) {
        player.removePotionEffect(PotionEffectType.BLINDNESS);
    }

    /** Gibt die Rangliste im Chat aus - die ersten zehn Plaetze. */
    private void broadcastRanking(StatsManager.Round round) {
        messages.broadcast("stats.header");

        int shown = 0;
        for (StatsManager.Rank rank : round.ranking()) {
            if (shown++ >= 10) {
                break;
            }
            messages.broadcast(rank.survived() ? "stats.line-survived" : "stats.line-eliminated",
                    MessageManager.placeholder("platz", rank.place()),
                    MessageManager.placeholder("spieler", String.join(", ", rank.players())));
        }

        if (round.ranking().isEmpty()) {
            messages.broadcast("stats.nobody");
        }
    }
}
