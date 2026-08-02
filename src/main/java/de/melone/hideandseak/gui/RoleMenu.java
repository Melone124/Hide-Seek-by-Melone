package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.ConfigManager;
import de.melone.hideandseak.manager.RoleManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Namen, Farben und Verteilung der Rollen. */
public class RoleMenu extends Menu {

    private final Menu parent;
    private final ChatInput chatInput;

    /** Wie viele Suchende die Auslosung ziehen soll. */
    private int randomAmount = 1;

    public RoleMenu(HideAndSeak plugin, Menu parent, ChatInput chatInput) {
        super(plugin, "<dark_gray>Rollen", 5);
        this.parent = parent;
        this.chatInput = chatInput;
    }

    @Override
    protected void build() {
        ConfigManager config = plugin.getConfigManager();
        RoleManager roles = plugin.getRoleManager();

        // ── Versteckte ──
        set(10, new ItemBuilder(Material.LEATHER_CHESTPLATE)
                .name("<white>Name der Versteckten")
                .lore("<gray>Wird ueberall uebernommen: Seitenleiste,</gray>")
                .lore("<gray>Namen ueber den Koepfen und Tab-Liste.</gray>")
                .blank()
                .value(config.getHiderName())
                .hint("Klicken und im Chat eingeben")
                .build(), (player, click) -> askForName(player, true));

        cycle(11, Material.GRAY_DYE, "Farbe der Versteckten",
                "Faerbt zugleich den Namen und das Leuchten.",
                config.getHiderColor(), COLORS, color -> {
                    config.setHiderColor(color);
                    roles.applySettings();
                }, Menu::colorLabel);

        // ── Suchende ──
        set(14, new ItemBuilder(Material.IRON_SWORD)
                .name("<white>Name der Suchenden")
                .lore("<gray>Etwa \"Monster\" statt \"Seeker\".</gray>")
                .blank()
                .value(config.getSeekerName())
                .hint("Klicken und im Chat eingeben")
                .build(), (player, click) -> askForName(player, false));

        cycle(15, Material.RED_DYE, "Farbe der Suchenden",
                "Faerbt zugleich den Namen und das Leuchten.",
                config.getSeekerColor(), COLORS, color -> {
                    config.setSeekerColor(color);
                    roles.applySettings();
                }, Menu::colorLabel);

        // ── Verteilung ──
        number(29, Material.COMPARATOR, "Anzahl Suchende",
                "Wie viele die Auslosung ziehen soll.",
                randomAmount, "", 1, 50, 1, 5,
                value -> randomAmount = value);

        set(31, new ItemBuilder(Material.ENDER_PEARL)
                .name("<yellow>Auslosen")
                .lore("<gray>Zieht <white>" + randomAmount + "</white> Suchende aus allen</gray>")
                .lore("<gray>Spielern auf dem Server. Alle uebrigen werden Versteckte.</gray>")
                .glow()
                .build(), (player, click) -> {
            List<Player> chosen = roles.assignRandomSeekers(randomAmount);
            player.sendMessage(text("<green>" + chosen.size()
                    + " Suchende ausgelost.</green>"));
            afterChange();
        });

        set(33, new ItemBuilder(Material.BARRIER)
                .name("<red>Alle zuruecksetzen")
                .lore("<gray>Macht alle wieder zu Versteckten.</gray>")
                .lore("<gray>Sonst bleibt die Aufstellung zwischen Runden bestehen.</gray>")
                .build(), (player, click) -> {
            roles.resetRoles();
            afterChange();
        });

        // ── Uebersicht ──
        set(4, new ItemBuilder(Material.PLAYER_HEAD)
                .name("<white>Aktuelle Verteilung")
                .lore("<gray>" + config.getHiderName() + ": <white>"
                        + roles.getHiders().size() + "</white></gray>")
                .lore("<gray>" + config.getSeekerName() + ": <white>"
                        + roles.getSeekers().size() + "</white></gray>")
                .lore("<gray>" + config.getSpectatorName() + ": <white>"
                        + roles.getSpectators().size() + "</white></gray>")
                .build());

        back(40, parent);
        fillEmpty();
    }

    /** Fragt den neuen Rollennamen im Chat ab. */
    private void askForName(Player viewer, boolean hider) {
        viewer.sendMessage(text("<yellow>Schreib den neuen Namen in den Chat.</yellow>"));
        viewer.sendMessage(text("<gray>Oder <white>abbrechen</white>, um nichts zu aendern.</gray>"));

        chatInput.await(viewer, input -> {
            if (hider) {
                plugin.getConfigManager().setHiderName(input);
            } else {
                plugin.getConfigManager().setSeekerName(input);
            }
            plugin.getRoleManager().applySettings();
            viewer.sendMessage(text("<green>Name geaendert.</green>"));
            open(viewer);
        }, () -> open(viewer));
    }
}
