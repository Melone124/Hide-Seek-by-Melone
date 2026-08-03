package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.MessageManager;
import de.melone.hideandseak.manager.PhaseManager;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Rundensteuerung: {@code /start}, {@code /stop}, {@code /pause},
 * {@code /ende} und {@code /phase}.
 */
public class GameCommand extends BaseCommand {

    public GameCommand(HideAndSeak plugin) {
        super(plugin, true);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        PhaseManager phases = plugin.getPhaseManager();

        switch (label.toLowerCase(Locale.ROOT)) {
            case "start" -> start(sender);
            case "abbrechen" -> phases.stopGame();
            case "pause" -> phases.togglePause();
            case "ende" -> phases.endGame();
            case "phase" -> setPhase(sender, args);
            default -> {
            }
        }
    }

    /** Startet die Runde und erklaert bei einem Fehlschlag, woran es lag. */
    private void start(CommandSender sender) {
        PhaseManager.StartResult result = plugin.getPhaseManager().startGame();
        if (!result.success()) {
            sender.sendMessage(describe(result));
        }
    }

    private Component describe(PhaseManager.StartResult result) {
        var messages = messages();
        var config = plugin.getConfigManager();

        return switch (result.failure()) {
            case ROUND_ALREADY_RUNNING -> messages.prefixed("start-failed.round-already-running");
            case LOBBY_SPAWN_MISSING -> messages.prefixed("start-failed.lobby-spawn-missing");
            case GAME_SPAWN_MISSING -> messages.prefixed("start-failed.game-spawn-missing");
            case NOT_ENOUGH_HIDERS -> messages.prefixed("start-failed.not-enough-hiders",
                    MessageManager.placeholder("rolle", config.getHiderName()),
                    MessageManager.placeholder("soll", result.required()),
                    MessageManager.placeholder("ist", result.actual()));
            case NOT_ENOUGH_SEEKERS -> messages.prefixed("start-failed.not-enough-seekers",
                    MessageManager.placeholder("rolle", config.getSeekerName()),
                    MessageManager.placeholder("soll", result.required()),
                    MessageManager.placeholder("ist", result.actual()));
        };
    }

    private void setPhase(CommandSender sender, String[] args) {
        if (args.length < 1) {
            usage(sender, "/phase <lobby|hiding|seeking|game_over>");
            return;
        }

        try {
            PhaseManager.Phase target =
                    PhaseManager.Phase.valueOf(args[0].toUpperCase(Locale.ROOT));
            plugin.getPhaseManager().forcePhase(target);
            msg(sender, "command.phase-set",
                    MessageManager.placeholder("wert", target.name()));
        } catch (IllegalArgumentException ex) {
            msg(sender, "command.phase-unknown",
                    MessageManager.placeholder("wert", args[0]));
        }
    }

    @Override
    protected List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> phases = new ArrayList<>();
            for (PhaseManager.Phase phase : PhaseManager.Phase.values()) {
                phases.add(phase.name().toLowerCase(Locale.ROOT));
            }
            return phases;
        }
        return Collections.emptyList();
    }
}
