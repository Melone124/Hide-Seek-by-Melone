package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.MessageManager;
import de.melone.hideandseak.manager.RoleManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Rollen verteilen: {@code /hider}, {@code /seeker}, {@code /zuschauer}
 * und {@code /rollen}.
 *
 * <p>Welche Rolle gemeint ist, ergibt sich aus dem verwendeten Befehl.
 */
public class RoleCommand extends BaseCommand {

    public RoleCommand(HideAndSeak plugin) {
        super(plugin, true);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        String command = label.toLowerCase(Locale.ROOT);

        if (command.equals("rollen")) {
            handleOverview(sender, args);
            return;
        }

        RoleManager.Role role = roleOf(command);
        if (role == null) {
            return;
        }

        if (args.length == 0) {
            usage(sender, "/" + command + " <add|remove|list"
                    + (role == RoleManager.Role.SEEKER ? "|random" : "") + ">");
            return;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "add" -> assign(sender, args, role);
            case "remove" -> assign(sender, args, RoleManager.Role.HIDER);
            case "list" -> list(sender, role);
            case "random" -> random(sender, args, role);
            default -> usage(sender, "/" + command + " <add|remove|list>");
        }
    }

    // ── Einzelne Zuweisung ──────────────────────────────────────────────────

    private void assign(CommandSender sender, String[] args, RoleManager.Role role) {
        if (args.length < 2) {
            usage(sender, "/" + args[0] + " <spieler>");
            return;
        }

        Player target = findPlayer(sender, args[1]);
        if (target == null) {
            return;
        }

        plugin.getRoleManager().setRole(target, role);
        msg(sender, "command.role-assigned",
                MessageManager.placeholder("spieler", target.getName()),
                MessageManager.placeholder("rolle", roleName(role)));
    }

    private void list(CommandSender sender, RoleManager.Role role) {
        List<Player> players = switch (role) {
            case HIDER -> plugin.getRoleManager().getHiders();
            case SEEKER -> plugin.getRoleManager().getSeekers();
            case SPECTATOR -> plugin.getRoleManager().getSpectators();
        };

        if (players.isEmpty()) {
            msg(sender, "command.role-list-empty",
                    MessageManager.placeholder("rolle", roleName(role)));
            return;
        }

        msg(sender, "command.role-list",
                MessageManager.placeholder("rolle", roleName(role)),
                MessageManager.placeholder("anzahl", players.size()),
                MessageManager.placeholder("spieler", players.stream()
                        .map(Player::getName)
                        .collect(Collectors.joining(", "))));
    }

    /** Losst Suchende aus allen Spielern auf dem Server aus. */
    private void random(CommandSender sender, String[] args, RoleManager.Role role) {
        if (role != RoleManager.Role.SEEKER) {
            usage(sender, "/seeker random <anzahl>");
            return;
        }
        if (args.length < 2) {
            usage(sender, "/seeker random <anzahl>");
            return;
        }

        Integer amount = parseNumber(sender, args[1]);
        if (amount == null) {
            return;
        }

        List<Player> chosen = plugin.getRoleManager().assignRandomSeekers(amount);
        msg(sender, "command.random-assigned",
                MessageManager.placeholder("anzahl", chosen.size()),
                MessageManager.placeholder("rolle", roleName(RoleManager.Role.SEEKER)));
    }

    // ── Uebersicht und Zuruecksetzen ────────────────────────────────────────

    private void handleOverview(CommandSender sender, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reset")) {
            plugin.getRoleManager().resetRoles();
            msg(sender, "command.roles-reset", MessageManager.placeholder(
                    "rolle", plugin.getConfigManager().getHiderName()));
            return;
        }

        for (RoleManager.Role role : RoleManager.Role.values()) {
            list(sender, role);
        }
    }

    // ── Vervollstaendigung ──────────────────────────────────────────────────

    @Override
    protected List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("add", "remove", "list", "random", "reset");
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("random")) {
            return onlinePlayerNames();
        }
        return Collections.emptyList();
    }

    // ── Hilfsmittel ─────────────────────────────────────────────────────────

    private static RoleManager.Role roleOf(String command) {
        return switch (command) {
            case "hider" -> RoleManager.Role.HIDER;
            case "seeker" -> RoleManager.Role.SEEKER;
            case "zuschauer" -> RoleManager.Role.SPECTATOR;
            default -> null;
        };
    }

    private String roleName(RoleManager.Role role) {
        return plugin.getRoleManager().getRoleName(role);
    }
}
