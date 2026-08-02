package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.ConfigManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Lobby- und Spielfeld-Spawn.
 *
 * <p>Die Weltgrenze richtet sich nach der Welt des jeweiligen Spawns - beide
 * liegen ueblicherweise in derselben Welt, also einer gebauten Karte mit
 * mehreren Bereichen.
 */
public class SpawnMenu extends Menu {

    private final Menu parent;

    public SpawnMenu(HideAndSeak plugin, Menu parent) {
        super(plugin, "<dark_gray>Spawns", 3);
        this.parent = parent;
    }

    @Override
    protected void build() {
        ConfigManager config = plugin.getConfigManager();

        set(11, new ItemBuilder(Material.RED_BED)
                .name("<white>Lobby-Spawn")
                .lore("<gray>Wo alle zwischen den Runden warten.</gray>")
                .blank()
                .value(describe(config.getLobbySpawn()))
                .hint("Klicken, um deine Position zu uebernehmen")
                .build(), (player, click) -> take(player, true));

        set(15, new ItemBuilder(Material.GRASS_BLOCK)
                .name("<white>Spielfeld-Spawn")
                .lore("<gray>Wohin die Versteckten zu Beginn kommen,</gray>")
                .lore("<gray>und die Suchenden zum Start der Suchphase.</gray>")
                .blank()
                .value(describe(config.getGameSpawn()))
                .hint("Klicken, um deine Position zu uebernehmen")
                .build(), (player, click) -> take(player, false));

        back(22, parent);
        fillEmpty();
    }

    private void take(Player viewer, boolean lobby) {
        if (lobby) {
            plugin.getConfigManager().setLobbySpawn(viewer.getLocation());
        } else {
            plugin.getConfigManager().setGameSpawn(viewer.getLocation());
        }

        // Die Grenze haengt an der Welt des Spawns, also gleich neu setzen.
        plugin.getBorderManager().applyLobbyBorder();

        viewer.sendMessage(text("<green>Spawn uebernommen.</green>"));
        afterChange();
    }

    private static String describe(Location location) {
        if (location == null) {
            return "<nicht gesetzt>";
        }
        return String.format("%s  %.0f / %.0f / %.0f",
                location.getWorld().getName(),
                location.getX(), location.getY(), location.getZ());
    }
}
