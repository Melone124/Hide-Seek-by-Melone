package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.MessageManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Spawns und Weltgrenze festlegen.
 *
 * <p>Deckt {@code /setlobbyspawn}, {@code /setgamespawn}, {@code /lobbycenter},
 * {@code /gamecenter}, {@code /lobbyborder} und {@code /gameborder} ab.
 */
public class SpawnCommand extends BaseCommand {

    public SpawnCommand(HideAndSeak plugin) {
        super(plugin, true);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        Player player = asPlayer(sender);
        if (player == null) {
            return;
        }

        switch (label.toLowerCase(Locale.ROOT)) {
            case "setlobbyspawn" -> {
                plugin.getConfigManager().setLobbySpawn(player.getLocation());
                plugin.getBorderManager().applyLobbyBorder();
                msg(sender, "command.spawn-set");
            }
            case "setgamespawn" -> {
                plugin.getConfigManager().setGameSpawn(player.getLocation());
                msg(sender, "command.spawn-set");
            }
            case "lobbycenter" -> {
                plugin.getBorderManager().setCenter(true, player.getLocation());
                msg(sender, "command.center-set");
            }
            case "gamecenter" -> {
                plugin.getBorderManager().setCenter(false, player.getLocation());
                msg(sender, "command.center-set");
            }
            case "lobbyborder" -> setRadius(sender, args, true);
            case "gameborder" -> setRadius(sender, args, false);
            default -> {
            }
        }
    }

    private void setRadius(CommandSender sender, String[] args, boolean lobby) {
        if (args.length < 1) {
            usage(sender, "/" + (lobby ? "lobbyborder" : "gameborder") + " <radius>");
            return;
        }

        Integer radius = parseNumber(sender, args[0]);
        if (radius == null) {
            return;
        }
        if (radius < 1) {
            radius = 1;
        }

        plugin.getBorderManager().setRadius(lobby, radius);
        msg(sender, "command.radius-set", MessageManager.placeholder("wert", radius));
    }

    @Override
    protected List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("100", "200", "500", "1000");
        }
        return Collections.emptyList();
    }
}
