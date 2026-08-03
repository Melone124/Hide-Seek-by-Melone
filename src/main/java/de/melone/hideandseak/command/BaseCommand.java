package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.MessageManager;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Grundlage aller Befehle.
 *
 * <p>Nimmt die Berechtigungspruefung, die Spielerauswahl und die Vervollstaendigung
 * ab, damit die einzelnen Befehle nur noch ihre eigentliche Aufgabe enthalten.
 *
 * <p>Kein Befehl enthaelt Spiellogik - alle rufen die Manager auf. Genau
 * dieselben Methoden benutzt spaeter der Mod.
 */
public abstract class BaseCommand implements CommandExecutor, TabCompleter {

    /** Die Berechtigung fuer alles Verwaltende. */
    public static final String PERMISSION_OP = "hideandseak.op";

    protected final HideAndSeak plugin;
    private final boolean requiresPermission;

    protected BaseCommand(HideAndSeak plugin, boolean requiresPermission) {
        this.plugin = plugin;
        this.requiresPermission = requiresPermission;
    }

    /**
     * @param name der Befehlsname aus der plugin.yml - nicht das Getippte.
     *             Bei einem Alias unterscheiden sich beide, und ein Vergleich
     *             mit dem Getippten liefe ins Leere.
     */
    protected abstract void run(CommandSender sender, String name, String[] args);

    /** Was die Vervollstaendigung an dieser Stelle vorschlaegt. */
    protected List<String> complete(CommandSender sender, String[] args) {
        return Collections.emptyList();
    }

    @Override
    public final boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (requiresPermission && !sender.hasPermission(PERMISSION_OP)) {
            msg(sender, "command.no-permission");
            return true;
        }
        run(sender, command.getName(), args);
        return true;
    }

    @Override
    public final List<String> onTabComplete(CommandSender sender, Command command,
                                            String label, String[] args) {
        if (requiresPermission && !sender.hasPermission(PERMISSION_OP)) {
            return Collections.emptyList();
        }

        String current = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : complete(sender, args)) {
            if (option.toLowerCase(Locale.ROOT).startsWith(current)) {
                matches.add(option);
            }
        }
        return matches;
    }

    // ── Hilfsmittel ─────────────────────────────────────────────────────────

    protected MessageManager messages() {
        return plugin.getMessageManager();
    }

    protected void msg(CommandSender sender, String path, TagResolver... placeholders) {
        messages().send(sender, path, placeholders);
    }

    protected void usage(CommandSender sender, String syntax) {
        msg(sender, "command.usage", MessageManager.placeholder("befehl", syntax));
    }

    /** Der Absender als Spieler, oder {@code null} mit Hinweis bei der Konsole. */
    protected Player asPlayer(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        msg(sender, "command.players-only");
        return null;
    }

    /** Sucht einen Spieler und meldet, wenn er nicht da ist. */
    protected Player findPlayer(CommandSender sender, String name) {
        Player player = Bukkit.getPlayerExact(name);
        if (player == null) {
            msg(sender, "command.player-not-found",
                    MessageManager.placeholder("spieler", name));
        }
        return player;
    }

    /** Liest eine Zahl und meldet, wenn es keine ist. */
    protected Integer parseNumber(CommandSender sender, String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ex) {
            msg(sender, "command.number-expected",
                    MessageManager.placeholder("wert", raw));
            return null;
        }
    }

    protected static List<String> onlinePlayerNames() {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
        }
        return names;
    }
}
