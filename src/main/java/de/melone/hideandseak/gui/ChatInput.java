package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Texteingabe fuer die Menues.
 *
 * <p>Inventare koennen keine Buchstaben entgegennehmen. Fuer Dinge wie den
 * Namen einer Rolle wird das Menue deshalb geschlossen und die naechste
 * Chatnachricht als Eingabe genommen.
 */
public class ChatInput implements Listener {

    private record Pending(Consumer<String> onInput, Runnable onCancel) {
    }

    private final HideAndSeak plugin;
    private final Map<UUID, Pending> waiting = new ConcurrentHashMap<>();

    public ChatInput(HideAndSeak plugin) {
        this.plugin = plugin;
    }

    /**
     * Erwartet die naechste Chatnachricht dieses Spielers.
     *
     * @param onInput  bekommt den eingegebenen Text, laeuft im Haupttakt
     * @param onCancel laeuft, wenn abgebrochen wird
     */
    public void await(Player player, Consumer<String> onInput, Runnable onCancel) {
        waiting.put(player.getUniqueId(), new Pending(onInput, onCancel));
        player.closeInventory();
    }

    public boolean isWaiting(Player player) {
        return waiting.containsKey(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Pending pending = waiting.remove(event.getPlayer().getUniqueId());
        if (pending == null) {
            return;
        }

        // Die Eingabe soll nicht im Chat aller landen.
        event.setCancelled(true);

        String input = PlainTextComponentSerializer.plainText()
                .serialize(event.message()).trim();

        // Der Chat laeuft nebenlaeufig, alles Weitere gehoert in den Haupttakt.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (input.equalsIgnoreCase("abbrechen") || input.equalsIgnoreCase("cancel")) {
                pending.onCancel().run();
            } else {
                pending.onInput().accept(input);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        waiting.remove(event.getPlayer().getUniqueId());
    }
}
