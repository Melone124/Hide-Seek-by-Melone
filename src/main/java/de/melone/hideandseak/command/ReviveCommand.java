package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.MessageManager;
import de.melone.hideandseak.manager.RoleManager;
import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Holt jemanden zurueck ins Spiel: {@code /wiederbeleben <spieler>}.
 *
 * <p>Der einzige Befehl, den nicht nur die Serverleitung ausfuehren darf:
 * Auch Suchende koennen jemanden zurueckholen - das ist ihr Vorrecht, nicht
 * an eine Berechtigung geknuepft, sondern an ihre Rolle.
 *
 * <p>Gilt fuer vorab bestimmte Zuschauer wie fuer im Spiel Ausgeschiedene.
 */
public class ReviveCommand extends BaseCommand {

    public ReviveCommand(HideAndSeak plugin) {
        // Die Pruefung haengt an der Rolle und laeuft deshalb hier selbst.
        super(plugin, false);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        if (!mayRevive(sender)) {
            msg(sender, "command.revive-not-allowed", MessageManager.placeholder(
                    "rolle", plugin.getConfigManager().getSeekerName()));
            return;
        }

        if (args.length < 1) {
            usage(sender, "/wiederbeleben <spieler>");
            return;
        }

        Player target = findPlayer(sender, args[0]);
        if (target == null) {
            return;
        }

        if (isInGame(target)) {
            msg(sender, "command.revive-not-out",
                    MessageManager.placeholder("spieler", target.getName()));
            return;
        }

        plugin.getPhaseManager().revive(target);
        msg(sender, "command.revive-done",
                MessageManager.placeholder("spieler", target.getName()));
    }

    private boolean mayRevive(CommandSender sender) {
        if (sender.hasPermission(PERMISSION_OP)) {
            return true;
        }
        return sender instanceof Player player && plugin.getRoleManager().isSeeker(player);
    }

    /** Wer weder zusieht noch ausgeschieden ist, braucht keine Rueckholung. */
    private boolean isInGame(Player player) {
        return player.getGameMode() != GameMode.SPECTATOR
                && !plugin.getRoleManager().isSpectator(player);
    }

    @Override
    protected List<String> complete(CommandSender sender, String[] args) {
        if (args.length != 1 || !mayRevive(sender)) {
            return Collections.emptyList();
        }

        // Nur vorschlagen, wen man auch tatsaechlich zurueckholen kann.
        List<String> names = new ArrayList<>();
        for (Player player : org.bukkit.Bukkit.getOnlinePlayers()) {
            if (!isInGame(player)) {
                names.add(player.getName());
            }
        }
        return names;
    }
}
