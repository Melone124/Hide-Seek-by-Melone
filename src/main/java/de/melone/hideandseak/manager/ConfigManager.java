package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.util.TextAnimator;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Locale;

/**
 * Zentraler, typisierter Zugriff auf die {@code config.yml}.
 *
 * <p>Alle anderen Klassen lesen und schreiben Einstellungen ausschliesslich
 * hierueber - nirgends sonst stehen Config-Pfade im Code. Das verhindert
 * vertippte Pfade und uneinheitliche Standardwerte.
 *
 * <p>Jeder Setter schreibt den Wert sofort in die Datei. In der Vorversion
 * wurden zur Laufzeit geaenderte Werte teilweise nur im Speicher gehalten und
 * beim naechsten Phasenwechsel oder Neustart stillschweigend verworfen.
 */
public class ConfigManager {

    private final HideAndSeak plugin;

    public ConfigManager(HideAndSeak plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
    }

    /** Liest die Datei neu ein (fuer einen spaeteren /reload-Befehl). */
    public void reload() {
        plugin.reloadConfig();
    }

    // ── Spawns ──────────────────────────────────────────────────────────────

    public Location getLobbySpawn() {
        return readLocation("lobby-spawn");
    }

    public void setLobbySpawn(Location location) {
        writeLocation("lobby-spawn", location);
    }

    public Location getGameSpawn() {
        return readLocation("game-spawn");
    }

    public void setGameSpawn(Location location) {
        writeLocation("game-spawn", location);
    }

    /**
     * Welt der Lobby. Die Weltgrenze der Lobby gilt fuer genau diese Welt.
     *
     * @return die Welt oder {@code null}, wenn der Spawn nicht gesetzt ist
     */
    public World getLobbyWorld() {
        Location spawn = getLobbySpawn();
        return spawn == null ? null : spawn.getWorld();
    }

    /**
     * Welt des Spielfelds. Liegt ueblicherweise - wie bei einer gebauten Map
     * mit mehreren Bereichen - in derselben Welt wie die Lobby.
     *
     * @return die Welt oder {@code null}, wenn der Spawn nicht gesetzt ist
     */
    public World getGameWorld() {
        Location spawn = getGameSpawn();
        return spawn == null ? null : spawn.getWorld();
    }

    // ── Phasendauern ────────────────────────────────────────────────────────

    public int getHidingDuration() {
        return Math.max(1, cfg().getInt("phases.hiding-duration", 60));
    }

    public void setHidingDuration(int seconds) {
        set("phases.hiding-duration", Math.max(1, seconds));
    }

    public int getSeekingDuration() {
        return Math.max(1, cfg().getInt("phases.seeking-duration", 300));
    }

    public void setSeekingDuration(int seconds) {
        set("phases.seeking-duration", Math.max(1, seconds));
    }

    public int getGameOverDuration() {
        return Math.max(0, cfg().getInt("phases.game-over-duration", 15));
    }

    public void setGameOverDuration(int seconds) {
        set("phases.game-over-duration", Math.max(0, seconds));
    }

    // ── Countdown-Anzeige ───────────────────────────────────────────────────

    public boolean isCountdownEnabled() {
        return cfg().getBoolean("countdown.enabled", true);
    }

    public void setCountdownEnabled(boolean enabled) {
        set("countdown.enabled", enabled);
    }

    public BossBar.Color getCountdownColorHiding() {
        return parseEnum(BossBar.Color.class, "countdown.color-hiding", BossBar.Color.GREEN);
    }

    public void setCountdownColorHiding(BossBar.Color color) {
        set("countdown.color-hiding", color.name().toLowerCase(Locale.ROOT));
    }

    public BossBar.Color getCountdownColorSeeking() {
        return parseEnum(BossBar.Color.class, "countdown.color-seeking", BossBar.Color.RED);
    }

    public void setCountdownColorSeeking(BossBar.Color color) {
        set("countdown.color-seeking", color.name().toLowerCase(Locale.ROOT));
    }

    public BossBar.Overlay getCountdownStyle() {
        return parseEnum(BossBar.Overlay.class, "countdown.style", BossBar.Overlay.PROGRESS);
    }

    public void setCountdownStyle(BossBar.Overlay overlay) {
        set("countdown.style", overlay.name().toLowerCase(Locale.ROOT));
    }

    // ── Rollen ──────────────────────────────────────────────────────────────

    public String getHiderName() {
        return cfg().getString("roles.hider.name", "Hider");
    }

    public void setHiderName(String name) {
        set("roles.hider.name", name);
    }

    public NamedTextColor getHiderColor() {
        return parseColor("roles.hider.color", NamedTextColor.GRAY);
    }

    public void setHiderColor(NamedTextColor color) {
        set("roles.hider.color", colorName(color));
    }

    public String getSeekerName() {
        return cfg().getString("roles.seeker.name", "Seeker");
    }

    public void setSeekerName(String name) {
        set("roles.seeker.name", name);
    }

    public NamedTextColor getSeekerColor() {
        return parseColor("roles.seeker.color", NamedTextColor.RED);
    }

    public void setSeekerColor(NamedTextColor color) {
        set("roles.seeker.color", colorName(color));
    }

    public String getSpectatorName() {
        return cfg().getString("roles.spectator.name", "Zuschauer");
    }

    public void setSpectatorName(String name) {
        set("roles.spectator.name", name);
    }

    public NamedTextColor getSpectatorColor() {
        return parseColor("roles.spectator.color", NamedTextColor.DARK_GRAY);
    }

    public void setSpectatorColor(NamedTextColor color) {
        set("roles.spectator.color", colorName(color));
    }

    // ── Spielstart ──────────────────────────────────────────────────────────

    /** Mindestzahl Versteckter; {@code 0} schaltet die Pruefung ab. */
    public int getMinHiders() {
        return Math.max(0, cfg().getInt("start.min-hiders", 1));
    }

    public void setMinHiders(int amount) {
        set("start.min-hiders", Math.max(0, amount));
    }

    /** Mindestzahl Suchender; {@code 0} schaltet die Pruefung ab. */
    public int getMinSeekers() {
        return Math.max(0, cfg().getInt("start.min-seekers", 1));
    }

    public void setMinSeekers(int amount) {
        set("start.min-seekers", Math.max(0, amount));
    }

    // ── Darstellung ─────────────────────────────────────────────────────────

    public boolean isNametagVisibility() {
        return cfg().getBoolean("settings.nametag-visibility", true);
    }

    public void setNametagVisibility(boolean visible) {
        set("settings.nametag-visibility", visible);
    }

    public boolean isSeekerGlowing() {
        return cfg().getBoolean("settings.seeker-glowing", false);
    }

    public void setSeekerGlowing(boolean glowing) {
        set("settings.seeker-glowing", glowing);
    }

    // ── Ausruestung der Suchenden ───────────────────────────────────────────

    public Material getSeekerSwordMaterial() {
        String raw = cfg().getString("seeker-sword.material", "NETHERITE_SWORD");
        Material material = Material.matchMaterial(raw);
        if (material == null) {
            plugin.getLogger().warning("Unbekanntes Material '" + raw
                    + "' bei seeker-sword.material - benutze NETHERITE_SWORD.");
            return Material.NETHERITE_SWORD;
        }
        return material;
    }

    /** Anzeigename der Waffe, fertig formatiert. */
    public Component getSeekerSwordName() {
        String raw = cfg().getString("seeker-sword.name", "<red><bold>Penis</bold></red>");
        // Anzeigenamen von Items sind sonst kursiv.
        return MiniMessage.miniMessage().deserialize(raw)
                .decoration(TextDecoration.ITALIC, false);
    }

    // ── Schutz ──────────────────────────────────────────────────────────────

    public boolean isFallDamageEnabled() {
        return cfg().getBoolean("protection.fall-damage", false);
    }

    public void setFallDamageEnabled(boolean enabled) {
        set("protection.fall-damage", enabled);
    }

    public boolean isHungerEnabled() {
        return cfg().getBoolean("protection.hunger", false);
    }

    public void setHungerEnabled(boolean enabled) {
        set("protection.hunger", enabled);
    }

    public boolean isMobSpawnEnabled() {
        return cfg().getBoolean("protection.mob-spawn", false);
    }

    public void setMobSpawnEnabled(boolean enabled) {
        set("protection.mob-spawn", enabled);
    }

    /** Sperrt Truhen, Hebel, Rahmen und alles Weitere - ausser Tueren. */
    public boolean isInteractProtected() {
        return cfg().getBoolean("protection.interact", true);
    }

    public void setInteractProtected(boolean protectedInteract) {
        set("protection.interact", protectedInteract);
    }

    /**
     * Generelles PvP. Ist es aus, bleibt als einzige Ausnahme der Suchende mit
     * dem ausgeteilten Schwert gegen einen Versteckten waehrend der Suchphase.
     */
    public boolean isPvpEnabled() {
        return cfg().getBoolean("protection.pvp", false);
    }

    public void setPvpEnabled(boolean enabled) {
        set("protection.pvp", enabled);
    }

    // ── Weltgrenze ──────────────────────────────────────────────────────────

    public double getLobbyBorderSize() {
        return cfg().getDouble("border.lobby-size", 200.0);
    }

    public void setLobbyBorderSize(double radius) {
        set("border.lobby-size", radius);
    }

    public double getLobbyCenterX() {
        return cfg().getDouble("border.lobby-center.x", 0.0);
    }

    public double getLobbyCenterZ() {
        return cfg().getDouble("border.lobby-center.z", 0.0);
    }

    public void setLobbyCenter(double x, double z) {
        cfg().set("border.lobby-center.x", x);
        cfg().set("border.lobby-center.z", z);
        save();
    }

    public double getGameBorderSize() {
        return cfg().getDouble("border.game-size", 500.0);
    }

    public void setGameBorderSize(double radius) {
        set("border.game-size", radius);
    }

    public double getGameCenterX() {
        return cfg().getDouble("border.game-center.x", 0.0);
    }

    public double getGameCenterZ() {
        return cfg().getDouble("border.game-center.z", 0.0);
    }

    public void setGameCenter(double x, double z) {
        cfg().set("border.game-center.x", x);
        cfg().set("border.game-center.z", z);
        save();
    }

    /**
     * Ob die Bauphase laeuft. Wird gesichert, damit ein Serverneustart
     * mittendrin nicht ploetzlich die Grenze zurueckbringt - und womoeglich
     * jemanden ausserhalb stehen laesst.
     */
    public boolean isBorderSetupMode() {
        return cfg().getBoolean("border.setup-mode", false);
    }

    public void setBorderSetupMode(boolean active) {
        set("border.setup-mode", active);
    }

    public boolean isShrinkEnabled() {
        return cfg().getBoolean("border.shrink.enabled", false);
    }

    public void setShrinkEnabled(boolean enabled) {
        set("border.shrink.enabled", enabled);
    }

    /** Abstand zwischen zwei Verkleinerungen, in Sekunden. */
    public int getShrinkInterval() {
        return Math.max(1, cfg().getInt("border.shrink.interval", 300));
    }

    public void setShrinkInterval(int seconds) {
        set("border.shrink.interval", Math.max(1, seconds));
    }

    /** Wie viel Prozent des urspruenglichen Radius pro Schritt abgezogen werden. */
    public int getShrinkAmountPercent() {
        return clamp(cfg().getInt("border.shrink.amount-percent", 5), 1, 100);
    }

    public void setShrinkAmountPercent(int percent) {
        set("border.shrink.amount-percent", clamp(percent, 1, 100));
    }

    /** Wie lange sich ein einzelner Schritt zusammenzieht, in Sekunden. */
    public int getShrinkStepDuration() {
        return Math.max(0, cfg().getInt("border.shrink.step-duration", 30));
    }

    public void setShrinkStepDuration(int seconds) {
        set("border.shrink.step-duration", Math.max(0, seconds));
    }

    /** Gesamtdauer des Schrumpfens; {@code 0} bedeutet bis zum Phasenende. */
    public int getShrinkTotalDuration() {
        return Math.max(0, cfg().getInt("border.shrink.total-duration", 0));
    }

    public void setShrinkTotalDuration(int seconds) {
        set("border.shrink.total-duration", Math.max(0, seconds));
    }

    /** Groesse, die nie unterschritten wird. */
    public double getShrinkMinimumSize() {
        return Math.max(1.0, cfg().getDouble("border.shrink.minimum-size", 50.0));
    }

    public void setShrinkMinimumSize(double radius) {
        set("border.shrink.minimum-size", Math.max(1.0, radius));
    }

    public int getOutsideWarnSeconds() {
        return Math.max(0, cfg().getInt("border.outside-warn-seconds", 10));
    }

    public void setOutsideWarnSeconds(int seconds) {
        set("border.outside-warn-seconds", Math.max(0, seconds));
    }

    public int getOutsideEliminateSeconds() {
        return Math.max(1, cfg().getInt("border.outside-eliminate-seconds", 15));
    }

    public void setOutsideEliminateSeconds(int seconds) {
        set("border.outside-eliminate-seconds", Math.max(1, seconds));
    }

    // ── Scoreboard ──────────────────────────────────────────────────────────

    public boolean isScoreboardEnabled() {
        return cfg().getBoolean("scoreboard.enabled", true);
    }

    public void setScoreboardEnabled(boolean enabled) {
        set("scoreboard.enabled", enabled);
    }

    // Titel

    public String getTitleText() {
        return cfg().getString("scoreboard.title.text", "Hide&Seek");
    }

    public void setTitleText(String text) {
        set("scoreboard.title.text", text);
    }

    public TextAnimator.Animation getTitleAnimation() {
        return TextAnimator.Animation.parse(
                cfg().getString("scoreboard.title.animation"), TextAnimator.Animation.NONE);
    }

    public void setTitleAnimation(TextAnimator.Animation animation) {
        set("scoreboard.title.animation", animation.name().toLowerCase(Locale.ROOT));
    }

    public NamedTextColor getTitleColor() {
        return parseColor("scoreboard.title.color", NamedTextColor.GOLD);
    }

    public void setTitleColor(NamedTextColor color) {
        set("scoreboard.title.color", colorName(color));
    }

    public NamedTextColor getTitleSecondaryColor() {
        return parseColor("scoreboard.title.secondary-color", NamedTextColor.YELLOW);
    }

    public void setTitleSecondaryColor(NamedTextColor color) {
        set("scoreboard.title.secondary-color", colorName(color));
    }

    public int getTitleSpeed() {
        return Math.max(1, cfg().getInt("scoreboard.title.speed", 2));
    }

    public void setTitleSpeed(int ticks) {
        set("scoreboard.title.speed", Math.max(1, ticks));
    }

    // Sponsorenzeile

    public boolean isSponsorEnabled() {
        return cfg().getBoolean("scoreboard.sponsor.enabled", false);
    }

    public void setSponsorEnabled(boolean enabled) {
        set("scoreboard.sponsor.enabled", enabled);
    }

    public String getSponsorText() {
        return cfg().getString("scoreboard.sponsor.text", "");
    }

    public void setSponsorText(String text) {
        set("scoreboard.sponsor.text", text);
    }

    public TextAnimator.Animation getSponsorAnimation() {
        return TextAnimator.Animation.parse(
                cfg().getString("scoreboard.sponsor.animation"), TextAnimator.Animation.NONE);
    }

    public void setSponsorAnimation(TextAnimator.Animation animation) {
        set("scoreboard.sponsor.animation", animation.name().toLowerCase(Locale.ROOT));
    }

    public NamedTextColor getSponsorColor() {
        return parseColor("scoreboard.sponsor.color", NamedTextColor.GRAY);
    }

    public void setSponsorColor(NamedTextColor color) {
        set("scoreboard.sponsor.color", colorName(color));
    }

    public NamedTextColor getSponsorSecondaryColor() {
        return parseColor("scoreboard.sponsor.secondary-color", NamedTextColor.WHITE);
    }

    public void setSponsorSecondaryColor(NamedTextColor color) {
        set("scoreboard.sponsor.secondary-color", colorName(color));
    }

    public int getSponsorSpeed() {
        return Math.max(1, cfg().getInt("scoreboard.sponsor.speed", 2));
    }

    public void setSponsorSpeed(int ticks) {
        set("scoreboard.sponsor.speed", Math.max(1, ticks));
    }

    // ── Hilfsmittel ─────────────────────────────────────────────────────────

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    private void set(String path, Object value) {
        cfg().set(path, value);
        save();
    }

    private void save() {
        plugin.saveConfig();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private Location readLocation(String path) {
        ConfigurationSection section = cfg().getConfigurationSection(path);
        if (section == null) {
            return null;
        }

        String worldName = section.getString("world");
        if (worldName == null) {
            return null;
        }

        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            plugin.getLogger().warning("Welt '" + worldName + "' aus " + path
                    + " existiert nicht - der Punkt wird ignoriert.");
            return null;
        }

        return new Location(
                world,
                section.getDouble("x"),
                section.getDouble("y"),
                section.getDouble("z"),
                (float) section.getDouble("yaw"),
                (float) section.getDouble("pitch"));
    }

    private void writeLocation(String path, Location location) {
        cfg().set(path + ".world", location.getWorld().getName());
        cfg().set(path + ".x", location.getX());
        cfg().set(path + ".y", location.getY());
        cfg().set(path + ".z", location.getZ());
        cfg().set(path + ".yaw", (double) location.getYaw());
        cfg().set(path + ".pitch", (double) location.getPitch());
        save();
    }

    /**
     * Liest eine der 16 benannten Minecraft-Farben. Gross- und Kleinschreibung
     * spielt keine Rolle.
     */
    private NamedTextColor parseColor(String path, NamedTextColor fallback) {
        String raw = cfg().getString(path);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        NamedTextColor color = NamedTextColor.NAMES.value(raw.trim().toLowerCase(Locale.ROOT));
        if (color == null) {
            plugin.getLogger().warning("Unbekannte Farbe '" + raw + "' bei " + path
                    + " - benutze " + colorName(fallback) + ".");
            return fallback;
        }
        return color;
    }

    /** Der Name einer Farbe, wie er in der Config steht (z.B. {@code gold}). */
    private static String colorName(NamedTextColor color) {
        String name = NamedTextColor.NAMES.key(color);
        return name == null ? "gold" : name;
    }

    /** Liest einen Enum-Wert und faellt bei Unsinn auf den Standard zurueck. */
    private <T extends Enum<T>> T parseEnum(Class<T> type, String path, T fallback) {
        String raw = cfg().getString(path);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Ungueltiger Wert '" + raw + "' bei " + path
                    + " - benutze " + fallback.name() + ".");
            return fallback;
        }
    }
}
