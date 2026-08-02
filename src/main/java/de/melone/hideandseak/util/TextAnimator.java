package de.melone.hideandseak.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.awt.Color;
import java.util.Locale;

/**
 * Bewegte Ueberschriften fuer die Seitenleiste.
 *
 * <p>Jede Vorlage bekommt den aktuellen Schritt uebergeben und liefert daraus
 * den fertigen Text. Wer eigene Farbverlaeufe moechte, braucht keine Vorlage:
 * Der Text laeuft ohnehin durch MiniMessage, dort ist etwa
 * {@code <gradient:#ff0000:#0000ff>} moeglich.
 */
public final class TextAnimator {

    public enum Animation {
        /** Feste Farbe, nichts bewegt sich. */
        NONE,
        /** Der Farbverlauf wandert durch den Text. */
        RAINBOW,
        /** Ein heller Punkt laeuft von links nach rechts. */
        WAVE,
        /** Sanfter Wechsel zwischen beiden Farben. */
        PULSE,
        /** Harter Wechsel zwischen beiden Farben. */
        BLINK;

        /** Nimmt deutsche wie englische Schreibweise an. */
        public static Animation parse(String raw, Animation fallback) {
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "keine", "none" -> NONE;
                case "regenbogen", "rainbow" -> RAINBOW;
                case "welle", "wave" -> WAVE;
                case "pulsieren", "pulse" -> PULSE;
                case "blinken", "blink" -> BLINK;
                default -> fallback;
            };
        }
    }

    private TextAnimator() {
    }

    /**
     * Baut den Text fuer einen Animationsschritt.
     *
     * @param text      der Rohtext; enthaelt er MiniMessage-Auszeichnungen,
     *                  werden diese unveraendert uebernommen und die Vorlage
     *                  uebersprungen
     * @param animation welche Vorlage
     * @param primary   Hauptfarbe
     * @param secondary zweite Farbe, nur bei Pulsieren und Blinken
     * @param step      fortlaufender Schritt
     */
    public static Component render(String text, Animation animation,
                                   TextColor primary, TextColor secondary, int step) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }

        // Eigene Auszeichnung hat Vorrang - dann will jemand bewusst etwas
        // anderes als eine der Vorlagen.
        if (text.indexOf('<') >= 0) {
            return MiniMessage.miniMessage().deserialize(text);
        }

        return switch (animation) {
            case NONE -> Component.text(text, primary);
            case RAINBOW -> rainbow(text, step);
            case WAVE -> wave(text, primary, step);
            case PULSE -> Component.text(text, pulse(primary, secondary, step));
            case BLINK -> Component.text(text, (step / 10) % 2 == 0 ? primary : secondary);
        };
    }

    private static Component rainbow(String text, int step) {
        TextComponent.Builder builder = Component.text();
        int length = text.length();

        for (int i = 0; i < length; i++) {
            float hue = ((step * 0.01f) + ((float) i / length)) % 1.0f;
            builder.append(Component.text(text.charAt(i), fromHsb(hue, 0.85f, 1.0f)));
        }
        return builder.build();
    }

    private static Component wave(String text, TextColor base, int step) {
        TextComponent.Builder builder = Component.text();
        int length = text.length();
        // Ein kurzer Nachlauf, damit die Welle nicht direkt wieder anfaengt.
        int highlight = step % (length + 6);

        for (int i = 0; i < length; i++) {
            int distance = Math.abs(i - highlight);
            TextColor color = switch (distance) {
                case 0 -> TextColor.color(0xFFFFFF);
                case 1 -> blend(base, TextColor.color(0xFFFFFF), 0.55f);
                case 2 -> blend(base, TextColor.color(0xFFFFFF), 0.25f);
                default -> base;
            };
            builder.append(Component.text(text.charAt(i), color));
        }
        return builder.build();
    }

    private static TextColor pulse(TextColor from, TextColor to, int step) {
        // Sinus statt linearem Hin und Her - der Wechsel wirkt dadurch weich.
        float ratio = (float) ((Math.sin(step * 0.15) + 1) / 2);
        return blend(from, to, ratio);
    }

    private static TextColor blend(TextColor from, TextColor to, float ratio) {
        float clamped = Math.max(0f, Math.min(1f, ratio));
        return TextColor.color(
                Math.round(from.red() + (to.red() - from.red()) * clamped),
                Math.round(from.green() + (to.green() - from.green()) * clamped),
                Math.round(from.blue() + (to.blue() - from.blue()) * clamped));
    }

    private static TextColor fromHsb(float hue, float saturation, float brightness) {
        return TextColor.color(Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF);
    }
}
