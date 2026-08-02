package de.melone.hideandseak.manager;

import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Wer die Karte gerade bearbeiten darf.
 *
 * <p>Bewusst eine Menge statt eines einzelnen Namens: In der Vorversion konnte
 * immer nur eine Person bauen, und wer den Modus einschaltete, warf die vorige
 * ohne Hinweis heraus.
 */
public class BuildModeManager {

    private final Set<UUID> builders = new HashSet<>();

    public boolean isBuilding(Player player) {
        return builders.contains(player.getUniqueId());
    }

    /**
     * Schaltet den Baumodus um.
     *
     * @return {@code true}, wenn er nun eingeschaltet ist
     */
    public boolean toggle(Player player) {
        if (isBuilding(player)) {
            builders.remove(player.getUniqueId());
            return false;
        }
        builders.add(player.getUniqueId());
        return true;
    }

    public void setBuilding(Player player, boolean building) {
        if (building) {
            builders.add(player.getUniqueId());
        } else {
            builders.remove(player.getUniqueId());
        }
    }

    public int size() {
        return builders.size();
    }

    public void clear() {
        builders.clear();
    }
}
