package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.ConfigManager;
import de.melone.hideandseak.manager.MessageManager;
import de.melone.hideandseak.manager.PhaseManager;
import de.melone.hideandseak.manager.RoleManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /info} - was gerade laeuft.
 *
 * <p>Steht allen offen. Wer verwalten darf, sieht zusaetzlich die
 * Einstellungen, damit sich Fehler schnell finden lassen.
 */
public class InfoCommand extends BaseCommand {

    public InfoCommand(HideAndSeak plugin) {
        super(plugin, false);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        PhaseManager phases = plugin.getPhaseManager();
        RoleManager roles = plugin.getRoleManager();
        ConfigManager config = plugin.getConfigManager();
        MiniMessage mini = MiniMessage.miniMessage();

        line(sender, mini, "<gold><bold>HideAndSeak</bold></gold>");
        line(sender, mini, "<gray>Phase: <white>" + phases.getPhase()
                + (phases.isPaused() ? " <yellow>(pausiert)</yellow>" : "") + "</white></gray>");
        line(sender, mini, "<gray>Restzeit: <white>"
                + MessageManager.formatTime(phases.getRemainingSeconds()) + "</white></gray>");

        line(sender, mini, "<gray>" + config.getHiderName() + ": <white>"
                + roles.getLivingHiderCount() + " von " + roles.getHiders().size()
                + " im Spiel</white></gray>");
        line(sender, mini, "<gray>" + config.getSeekerName() + ": <white>"
                + roles.getLivingSeekerCount() + " von " + roles.getSeekers().size()
                + " im Spiel</white></gray>");

        if (sender instanceof Player player) {
            line(sender, mini, "<gray>Deine Rolle: <white>"
                    + roles.getRoleName(roles.getRole(player)) + "</white></gray>");
        }

        if (!sender.hasPermission(PERMISSION_OP)) {
            return;
        }

        // Ab hier nur fuer die Serverleitung - hilft beim Einrichten.
        line(sender, mini, "<dark_gray>――――――――――</dark_gray>");
        line(sender, mini, "<gray>Lobby-Spawn: <white>"
                + describe(config.getLobbySpawn()) + "</white></gray>");
        line(sender, mini, "<gray>Spielfeld-Spawn: <white>"
                + describe(config.getGameSpawn()) + "</white></gray>");
        line(sender, mini, "<gray>Versteckzeit: <white>" + config.getHidingDuration()
                + " s</white>, Suchzeit: <white>" + config.getSeekingDuration()
                + " s</white></gray>");
        line(sender, mini, "<gray>Weltgrenze: <white>Lobby "
                + (int) config.getLobbyBorderSize() + ", Spielfeld "
                + (int) config.getGameBorderSize() + "</white>, Schrumpfen "
                + (config.isShrinkEnabled() ? "<green>an</green>" : "<red>aus</red>")
                + "</gray>");
        line(sender, mini, "<gray>Kartenschutz: "
                + (config.isInteractProtected() ? "<green>an</green>" : "<red>aus</red>")
                + "<gray>, Kampf allgemein: "
                + (config.isPvpEnabled() ? "<green>an</green>" : "<red>aus</red>") + "</gray>");
    }

    private static void line(CommandSender sender, MiniMessage mini, String text) {
        sender.sendMessage(mini.deserialize(text));
    }

    private static String describe(Location location) {
        if (location == null) {
            return "nicht gesetzt";
        }
        return String.format("%s %.0f/%.0f/%.0f", location.getWorld().getName(),
                location.getX(), location.getY(), location.getZ());
    }
}
