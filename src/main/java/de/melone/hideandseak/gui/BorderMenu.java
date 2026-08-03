package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.BorderManager;
import de.melone.hideandseak.manager.ConfigManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Mittelpunkte, Radien und das schrittweise Schrumpfen. */
public class BorderMenu extends Menu {

    private final Menu parent;

    public BorderMenu(HideAndSeak plugin, Menu parent) {
        super(plugin, "<dark_gray>Weltgrenze", 6);
        this.parent = parent;
    }

    @Override
    protected void build() {
        ConfigManager config = plugin.getConfigManager();
        BorderManager border = plugin.getBorderManager();

        // ── Lobby ──
        number(10, Material.OAK_DOOR, "Radius der Lobby",
                "Abstand vom Mittelpunkt zum Rand.",
                (int) config.getLobbyBorderSize(), " Bloecke", 1, 10000, 10, 100,
                value -> border.setRadius(true, value));

        set(11, new ItemBuilder(Material.COMPASS)
                .name("<white>Mittelpunkt der Lobby")
                .lore("<gray>Uebernimmt deine jetzige Position.</gray>")
                .blank()
                .value(format(config.getLobbyCenterX(), config.getLobbyCenterZ()))
                .hint("Klicken zum Uebernehmen")
                .build(), (player, click) -> takeCenter(player, true));

        // ── Spielfeld ──
        number(14, Material.GRASS_BLOCK, "Radius des Spielfelds",
                "Abstand vom Mittelpunkt zum Rand.",
                (int) config.getGameBorderSize(), " Bloecke", 1, 10000, 10, 100,
                value -> border.setRadius(false, value));

        set(15, new ItemBuilder(Material.COMPASS)
                .name("<white>Mittelpunkt des Spielfelds")
                .lore("<gray>Uebernimmt deine jetzige Position.</gray>")
                .blank()
                .value(format(config.getGameCenterX(), config.getGameCenterZ()))
                .hint("Klicken zum Uebernehmen")
                .build(), (player, click) -> takeCenter(player, false));

        // ── Schrumpfen ──
        toggle(28, "Schrumpfen", "Laesst die Grenze waehrend der Suchphase enger werden.",
                config.isShrinkEnabled(), config::setShrinkEnabled);

        number(29, Material.CLOCK, "Abstand der Schritte",
                "Wie viel Zeit zwischen zwei Verkleinerungen liegt.",
                config.getShrinkInterval(), " s", 5, 3600, 10, 60,
                config::setShrinkInterval);

        number(30, Material.SHEARS, "Schrittgroesse",
                "Wie viel Prozent des Ausgangsradius pro Schritt abgehen. Die Schritte bleiben dadurch gleich gross.",
                config.getShrinkAmountPercent(), " %", 1, 100, 1, 5,
                config::setShrinkAmountPercent);

        number(31, Material.FEATHER, "Dauer eines Schritts",
                "Wie lange sich die Grenze zusammenzieht. Sorgt dafuer, dass die Wand sichtbar naeherkommt statt zu springen.",
                config.getShrinkStepDuration(), " s", 0, 600, 5, 30,
                config::setShrinkStepDuration);

        number(32, Material.REPEATER, "Gesamtdauer",
                "Nach dieser Zeit hoert das Schrumpfen auf. 0 bedeutet: bis zum Ende der Suchphase.",
                config.getShrinkTotalDuration(), " s", 0, 7200, 30, 300,
                config::setShrinkTotalDuration);

        number(33, Material.BEDROCK, "Kleinster Radius",
                "Diese Groesse wird nie unterschritten.",
                (int) config.getShrinkMinimumSize(), " Bloecke", 1, 10000, 5, 50,
                value -> config.setShrinkMinimumSize(value));

        // ── Ausscheiden ──
        number(38, Material.CLOCK, "Warnung nach",
                "Nach wie vielen Sekunden ausserhalb der Grenze gewarnt wird.",
                config.getOutsideWarnSeconds(), " s", 0, 300, 1, 5,
                config::setOutsideWarnSeconds);

        number(40, Material.SKELETON_SKULL, "Ausscheiden nach",
                "Nach wie vielen Sekunden ausserhalb der Grenze jemand ausscheidet.",
                config.getOutsideEliminateSeconds(), " s", 1, 600, 1, 5,
                config::setOutsideEliminateSeconds);

        // ── Bauphase ──
        boolean setup = border.isSetupMode();
        set(42, new ItemBuilder(setup ? Material.LIME_CONCRETE : Material.SCAFFOLDING)
                .name(setup ? "<green>Bauphase laeuft" : "<white>Bauphase")
                .lore("<gray>Hebt die Weltgrenze auf, damit du dich frei</gray>")
                .lore("<gray>bewegen und alles in Ruhe einstellen kannst.</gray>")
                .lore("<gray>Werte lassen sich dann setzen, ohne dass die</gray>")
                .lore("<gray>Grenze sofort um dich herum springt.</gray>")
                .blank()
                .lore(setup ? "<green>✔ Keine Grenze aktiv</green>"
                        : "<gray>Grenze gilt normal</gray>")
                .hint(plugin.getPhaseManager().isRoundRunning()
                        ? "Waehrend einer Runde gesperrt"
                        : "Klicken zum Umschalten")
                .build(), (player, click) -> {
            if (plugin.getPhaseManager().isRoundRunning()) {
                plugin.getMessageManager().send(player, "command.setup-mode-running");
                return;
            }
            border.setSetupMode(!border.isSetupMode());
            afterChange();
        });

        set(43, new ItemBuilder(Material.PAPER)
                .name("<white>Zustand")
                .lore(setup ? "<light_purple>Bauphase - keine Grenze</light_purple>"
                        : (border.isShrinking() ? "<red>schrumpft gerade</red>"
                        : "<blue>steht still</blue>"))
                .build());

        back(49, parent);
        fillEmpty();
    }

    private void takeCenter(Player viewer, boolean lobby) {
        plugin.getBorderManager().setCenter(lobby, viewer.getLocation());
        viewer.sendMessage(text("<green>Mittelpunkt uebernommen.</green>"));
        afterChange();
    }

    private static String format(double x, double z) {
        return String.format("%.0f / %.0f", x, z);
    }
}
