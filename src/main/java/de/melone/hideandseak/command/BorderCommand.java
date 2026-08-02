package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.BorderManager;
import de.melone.hideandseak.manager.ConfigManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Weltgrenze von Hand steuern: {@code /border set|shrink|stop|info}. */
public class BorderCommand extends BaseCommand {

    public BorderCommand(HideAndSeak plugin) {
        super(plugin, true);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        if (args.length == 0) {
            usage(sender, "/border <set|shrink|stop|info>");
            return;
        }

        BorderManager border = plugin.getBorderManager();

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "set" -> {
                if (args.length < 2) {
                    usage(sender, "/border set <radius>");
                    return;
                }
                Integer radius = parseNumber(sender, args[1]);
                if (radius != null) {
                    border.setRadius(false, Math.max(1, radius));
                    msg(sender, "command.radius-set",
                            de.melone.hideandseak.manager.MessageManager
                                    .placeholder("wert", Math.max(1, radius)));
                }
            }
            case "shrink" -> {
                if (args.length < 3) {
                    usage(sender, "/border shrink <radius> <sekunden>");
                    return;
                }
                Integer radius = parseNumber(sender, args[1]);
                Integer seconds = parseNumber(sender, args[2]);
                if (radius != null && seconds != null) {
                    border.shrinkTo(Math.max(1, radius), Math.max(0, seconds));
                }
            }
            case "stop" -> border.stopShrinking();
            case "info" -> info(sender);
            default -> usage(sender, "/border <set|shrink|stop|info>");
        }
    }

    private void info(CommandSender sender) {
        ConfigManager config = plugin.getConfigManager();
        BorderManager border = plugin.getBorderManager();
        MiniMessage mini = MiniMessage.miniMessage();

        sender.sendMessage(mini.deserialize("<gray>Lobby: <white>Radius "
                + (int) config.getLobbyBorderSize() + "</white>, Mitte "
                + (int) config.getLobbyCenterX() + " / " + (int) config.getLobbyCenterZ()
                + "</gray>"));
        sender.sendMessage(mini.deserialize("<gray>Spielfeld: <white>Radius "
                + (int) config.getGameBorderSize() + "</white>, Mitte "
                + (int) config.getGameCenterX() + " / " + (int) config.getGameCenterZ()
                + "</gray>"));
        sender.sendMessage(mini.deserialize("<gray>Schrumpfen: "
                + (config.isShrinkEnabled() ? "<green>an</green>" : "<red>aus</red>")
                + " <gray>- alle " + config.getShrinkInterval() + " s um "
                + config.getShrinkAmountPercent() + " %, nicht unter "
                + (int) config.getShrinkMinimumSize() + "</gray>"));
        sender.sendMessage(mini.deserialize("<gray>Zustand: "
                + (border.isShrinking() ? "<red>schrumpft</red>" : "<blue>steht still</blue>")
                + "</gray>"));
    }

    @Override
    protected List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("set", "shrink", "stop", "info");
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("stop")
                && !args[0].equalsIgnoreCase("info")) {
            return List.of("100", "200", "500");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("shrink")) {
            return List.of("30", "60", "120");
        }
        return Collections.emptyList();
    }
}
