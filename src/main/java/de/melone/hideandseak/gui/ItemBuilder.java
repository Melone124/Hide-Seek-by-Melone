package de.melone.hideandseak.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Baut die Knoepfe fuer die Menues.
 *
 * <p>Nimmt allen Texten die Schraegstellung ab, die Minecraft von sich aus
 * setzt, und versteht MiniMessage.
 */
public class ItemBuilder {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private final ItemStack item;
    private final ItemMeta meta;
    private final List<Component> lore = new ArrayList<>();

    public ItemBuilder(Material material) {
        this.item = new ItemStack(material);
        this.meta = item.getItemMeta();
    }

    public ItemBuilder name(String miniMessage) {
        if (meta != null) {
            meta.displayName(upright(MINI.deserialize(miniMessage)));
        }
        return this;
    }

    public ItemBuilder lore(String miniMessage) {
        lore.add(upright(MINI.deserialize(miniMessage)));
        return this;
    }

    public ItemBuilder lore(Component component) {
        lore.add(upright(component));
        return this;
    }

    public ItemBuilder blank() {
        lore.add(Component.empty());
        return this;
    }

    /** Der aktuelle Wert, einheitlich hervorgehoben. */
    public ItemBuilder value(String text) {
        return lore("<gray>Aktuell: <white>" + text + "</white></gray>");
    }

    /** Hinweis, was ein Klick bewirkt. */
    public ItemBuilder hint(String text) {
        return lore("<dark_gray>" + text + "</dark_gray>");
    }

    /** Laesst den Gegenstand schimmern, ohne einen Zauber anzuzeigen. */
    public ItemBuilder glow() {
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
        }
        return this;
    }

    public ItemStack build() {
        if (meta != null) {
            if (!lore.isEmpty()) {
                meta.lore(lore);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.setHideTooltip(false);
            item.setItemMeta(meta);
        }
        return item;
    }

    // ── Vorlagen ────────────────────────────────────────────────────────────

    /** Ein Schalter, dessen Zustand man an Farbe und Symbol ablesen kann. */
    public static ItemStack toggle(String name, boolean enabled, String description) {
        return new ItemBuilder(enabled ? Material.LIME_DYE : Material.GRAY_DYE)
                .name("<white>" + name)
                .lore("<gray>" + description + "</gray>")
                .blank()
                .lore(enabled ? "<green>✔ An</green>" : "<red>✘ Aus</red>")
                .hint("Klicken zum Umschalten")
                .build();
    }

    /** Ein Zahlenwert, der sich per Klick verstellen laesst. */
    public static ItemStack number(Material icon, String name, String value, String description) {
        return new ItemBuilder(icon)
                .name("<white>" + name)
                .lore("<gray>" + description + "</gray>")
                .blank()
                .value(value)
                .hint("Links +1  ·  Rechts -1")
                .hint("Mit Umschalt ±10")
                .build();
    }

    /** Fuellmaterial fuer leere Plaetze. */
    public static ItemStack filler() {
        return new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
    }

    public static ItemStack back() {
        return new ItemBuilder(Material.ARROW).name("<yellow>Zurueck").build();
    }

    private static Component upright(Component component) {
        return component.colorIfAbsent(NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false);
    }
}
