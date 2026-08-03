package de.melone.hideandseak.command;

import de.melone.hideandseak.HideAndSeak;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /hshelp} und {@code /befehle} - die Befehlsuebersicht.
 *
 * <p>Wird aus einer Liste erzeugt, damit hier nichts fehlen kann. In der
 * Vorversion war die Uebersicht von Hand geschrieben, weshalb {@code /border}
 * und {@code /setsponsor} nirgends auftauchten.
 */
public class HelpCommand extends BaseCommand {

    private record Entry(String syntax, String description, boolean adminOnly) {
    }

    private static final Entry[] ENTRIES = {
            new Entry("/hshelp", "Diese Uebersicht", false),
            new Entry("/hsinfo", "Was gerade laeuft", false),
            new Entry("/stats", "Ergebnis der letzten Runde", false),
            new Entry("/wiederbeleben <spieler>", "Jemanden zurueckholen (auch fuer Suchende)", false),

            new Entry("/setup", "Alle Einstellungen im Menue", true),
            new Entry("/start", "Runde starten", true),
            new Entry("/abbrechen", "Runde abbrechen", true),
            new Entry("/pause", "Pausieren oder fortsetzen", true),
            new Entry("/ende", "Runde regulaer beenden", true),
            new Entry("/phase <phase>", "Direkt in eine Phase springen", true),

            new Entry("/hider <add|remove|list>", "Versteckte verwalten", true),
            new Entry("/seeker <add|remove|list|random>", "Suchende verwalten, auch auslosen", true),
            new Entry("/zuschauer <add|remove|list>", "Zuschauer verwalten", true),
            new Entry("/rollen [reset]", "Uebersicht oder alle zuruecksetzen", true),

            new Entry("/setlobbyspawn", "Lobby-Spawn auf deine Position", true),
            new Entry("/setgamespawn", "Spielfeld-Spawn auf deine Position", true),
            new Entry("/lobbycenter", "Mittelpunkt der Lobby-Grenze", true),
            new Entry("/gamecenter", "Mittelpunkt der Spielfeld-Grenze", true),
            new Entry("/lobbyborder <radius>", "Radius der Lobby-Grenze", true),
            new Entry("/gameborder <radius>", "Radius der Spielfeld-Grenze", true),
            new Entry("/border <set|shrink|stop|info>", "Weltgrenze von Hand steuern", true),

            new Entry("/build", "Baumodus umschalten", true),
            new Entry("/bauphase", "Weltgrenze zum Einrichten aufheben", true),
            new Entry("/hsreload", "Einstellungen und Texte neu laden", true)
    };

    public HelpCommand(HideAndSeak plugin) {
        super(plugin, false);
    }

    @Override
    protected void run(CommandSender sender, String label, String[] args) {
        MiniMessage mini = MiniMessage.miniMessage();
        boolean admin = sender.hasPermission(PERMISSION_OP);

        sender.sendMessage(mini.deserialize("<gold><bold>HideAndSeak - Befehle</bold></gold>"));

        for (Entry entry : ENTRIES) {
            if (entry.adminOnly() && !admin) {
                continue;
            }
            sender.sendMessage(mini.deserialize("<yellow>" + entry.syntax()
                    + "</yellow> <dark_gray>-</dark_gray> <gray>"
                    + entry.description() + "</gray>"));
        }

        if (!admin && sender instanceof Player player
                && plugin.getRoleManager().isSeeker(player)) {
            sender.sendMessage(mini.deserialize(
                    "<dark_gray>Als " + plugin.getConfigManager().getSeekerName()
                            + " darfst du jemanden zurueckholen.</dark_gray>"));
        }
    }
}
