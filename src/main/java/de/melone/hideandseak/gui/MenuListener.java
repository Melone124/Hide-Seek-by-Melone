package de.melone.hideandseak.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Leitet Klicks an das jeweilige Menue weiter.
 *
 * <p>Ob ein Fenster zum Plugin gehoert, ergibt sich aus seinem Besitzer. Es
 * braucht also keine Liste offener Menues, die man pflegen und aufraeumen
 * muesste.
 */
public class MenuListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof Menu menu)) {
            return;
        }

        // Nichts aus dem Menue herausnehmen oder hineinlegen.
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // Klicks ins eigene Inventar unten ignorieren.
        if (event.getClickedInventory() != event.getInventory()) {
            return;
        }

        menu.handleClick(player, event.getSlot(), event.getClick());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Menu) {
            event.setCancelled(true);
        }
    }
}
