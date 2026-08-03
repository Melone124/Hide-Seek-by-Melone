package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Grundlage aller Menues.
 *
 * <p>Jedes Menue ist sein eigener {@link InventoryHolder}. Damit laesst sich am
 * angeklickten Fenster direkt ablesen, ob es zum Plugin gehoert - die
 * Vorversion fuehrte dafuer eine eigene Liste, die bei einem Verbindungsabbruch
 * volllaufen konnte.
 *
 * <p>Die Hilfsmethoden {@link #toggle}, {@link #number} und {@link #cycle}
 * nehmen den einzelnen Menues die immer gleiche Klick-Logik ab.
 */
public abstract class Menu implements InventoryHolder {

    protected final HideAndSeak plugin;
    private final Inventory inventory;
    /**
     * Ein Menue wird von allen Verwaltenden gemeinsam benutzt. Wer geklickt hat,
     * wird deshalb mitgereicht, statt ihn nachtraeglich am Fenster abzulesen -
     * das lieferte bei zwei gleichzeitig offenen Menues den Falschen.
     */
    private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();

    protected Menu(HideAndSeak plugin, String title, int rows) {
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, rows * 9,
                MiniMessage.miniMessage().deserialize(title));
    }

    /** Baut den Inhalt auf. Wird bei jedem Oeffnen und nach Aenderungen gerufen. */
    protected abstract void build();

    public void open(Player player) {
        refresh();
        player.openInventory(inventory);
    }

    /** Baut den Inhalt neu, ohne das Fenster zu schliessen. */
    public void refresh() {
        inventory.clear();
        actions.clear();
        build();
    }

    public void handleClick(Player player, int slot, ClickType click) {
        BiConsumer<Player, ClickType> action = actions.get(slot);
        if (action != null) {
            action.accept(player, click);
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    // ── Bausteine ───────────────────────────────────────────────────────────

    protected void set(int slot, ItemStack item) {
        inventory.setItem(slot, item);
    }

    protected void set(int slot, ItemStack item, BiConsumer<Player, ClickType> action) {
        inventory.setItem(slot, item);
        actions.put(slot, action);
    }

    /** Fuehrt in ein anderes Menue. */
    protected void link(int slot, Material icon, String name, String description, Menu target) {
        set(slot, new ItemBuilder(icon)
                        .name("<white>" + name)
                        .lore("<gray>" + description + "</gray>")
                        .build(),
                (player, click) -> target.open(player));
    }

    /** Ein Schalter. */
    protected void toggle(int slot, String name, String description,
                          boolean value, Consumer<Boolean> setter) {
        set(slot, ItemBuilder.toggle(name, value, description), (player, click) -> {
            setter.accept(!value);
            afterChange();
        });
    }

    /**
     * Ein Zahlenwert. Links erhoeht, rechts verringert, mit Umschalt in
     * Zehnerschritten.
     */
    protected void number(int slot, Material icon, String name, String description,
                          int value, String unit, int min, int max, IntConsumer setter) {
        number(slot, icon, name, description, value, unit, min, max, 1, 10, setter);
    }

    /** Wie oben, mit eigenen Schrittweiten - fuer grosse Werte wie den Radius. */
    protected void number(int slot, Material icon, String name, String description,
                          int value, String unit, int min, int max,
                          int smallStep, int largeStep, IntConsumer setter) {
        ItemStack item = new ItemBuilder(icon)
                .name("<white>" + name)
                .lore("<gray>" + description + "</gray>")
                .blank()
                .value(value + unit)
                .hint("Links +" + smallStep + "  ·  Rechts -" + smallStep)
                .hint("Mit Umschalt ±" + largeStep)
                .build();

        set(slot, item, (player, click) -> {
            int step = click.isShiftClick() ? largeStep : smallStep;
            int changed = switch (click) {
                case LEFT, SHIFT_LEFT -> value + step;
                case RIGHT, SHIFT_RIGHT -> value - step;
                default -> value;
            };
            setter.accept(Math.max(min, Math.min(max, changed)));
            afterChange();
        });
    }

    /** Die 16 benannten Minecraft-Farben, in der Reihenfolge zum Durchblaettern. */
    protected static final net.kyori.adventure.text.format.NamedTextColor[] COLORS = {
            net.kyori.adventure.text.format.NamedTextColor.WHITE,
            net.kyori.adventure.text.format.NamedTextColor.GRAY,
            net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY,
            net.kyori.adventure.text.format.NamedTextColor.BLACK,
            net.kyori.adventure.text.format.NamedTextColor.RED,
            net.kyori.adventure.text.format.NamedTextColor.DARK_RED,
            net.kyori.adventure.text.format.NamedTextColor.GOLD,
            net.kyori.adventure.text.format.NamedTextColor.YELLOW,
            net.kyori.adventure.text.format.NamedTextColor.GREEN,
            net.kyori.adventure.text.format.NamedTextColor.DARK_GREEN,
            net.kyori.adventure.text.format.NamedTextColor.AQUA,
            net.kyori.adventure.text.format.NamedTextColor.DARK_AQUA,
            net.kyori.adventure.text.format.NamedTextColor.BLUE,
            net.kyori.adventure.text.format.NamedTextColor.DARK_BLUE,
            net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE,
            net.kyori.adventure.text.format.NamedTextColor.DARK_PURPLE
    };

    protected static String colorLabel(net.kyori.adventure.text.format.NamedTextColor color) {
        String name = net.kyori.adventure.text.format.NamedTextColor.NAMES.key(color);
        return "<" + name + ">" + name + "</" + name + ">";
    }

    /** Passendes Farbpulver zu einer benannten Farbe. */
    protected static Material dyeOf(net.kyori.adventure.text.format.NamedTextColor color) {
        String name = net.kyori.adventure.text.format.NamedTextColor.NAMES.key(color);
        Material dye = Material.matchMaterial((name == null ? "white" : name) + "_dye");
        return dye == null ? Material.WHITE_DYE : dye;
    }

    /** Blaettert durch eine feste Liste von Moeglichkeiten. */
    protected <T> void cycle(int slot, Material icon, String name, String description,
                             T current, T[] options, Consumer<T> setter,
                             java.util.function.Function<T, String> label) {
        cycle(slot, value -> icon, name, description, current, options, setter, label);
    }

    /**
     * Wie oben, aber das Symbol richtet sich nach der Auswahl - so sieht man
     * die eingestellte Farbe auch am Gegenstand und nicht nur im Text.
     */
    protected <T> void cycle(int slot, java.util.function.Function<T, Material> iconOf,
                             String name, String description,
                             T current, T[] options, Consumer<T> setter,
                             java.util.function.Function<T, String> label) {
        ItemBuilder builder = new ItemBuilder(iconOf.apply(current))
                .name("<white>" + name)
                .lore("<gray>" + description + "</gray>")
                .blank()
                .value(label.apply(current))
                .hint("Links weiter  ·  Rechts zurueck");

        set(slot, builder.build(), (player, click) -> {
            int index = indexOf(options, current);
            int next = click.isRightClick()
                    ? (index - 1 + options.length) % options.length
                    : (index + 1) % options.length;
            setter.accept(options[next]);
            afterChange();
        });
    }

    protected void back(int slot, Menu target) {
        set(slot, ItemBuilder.back(), (player, click) -> target.open(player));
    }

    protected void fillEmpty() {
        ItemStack filler = ItemBuilder.filler();
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
    }

    // ── Hilfsmittel ─────────────────────────────────────────────────────────

    /** Nach einer Aenderung den Inhalt neu aufbauen, damit man sie sofort sieht. */
    protected void afterChange() {
        refresh();
    }

    protected Component text(String miniMessage) {
        return MiniMessage.miniMessage().deserialize(miniMessage);
    }

    private static <T> int indexOf(T[] array, T value) {
        for (int i = 0; i < array.length; i++) {
            if (array[i] == value || array[i].equals(value)) {
                return i;
            }
        }
        return 0;
    }
}
