package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.ConfigManager;
import org.bukkit.Material;

/** Kartenschutz und die Regeln fuer Schaden. */
public class ProtectionMenu extends Menu {

    private final Menu parent;

    public ProtectionMenu(HideAndSeak plugin, Menu parent) {
        super(plugin, "<dark_gray>Schutz", 4);
        this.parent = parent;
    }

    @Override
    protected void build() {
        ConfigManager config = plugin.getConfigManager();

        toggle(10, "Kartenschutz",
                "Sperrt Truhen, Oefen, Hebel, Knoepfe, Rahmen und Ruestungsstaender. "
                        + "Tueren, Falltueren und Zauntore bleiben nutzbar.",
                config.isInteractProtected(), config::setInteractProtected);

        toggle(11, "Kampf allgemein",
                "Bleibt dies aus, ist die einzige Ausnahme der Suchende mit der "
                        + "ausgeteilten Waffe gegen einen Versteckten waehrend der Suchphase.",
                config.isPvpEnabled(), config::setPvpEnabled);

        toggle(13, "Fallschaden", "Ob ein Sturz wehtut.",
                config.isFallDamageEnabled(), config::setFallDamageEnabled);

        toggle(14, "Hunger", "Ob der Hungerbalken sinkt.",
                config.isHungerEnabled(), config::setHungerEnabled);

        toggle(15, "Monster", "Ob Monster von selbst erscheinen.",
                config.isMobSpawnEnabled(), config::setMobSpawnEnabled);

        toggle(20, "Namensschilder",
                "Ob die Namen der Versteckten fuer andere sichtbar sind.",
                config.isNametagVisibility(), value -> {
                    config.setNametagVisibility(value);
                    plugin.getRoleManager().applySettings();
                });

        toggle(22, "Leuchten der Suchenden",
                "Laesst Suchende durch Waende leuchten - hilfreich fuer Zuschauer und Aufnahmen.",
                config.isSeekerGlowing(), value -> {
                    config.setSeekerGlowing(value);
                    plugin.getRoleManager().applySettings();
                });

        set(24, new ItemBuilder(Material.GOLDEN_PICKAXE)
                .name("<white>Baumodus")
                .lore("<gray>Hebt den Schutz fuer dich auf, damit du an der Karte</gray>")
                .lore("<gray>bauen kannst. Mehrere gleichzeitig sind moeglich.</gray>")
                .blank()
                .value(plugin.getBuildModeManager().size() + " im Baumodus")
                .hint("Klicken zum Umschalten")
                .build(), (player, click) -> {
            plugin.getBuildModeManager().toggle(player);
            afterChange();
        });

        back(31, parent);
        fillEmpty();
    }
}
