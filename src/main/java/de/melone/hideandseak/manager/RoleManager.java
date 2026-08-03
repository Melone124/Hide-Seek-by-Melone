package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Verwaltet, wer versteckt und wer sucht.
 *
 * <p>Es gibt genau zwei Rollen, und <b>Versteckter ist der Standard</b>: Wer
 * nichts zugewiesen bekommt, versteckt sich. Gespeichert werden deshalb nur die
 * Suchenden - alle anderen ergeben sich von selbst, auch Spieler, die noch nie
 * auf dem Server waren.
 *
 * <p>Die Zuteilung bleibt ueber Runden hinweg bestehen. Zurueckgesetzt wird sie
 * nur bewusst ueber {@link #resetRoles()}.
 *
 * <p>Faerbung, Namensschilder und Leuchten laufen ueber zwei Bukkit-Teams. Das
 * Spielbrett wird von aussen hereingereicht, damit es keine Rolle spielt, in
 * welcher Reihenfolge die Manager erzeugt werden.
 */
public class RoleManager {

    /** Rolle eines Spielers. Jeder hat genau eine, Versteckter ist der Standard. */
    public enum Role {
        HIDER,
        SEEKER,
        /** Sieht zu, spielt nicht mit. Wird nach jeder Runde wieder Versteckter. */
        SPECTATOR
    }

    private static final String TEAM_HIDER = "hs_hider";
    private static final String TEAM_SEEKER = "hs_seeker";
    private static final String TEAM_SPECTATOR = "hs_spectator";

    private final ConfigManager config;
    private final Scoreboard board;

    /** Kennzeichnet die ausgeteilte Waffe, damit eine nachgebaute nicht zaehlt. */
    private final NamespacedKey swordKey;

    /**
     * Abweichungen vom Standard. Wer hier nicht steht, ist Versteckter - das
     * gilt auch fuer Spieler, die noch nie auf dem Server waren.
     */
    private final Map<UUID, Role> assigned = new HashMap<>();

    private final Team hiderTeam;
    private final Team seekerTeam;
    private final Team spectatorTeam;

    /** Ob Suchende gerade leuchten duerfen - waehrend der Suchphase. */
    private boolean glowActive;

    public RoleManager(HideAndSeak plugin, ConfigManager config, Scoreboard board) {
        this.config = config;
        this.board = board;
        this.swordKey = new NamespacedKey(plugin, "seeker_sword");

        this.hiderTeam = createTeam(TEAM_HIDER);
        this.seekerTeam = createTeam(TEAM_SEEKER);
        this.spectatorTeam = createTeam(TEAM_SPECTATOR);

        applySettings();
    }

    // ── Zuteilung ───────────────────────────────────────────────────────────

    public Role getRole(Player player) {
        return assigned.getOrDefault(player.getUniqueId(), Role.HIDER);
    }

    public boolean isHider(Player player) {
        return getRole(player) == Role.HIDER;
    }

    public boolean isSeeker(Player player) {
        return getRole(player) == Role.SEEKER;
    }

    public boolean isSpectator(Player player) {
        return getRole(player) == Role.SPECTATOR;
    }

    /** Ernennt jemanden zum Suchenden und teilt die Waffe aus. */
    public void makeSeeker(Player player) {
        setRole(player, Role.SEEKER);
    }

    /** Macht jemanden wieder zum Versteckten und nimmt die Waffe ab. */
    public void makeHider(Player player) {
        setRole(player, Role.HIDER);
    }

    public void setRole(Player player, Role role) {
        if (role == Role.HIDER) {
            assigned.remove(player.getUniqueId());
        } else {
            assigned.put(player.getUniqueId(), role);
        }

        applyTeam(player);

        if (role == Role.SEEKER) {
            giveSeekerSword(player);
        } else {
            removeSeekerSword(player);
        }

        // Zuschauer sein heisst zusehen - der Spielmodus gehoert zur Rolle.
        // Der Weg zurueck laeuft ueber PhaseManager.revive(), weil dort auch
        // das Teleportieren sitzt.
        if (role == Role.SPECTATOR) {
            player.setGameMode(GameMode.SPECTATOR);
        }

        updateGlow(player);
    }

    /**
     * Macht alle Zuschauer wieder zu Versteckten.
     *
     * <p>Laeuft beim Wechsel in die Lobby: Versteckte und Suchende bleiben, wie
     * sie sind, Zuschauer nicht - sonst bliebe jemand versehentlich dauerhaft
     * draussen.
     */
    public void resetSpectators() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isSpectator(player)) {
                setRole(player, Role.HIDER);
            }
        }
        assigned.values().removeIf(role -> role == Role.SPECTATOR);
    }

    /**
     * Losst {@code count} Suchende aus allen Spielern auf dem Server aus. Alle
     * uebrigen werden Versteckte.
     *
     * @return die neu ausgelosten Suchenden
     */
    public List<Player> assignRandomSeekers(int count) {
        List<Player> pool = new ArrayList<>(Bukkit.getOnlinePlayers());
        Collections.shuffle(pool);

        int amount = Math.max(0, Math.min(count, pool.size()));
        List<Player> chosen = new ArrayList<>(pool.subList(0, amount));

        for (Player player : pool) {
            setRole(player, chosen.contains(player) ? Role.SEEKER : Role.HIDER);
        }
        return chosen;
    }

    /**
     * Macht alle wieder zu Versteckten. Passiert bewusst nur auf Zuruf - die
     * Aufstellung bleibt sonst ueber Runden hinweg erhalten.
     */
    public void resetRoles() {
        assigned.clear();

        for (Player player : Bukkit.getOnlinePlayers()) {
            removeSeekerSword(player);
            player.setGlowing(false);
            applyTeam(player);
        }

        // Eintraege von Spielern loesen, die gerade offline sind - sonst blieben
        // sie im Team haengen und faerbten den Namen bei Rueckkehr weiter.
        clearOfflineEntries(seekerTeam);
        clearOfflineEntries(spectatorTeam);
    }

    // ── Abfragen ────────────────────────────────────────────────────────────

    public List<Player> getHiders() {
        return playersWithRole(Role.HIDER, false);
    }

    public List<Player> getSeekers() {
        return playersWithRole(Role.SEEKER, false);
    }

    public List<Player> getSpectators() {
        return playersWithRole(Role.SPECTATOR, false);
    }

    /**
     * Versteckte, die noch im Spiel sind. Ausgeschiedene und Nachzuegler sind
     * Zuschauer und zaehlen nicht mit.
     */
    public List<Player> getLivingHiders() {
        return playersWithRole(Role.HIDER, true);
    }

    /**
     * Suchende, die noch im Spiel sind. Auch Suchende koennen ausscheiden, etwa
     * ausserhalb der Weltgrenze. In der Vorversion wurden sie danach weiter
     * mitgezaehlt, sodass die Anzeige falsche Zahlen zeigte.
     */
    public List<Player> getLivingSeekers() {
        return playersWithRole(Role.SEEKER, true);
    }

    public int getLivingHiderCount() {
        return getLivingHiders().size();
    }

    public int getLivingSeekerCount() {
        return getLivingSeekers().size();
    }

    private List<Player> playersWithRole(Role role, boolean onlyAlive) {
        List<Player> result = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (getRole(player) != role) {
                continue;
            }
            if (onlyAlive && player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            result.add(player);
        }
        return result;
    }

    // ── Anzeige der Rollen ──────────────────────────────────────────────────

    /** Name der Rolle, wie er konfiguriert ist. */
    public String getRoleName(Role role) {
        return switch (role) {
            case SEEKER -> config.getSeekerName();
            case SPECTATOR -> config.getSpectatorName();
            case HIDER -> config.getHiderName();
        };
    }

    public NamedTextColor getRoleColor(Role role) {
        return switch (role) {
            case SEEKER -> config.getSeekerColor();
            case SPECTATOR -> config.getSpectatorColor();
            case HIDER -> config.getHiderColor();
        };
    }

    /** Der Rollenname, fertig eingefaerbt. */
    public Component getRoleDisplay(Role role) {
        return Component.text(getRoleName(role), getRoleColor(role));
    }

    // ── Waffe der Suchenden ─────────────────────────────────────────────────

    /** Gibt die markierte Waffe aus, sofern der Spieler sie nicht schon hat. */
    public void giveSeekerSword(Player player) {
        if (hasSeekerSword(player)) {
            return;
        }

        ItemStack sword = new ItemStack(config.getSeekerSwordMaterial());
        ItemMeta meta = sword.getItemMeta();
        if (meta != null) {
            meta.displayName(config.getSeekerSwordName());
            meta.getPersistentDataContainer().set(swordKey, PersistentDataType.BYTE, (byte) 1);
            sword.setItemMeta(meta);
        }

        player.getInventory().addItem(sword);
    }

    /**
     * Ob dieser Gegenstand die ausgeteilte Waffe ist. Erkannt wird sie an einer
     * unsichtbaren Markierung, nicht am Material oder Namen - eine selbst
     * gecraftete Waffe desselben Typs zaehlt also nicht.
     */
    public boolean isSeekerSword(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer()
                .has(swordKey, PersistentDataType.BYTE);
    }

    private boolean hasSeekerSword(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isSeekerSword(item)) {
                return true;
            }
        }
        return false;
    }

    /** Entfernt die ausgeteilte Waffe wieder. */
    public void removeSeekerSword(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (isSeekerSword(contents[slot])) {
                player.getInventory().setItem(slot, null);
            }
        }
    }

    // ── Darstellung ─────────────────────────────────────────────────────────

    /**
     * Schaltet das Leuchten der Suchenden ein oder aus. Sichtbar wird es nur,
     * wenn es zusaetzlich in der Konfiguration erlaubt ist.
     */
    public void setGlowActive(boolean active) {
        this.glowActive = active;
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateGlow(player);
        }
    }

    private void updateGlow(Player player) {
        boolean shouldGlow = glowActive
                && config.isSeekerGlowing()
                && isSeeker(player)
                && player.getGameMode() != GameMode.SPECTATOR;
        player.setGlowing(shouldGlow);
    }

    /** Uebernimmt geaenderte Einstellungen, etwa Namen, Farben oder Namensschilder. */
    public void applySettings() {
        // Die Rolle steht als fetter, farbiger Vorsatz vor dem Namen. Der Name
        // selbst bleibt in seiner gewohnten Farbe - so bleibt erkennbar, wer da
        // steht, und die Rolle springt trotzdem ins Auge.
        applyPrefix(hiderTeam, Role.HIDER);
        applyPrefix(seekerTeam, Role.SEEKER);
        applyPrefix(spectatorTeam, Role.SPECTATOR);

        Team.OptionStatus status = config.isNametagVisibility()
                ? Team.OptionStatus.ALWAYS
                : Team.OptionStatus.NEVER;
        hiderTeam.setOption(Team.Option.NAME_TAG_VISIBILITY, status);

        for (Player player : Bukkit.getOnlinePlayers()) {
            applyTeam(player);
            updateGlow(player);
        }
    }

    /** Setzt den Vorsatz "<b>Rolle</b> | " vor die Namen eines Teams. */
    private void applyPrefix(Team team, Role role) {
        team.prefix(Component.text(getRoleName(role))
                .color(getRoleColor(role))
                .decorate(TextDecoration.BOLD)
                .append(Component.text(" | ", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.BOLD, false)));

        // Der Name selbst bleibt unveraendert - nur der Vorsatz ist farbig.
        team.color(NamedTextColor.WHITE);
    }

    private void applyTeam(Player player) {
        String entry = player.getName();
        Team target = switch (getRole(player)) {
            case SEEKER -> seekerTeam;
            case SPECTATOR -> spectatorTeam;
            case HIDER -> hiderTeam;
        };

        for (Team team : new Team[]{hiderTeam, seekerTeam, spectatorTeam}) {
            if (team != target) {
                team.removeEntry(entry);
            }
        }
        target.addEntry(entry);
    }

    // ── An- und Abmelden ────────────────────────────────────────────────────

    /** Stellt Spielbrett und Teamzugehoerigkeit beim Betreten wieder her. */
    public void onPlayerJoin(Player player) {
        player.setScoreboard(board);
        applyTeam(player);
        updateGlow(player);
    }

    // ── Aufraeumen ──────────────────────────────────────────────────────────

    private void clearOfflineEntries(Team team) {
        Set<String> online = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            online.add(player.getName());
        }
        for (String entry : new ArrayList<>(team.getEntries())) {
            if (!online.contains(entry)) {
                team.removeEntry(entry);
            }
        }
    }

    /** Loest die Teams wieder auf, damit beim Neuladen nichts zurueckbleibt. */
    public void shutdown() {
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setGlowing(false);
            // Zurueck auf das Standard-Spielbrett, sonst haengen die Spieler
            // nach einem Neuladen an einem Brett, das es nicht mehr gibt.
            player.setScoreboard(main);
        }
        unregister(hiderTeam);
        unregister(seekerTeam);
        unregister(spectatorTeam);
    }

    private void unregister(Team team) {
        try {
            team.unregister();
        } catch (IllegalStateException ignored) {
            // Bereits abgemeldet - etwa weil das Spielbrett schon weg ist.
        }
    }

    private Team createTeam(String name) {
        Team existing = board.getTeam(name);
        if (existing != null) {
            existing.unregister();
        }

        Team team = board.registerNewTeam(name);
        // Schaden untereinander regelt der CombatListener, nicht das Team.
        team.setAllowFriendlyFire(true);
        return team;
    }
}
