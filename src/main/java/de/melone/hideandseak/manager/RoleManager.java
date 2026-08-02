package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import net.kyori.adventure.text.format.NamedTextColor;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Verwaltet, wer versteckt und wer sucht.
 *
 * <p>Die Zuteilung erfolgt bewusst von Hand und wird nur im Speicher gehalten -
 * Runden sind kurzlebig, ein Serverneustart mittendrin ist ohnehin ein Abbruch.
 *
 * <p>Faerbung, Namensschilder und Leuchten laufen ueber zwei Bukkit-Teams. Das
 * Spielbrett wird von aussen hereingereicht, damit es keine Rolle spielt, in
 * welcher Reihenfolge die Manager erzeugt werden. In der Vorversion war genau
 * das eine Stolperfalle: Der RoleManager setzte voraus, dass der
 * ScoreboardManager vorher lief.
 */
public class RoleManager {

    /** Rolle eines Spielers. Jeder hat genau eine. */
    public enum Role {
        HIDER,
        SEEKER,
        NONE
    }

    private static final String TEAM_HIDER = "hs_hider";
    private static final String TEAM_SEEKER = "hs_seeker";

    private final ConfigManager config;
    private final Scoreboard board;

    /** Kennzeichnet die ausgeteilte Waffe, damit eine nachgebaute nicht zaehlt. */
    private final NamespacedKey swordKey;

    private final Map<UUID, Role> roles = new HashMap<>();
    private final Team hiderTeam;
    private final Team seekerTeam;

    /** Ob Suchende gerade leuchten duerfen - waehrend der Suchphase. */
    private boolean glowActive;

    public RoleManager(HideAndSeak plugin, ConfigManager config, Scoreboard board) {
        this.config = config;
        this.board = board;
        this.swordKey = new NamespacedKey(plugin, "seeker_sword");

        this.hiderTeam = createTeam(TEAM_HIDER, NamedTextColor.GRAY);
        this.seekerTeam = createTeam(TEAM_SEEKER, NamedTextColor.RED);

        applySettings();
    }

    // ── Zuteilung ───────────────────────────────────────────────────────────

    public Role getRole(Player player) {
        return roles.getOrDefault(player.getUniqueId(), Role.NONE);
    }

    public boolean isHider(Player player) {
        return getRole(player) == Role.HIDER;
    }

    public boolean isSeeker(Player player) {
        return getRole(player) == Role.SEEKER;
    }

    /**
     * Weist eine Rolle zu. Eine vorherige Rolle wird dabei ersetzt, niemand hat
     * also je zwei.
     */
    public void setRole(Player player, Role role) {
        clearVisuals(player);

        if (role == Role.NONE) {
            roles.remove(player.getUniqueId());
            return;
        }

        roles.put(player.getUniqueId(), role);

        if (role == Role.HIDER) {
            hiderTeam.addEntry(player.getName());
        } else {
            seekerTeam.addEntry(player.getName());
            giveSeekerSword(player);
            updateGlow(player);
        }
    }

    public void removeRole(Player player) {
        setRole(player, Role.NONE);
    }

    /**
     * Nimmt allen ihre Rolle. Wird beim Rundenende und beim Abbruch aufgerufen -
     * in der Vorversion gab es diese Methode zwar, sie wurde aber nirgends
     * benutzt, sodass Rollen ueber beliebig viele Runden hinweg bestehen blieben.
     */
    public void clearAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setGlowing(false);
            removeSeekerSword(player);
        }

        // Auch Eintraege von Spielern loesen, die gerade offline sind - sonst
        // blieben sie im Team haengen und faerbten den Namen bei Rueckkehr weiter.
        clearEntries(hiderTeam);
        clearEntries(seekerTeam);

        roles.clear();
    }

    private void clearEntries(Team team) {
        for (String entry : new ArrayList<>(team.getEntries())) {
            team.removeEntry(entry);
        }
    }

    // ── Abfragen ────────────────────────────────────────────────────────────

    public List<Player> getHiders() {
        return playersWithRole(Role.HIDER, false);
    }

    public List<Player> getSeekers() {
        return playersWithRole(Role.SEEKER, false);
    }

    /**
     * Versteckte, die noch im Spiel sind. Ausgeschiedene sind Zuschauer und
     * zaehlen nicht mit.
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

    /** Entfernt die ausgeteilte Waffe wieder, etwa beim Rundenende. */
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

    /** Uebernimmt geaenderte Einstellungen, etwa aus dem Menue. */
    public void applySettings() {
        Team.OptionStatus status = config.isNametagVisibility()
                ? Team.OptionStatus.ALWAYS
                : Team.OptionStatus.NEVER;
        hiderTeam.setOption(Team.Option.NAME_TAG_VISIBILITY, status);

        for (Player player : Bukkit.getOnlinePlayers()) {
            updateGlow(player);
        }
    }

    // ── An- und Abmelden ────────────────────────────────────────────────────

    /** Stellt Spielbrett und Teamzugehoerigkeit beim Betreten wieder her. */
    public void onPlayerJoin(Player player) {
        player.setScoreboard(board);

        switch (getRole(player)) {
            case HIDER -> hiderTeam.addEntry(player.getName());
            case SEEKER -> {
                seekerTeam.addEntry(player.getName());
                updateGlow(player);
            }
            case NONE -> {
            }
        }
    }

    // ── Aufraeumen ──────────────────────────────────────────────────────────

    private void clearVisuals(Player player) {
        hiderTeam.removeEntry(player.getName());
        seekerTeam.removeEntry(player.getName());
        player.setGlowing(false);
        removeSeekerSword(player);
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
    }

    private void unregister(Team team) {
        try {
            team.unregister();
        } catch (IllegalStateException ignored) {
            // Bereits abgemeldet - etwa weil das Spielbrett schon weg ist.
        }
    }

    private Team createTeam(String name, NamedTextColor color) {
        Team existing = board.getTeam(name);
        if (existing != null) {
            existing.unregister();
        }

        Team team = board.registerNewTeam(name);
        team.color(color);
        // Schaden untereinander regelt der CombatListener, nicht das Team.
        team.setAllowFriendlyFire(true);
        return team;
    }
}
