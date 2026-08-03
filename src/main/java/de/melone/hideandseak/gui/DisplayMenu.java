package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.ConfigManager;
import de.melone.hideandseak.util.TextAnimator;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Seitenleiste, Ueberschrift, Sponsorenzeile und die Leiste oben. */
public class DisplayMenu extends Menu {

    private static final TextAnimator.Animation[] ANIMATIONS = TextAnimator.Animation.values();
    private static final BossBar.Color[] BAR_COLORS = BossBar.Color.values();
    private static final BossBar.Overlay[] BAR_STYLES = BossBar.Overlay.values();

    private final Menu parent;
    private final ChatInput chatInput;

    public DisplayMenu(HideAndSeak plugin, Menu parent, ChatInput chatInput) {
        super(plugin, "<dark_gray>Anzeige", 6);
        this.parent = parent;
        this.chatInput = chatInput;
    }

    @Override
    protected void build() {
        ConfigManager config = plugin.getConfigManager();

        // ── Seitenleiste ──
        toggle(10, "Seitenleiste", "Die Anzeige am rechten Bildschirmrand.",
                config.isScoreboardEnabled(), value -> {
                    config.setScoreboardEnabled(value);
                    plugin.getScoreboardManager().refresh();
                });

        // ── Ueberschrift ──
        set(12, new ItemBuilder(Material.NAME_TAG)
                .name("<white>Ueberschrift")
                .lore("<gray>Der Text ganz oben in der Seitenleiste.</gray>")
                .lore("<gray>MiniMessage erlaubt, etwa &lt;gradient:red:blue&gt;.</gray>")
                .blank()
                .value(config.getTitleText())
                .hint("Klicken und im Chat eingeben")
                .build(), (player, click) -> askForText(player, true));

        cycle(13, Material.BLAZE_POWDER, "Bewegung der Ueberschrift",
                "Wie sich die Ueberschrift bewegt.",
                config.getTitleAnimation(), ANIMATIONS,
                value -> config.setTitleAnimation(value), DisplayMenu::animationLabel);

        cycle(14, Menu::dyeOf, "Erste Farbe",
                "Grundfarbe der Ueberschrift.",
                config.getTitleColor(), COLORS, config::setTitleColor, Menu::colorLabel);

        cycle(15, Menu::dyeOf, "Zweite Farbe",
                "Nur bei Pulsieren und Blinken.",
                config.getTitleSecondaryColor(), COLORS,
                config::setTitleSecondaryColor, Menu::colorLabel);

        number(16, Material.SUGAR, "Tempo der Ueberschrift",
                "Ticks je Schritt. Kleiner ist schneller, 20 Ticks sind eine Sekunde.",
                config.getTitleSpeed(), " Ticks", 1, 40, 1, 5,
                config::setTitleSpeed);

        // ── Sponsorenzeile ──
        toggle(28, "Sponsorenzeile", "Eine zusaetzliche Zeile ganz unten.",
                config.isSponsorEnabled(), config::setSponsorEnabled);

        set(30, new ItemBuilder(Material.PAPER)
                .name("<white>Text der Sponsorenzeile")
                .blank()
                .value(config.getSponsorText().isEmpty() ? "<leer>" : config.getSponsorText())
                .hint("Klicken und im Chat eingeben")
                .build(), (player, click) -> askForText(player, false));

        cycle(31, Material.BLAZE_POWDER, "Bewegung der Sponsorenzeile",
                "Wie sich die Zeile bewegt.",
                config.getSponsorAnimation(), ANIMATIONS,
                value -> config.setSponsorAnimation(value), DisplayMenu::animationLabel);

        cycle(32, Menu::dyeOf, "Erste Farbe",
                "Grundfarbe der Sponsorenzeile.",
                config.getSponsorColor(), COLORS, config::setSponsorColor, Menu::colorLabel);

        cycle(33, Menu::dyeOf, "Zweite Farbe",
                "Nur bei Pulsieren und Blinken.",
                config.getSponsorSecondaryColor(), COLORS,
                config::setSponsorSecondaryColor, Menu::colorLabel);

        number(34, Material.SUGAR, "Tempo der Sponsorenzeile",
                "Ticks je Schritt.",
                config.getSponsorSpeed(), " Ticks", 1, 40, 1, 5,
                config::setSponsorSpeed);

        // ── Leiste oben ──
        toggle(38, "Leiste oben", "Der grobe Balken am oberen Bildschirmrand.",
                config.isCountdownEnabled(), config::setCountdownEnabled);

        cycle(40, DisplayMenu::barDye, "Farbe beim Verstecken",
                "Farbe des Balkens waehrend der Versteckphase.",
                config.getCountdownColorHiding(), BAR_COLORS,
                config::setCountdownColorHiding, DisplayMenu::barColorLabel);

        cycle(41, DisplayMenu::barDye, "Farbe beim Suchen",
                "Farbe des Balkens waehrend der Suchphase.",
                config.getCountdownColorSeeking(), BAR_COLORS,
                config::setCountdownColorSeeking, DisplayMenu::barColorLabel);

        cycle(42, Material.STICK, "Unterteilung des Balkens",
                "Ob der Balken durchgehend ist oder in Abschnitte geteilt.",
                config.getCountdownStyle(), BAR_STYLES,
                config::setCountdownStyle, DisplayMenu::barStyleLabel);

        back(49, parent);
        fillEmpty();
    }

    private void askForText(Player viewer, boolean title) {
        viewer.sendMessage(text("<yellow>Schreib den neuen Text in den Chat.</yellow>"));
        viewer.sendMessage(text("<gray>MiniMessage ist erlaubt. Oder <white>abbrechen</white>.</gray>"));

        chatInput.await(viewer, input -> {
            if (title) {
                plugin.getConfigManager().setTitleText(input);
            } else {
                plugin.getConfigManager().setSponsorText(input);
            }
            viewer.sendMessage(text("<green>Text geaendert.</green>"));
            open(viewer);
        }, () -> open(viewer));
    }

    /** Farbe des Balkens, im Menue selbst eingefaerbt. */
    private static String barColorLabel(BossBar.Color color) {
        String tag = switch (color) {
            case PINK -> "light_purple";
            case BLUE -> "blue";
            case RED -> "red";
            case GREEN -> "green";
            case YELLOW -> "yellow";
            case PURPLE -> "dark_purple";
            case WHITE -> "white";
        };
        String name = switch (color) {
            case PINK -> "Rosa";
            case BLUE -> "Blau";
            case RED -> "Rot";
            case GREEN -> "Gruen";
            case YELLOW -> "Gelb";
            case PURPLE -> "Lila";
            case WHITE -> "Weiss";
        };
        return "<" + tag + ">" + name + "</" + tag + ">";
    }

    private static Material barDye(BossBar.Color color) {
        return switch (color) {
            case PINK -> Material.PINK_DYE;
            case BLUE -> Material.BLUE_DYE;
            case RED -> Material.RED_DYE;
            case GREEN -> Material.GREEN_DYE;
            case YELLOW -> Material.YELLOW_DYE;
            case PURPLE -> Material.PURPLE_DYE;
            case WHITE -> Material.WHITE_DYE;
        };
    }

    /** Was die Unterteilungen bedeuten - die Namen allein sagen wenig. */
    private static String barStyleLabel(BossBar.Overlay overlay) {
        return switch (overlay) {
            case PROGRESS -> "durchgehend";
            case NOTCHED_6 -> "6 Abschnitte";
            case NOTCHED_10 -> "10 Abschnitte";
            case NOTCHED_12 -> "12 Abschnitte";
            case NOTCHED_20 -> "20 Abschnitte";
        };
    }

    private static String animationLabel(TextAnimator.Animation animation) {
        return switch (animation) {
            case NONE -> "keine";
            case RAINBOW -> "Regenbogen";
            case WAVE -> "Welle";
            case PULSE -> "Pulsieren";
            case BLINK -> "Blinken";
        };
    }
}
