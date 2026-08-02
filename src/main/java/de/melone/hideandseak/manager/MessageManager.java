package de.melone.hideandseak.manager;

import de.melone.hideandseak.HideAndSeak;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Alle Texte, die Spieler zu sehen bekommen.
 *
 * <p>Sie stehen in der {@code messages.yml} und nirgends sonst - in der
 * Vorversion waren sie ueber saemtliche Klassen verstreut und liessen sich
 * nicht anpassen.
 *
 * <p>Die mitgelieferte Fassung dient zugleich als Rueckfallebene: Kommen mit
 * einer neueren Version Texte dazu, erscheinen sie auch dann, wenn die Datei
 * auf dem Server noch die alte ist.
 */
public class MessageManager {

    private static final String FILE_NAME = "messages.yml";

    private final HideAndSeak plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private FileConfiguration messages;
    private Component prefix = Component.empty();

    public MessageManager(HideAndSeak plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), FILE_NAME);
        if (!file.exists()) {
            plugin.saveResource(FILE_NAME, false);
        }

        messages = YamlConfiguration.loadConfiguration(file);

        InputStream bundled = plugin.getResource(FILE_NAME);
        if (bundled != null) {
            messages.setDefaults(YamlConfiguration.loadConfiguration(
                    new InputStreamReader(bundled, StandardCharsets.UTF_8)));
        }

        prefix = miniMessage.deserialize(messages.getString("prefix", ""));
    }

    // ── Texte holen ─────────────────────────────────────────────────────────

    /** Der Text unter diesem Pfad, ohne Vorsatz. */
    public Component get(String path, TagResolver... placeholders) {
        String raw = messages.getString(path);
        if (raw == null) {
            // Sichtbar melden statt still nichts anzuzeigen - so faellt ein
            // fehlender Eintrag sofort auf.
            plugin.getLogger().warning("Kein Text hinterlegt fuer: " + path);
            return Component.text(path, NamedTextColor.RED);
        }
        return miniMessage.deserialize(raw, placeholders);
    }

    /** Der Text mit vorangestelltem Vorsatz. */
    public Component prefixed(String path, TagResolver... placeholders) {
        return prefix.append(get(path, placeholders));
    }

    // ── Texte ausgeben ──────────────────────────────────────────────────────

    public void send(Audience audience, String path, TagResolver... placeholders) {
        audience.sendMessage(prefixed(path, placeholders));
    }

    public void broadcast(String path, TagResolver... placeholders) {
        Bukkit.broadcast(prefixed(path, placeholders));
    }

    // ── Platzhalter ─────────────────────────────────────────────────────────

    /** Kurzform fuer einen Textplatzhalter, etwa einen Spielernamen. */
    public static TagResolver placeholder(String name, String value) {
        return Placeholder.unparsed(name, value);
    }

    /** Kurzform fuer einen Zahlenplatzhalter. */
    public static TagResolver placeholder(String name, int value) {
        return Placeholder.unparsed(name, String.valueOf(value));
    }

    /** Platzhalter, dessen Inhalt selbst schon formatiert ist. */
    public static TagResolver placeholder(String name, Component value) {
        return Placeholder.component(name, value);
    }

    /** Sekunden als {@code m:ss}. */
    public static String formatTime(int seconds) {
        int safe = Math.max(0, seconds);
        return String.format("%d:%02d", safe / 60, safe % 60);
    }
}
