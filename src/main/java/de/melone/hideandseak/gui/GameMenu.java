package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.ConfigManager;
import org.bukkit.Material;

/** Phasendauern und Mindestbesetzung. */
public class GameMenu extends Menu {

    private final Menu parent;

    public GameMenu(HideAndSeak plugin, Menu parent) {
        super(plugin, "<dark_gray>Spiel & Phasen", 4);
        this.parent = parent;
    }

    @Override
    protected void build() {
        ConfigManager config = plugin.getConfigManager();

        number(10, Material.CLOCK, "Versteckzeit",
                "Wie lange sich alle verstecken koennen.",
                config.getHidingDuration(), " s", 5, 3600, 5, 30,
                config::setHidingDuration);

        number(12, Material.COMPASS, "Suchzeit",
                "Wie lange danach gesucht wird.",
                config.getSeekingDuration(), " s", 5, 7200, 10, 60,
                config::setSeekingDuration);

        number(14, Material.BLUE_BED, "Wartezeit am Ende",
                "Wie lange nach der Runde gewartet wird, bis es zurueck in die Lobby geht.",
                config.getGameOverDuration(), " s", 0, 300, 5, 15,
                config::setGameOverDuration);

        number(20, Material.LEATHER_CHESTPLATE, "Mindestens Versteckte",
                "Weniger davon, und der Start bricht mit einer Meldung ab. 0 schaltet die Pruefung ab.",
                config.getMinHiders(), "", 0, 100, 1, 5,
                config::setMinHiders);

        number(22, Material.IRON_SWORD, "Mindestens Suchende",
                "Wie oben, fuer die Suchenden. 0 schaltet die Pruefung ab.",
                config.getMinSeekers(), "", 0, 100, 1, 5,
                config::setMinSeekers);

        set(24, new ItemBuilder(Material.PAPER)
                .name("<white>Alleine testen")
                .lore("<gray>Setzt beide Mindestwerte auf 0, damit sich etwa das</gray>")
                .lore("<gray>Schrumpfen der Weltgrenze auch alleine pruefen laesst.</gray>")
                .build(), (player, click) -> {
            config.setMinHiders(0);
            config.setMinSeekers(0);
            afterChange();
        });

        back(31, parent);
        fillEmpty();
    }
}
