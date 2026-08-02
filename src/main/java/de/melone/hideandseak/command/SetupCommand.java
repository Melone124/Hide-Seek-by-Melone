package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.MessageManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Einstellungen: {@code /setup} oeffnet das Menue, {@code /build} schaltet den
 * Baumodus um, {@code /hsreload} liest die Dateien neu ein.
 */
public class SetupCommand extends BaseCommand {

    public SetupCommand(HideAndSeak plugin) {
        super(plugin, true);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        switch (label.toLowerCase(Locale.ROOT)) {
            case "setup" -> openMenu(sender);
            case "build" -> toggleBuild(sender);
            case "hsreload" -> reload(sender);
            default -> {
            }
        }
    }

    private void openMenu(CommandSender sender) {
        Player player = asPlayer(sender);
        if (player != null) {
            plugin.getMainMenu().open(player);
        }
    }

    private void toggleBuild(CommandSender sender) {
        Player player = asPlayer(sender);
        if (player == null) {
            return;
        }
        boolean building = plugin.getBuildModeManager().toggle(player);
        msg(sender, building ? "command.build-on" : "command.build-off");
    }

    private void reload(CommandSender sender) {
        plugin.getConfigManager().reload();
        plugin.getMessageManager().reload();
        plugin.getRoleManager().applySettings();
        plugin.getScoreboardManager().refresh();
        msg(sender, "command.reloaded");
    }
}
