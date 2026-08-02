package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.MessageManager;
import de.melone.hideandseak.manager.StatsManager;
import org.bukkit.command.CommandSender;

/**
 * {@code /stats} - das Ergebnis der letzten Runde.
 *
 * <p>Wurde abgebrochen, sagt der Befehl das auch. Die Vorversion zeigte
 * stattdessen weiter das Ergebnis der vorletzten Runde, ohne Hinweis.
 */
public class StatsCommand extends BaseCommand {

    public StatsCommand(HideAndSeak plugin) {
        super(plugin, false);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        StatsManager.Round round = plugin.getStatsManager().getLastRound();

        if (round == null) {
            msg(sender, "stats.none-yet");
            return;
        }

        sender.sendMessage(messages().get("stats.header"));
        sender.sendMessage(messages().get("stats.summary",
                MessageManager.placeholder("datum", StatsManager.formatDate(round.started())),
                MessageManager.placeholder("dauer",
                        MessageManager.formatTime(round.durationSeconds()))));

        if (round.aborted()) {
            msg(sender, "stats.aborted");
            return;
        }

        int shown = 0;
        for (StatsManager.Rank rank : round.ranking()) {
            if (shown++ >= 10) {
                break;
            }
            sender.sendMessage(messages().get(
                    rank.survived() ? "stats.line-survived" : "stats.line-eliminated",
                    MessageManager.placeholder("platz", rank.place()),
                    MessageManager.placeholder("spieler", String.join(", ", rank.players()))));
        }

        if (round.ranking().isEmpty()) {
            msg(sender, "stats.nobody");
        }
    }
}
