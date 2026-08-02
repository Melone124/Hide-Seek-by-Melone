package de.melone.hideandseak.gui;

import de.melone.hideandseak.HideAndSeak;
import de.melone.hideandseak.manager.ConfigManager;
import de.melone.hideandseak.manager.PhaseManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Einstieg: Rundensteuerung oben, die Bereiche darunter. */
public class MainMenu extends Menu {

    private final GameMenu gameMenu;
    private final RoleMenu roleMenu;
    private final BorderMenu borderMenu;
    private final DisplayMenu displayMenu;
    private final ProtectionMenu protectionMenu;
    private final SpawnMenu spawnMenu;

    public MainMenu(HideAndSeak plugin, ChatInput chatInput) {
        super(plugin, "<dark_gray>HideAndSeak", 5);

        this.gameMenu = new GameMenu(plugin, this);
        this.roleMenu = new RoleMenu(plugin, this, chatInput);
        this.borderMenu = new BorderMenu(plugin, this);
        this.displayMenu = new DisplayMenu(plugin, this, chatInput);
        this.protectionMenu = new ProtectionMenu(plugin, this);
        this.spawnMenu = new SpawnMenu(plugin, this);
    }

    @Override
    protected void build() {
        PhaseManager phases = plugin.getPhaseManager();
        ConfigManager config = plugin.getConfigManager();

        // ── Rundensteuerung ──
        set(11, new ItemBuilder(Material.LIME_CONCRETE)
                .name("<green>Runde starten")
                .lore("<gray>Beginnt mit der Versteckphase.</gray>")
                .blank()
                .value(config.getHiderName() + ": " + plugin.getRoleManager().getHiders().size()
                        + "  ·  " + config.getSeekerName() + ": "
                        + plugin.getRoleManager().getSeekers().size())
                .build(), (player, click) -> startRound(player));

        set(13, new ItemBuilder(phases.isPaused() ? Material.LIME_DYE : Material.ORANGE_CONCRETE)
                .name(phases.isPaused() ? "<green>Fortsetzen" : "<gold>Pausieren")
                .lore("<gray>Haelt alle an Ort und Stelle an.</gray>")
                .lore("<gray>Auch die Weltgrenze haelt inne.</gray>")
                .build(), (player, click) -> {
            phases.togglePause();
            afterChange();
        });

        set(15, new ItemBuilder(Material.RED_CONCRETE)
                .name("<red>Runde abbrechen")
                .lore("<gray>Schickt alle zurueck in die Lobby.</gray>")
                .lore("<gray>Die Rollenverteilung bleibt bestehen.</gray>")
                .build(), (player, click) -> {
            phases.stopGame();
            afterChange();
        });

        // ── Zustand ──
        set(4, new ItemBuilder(Material.CLOCK)
                .name("<white>Zustand")
                .lore("<gray>Phase: <white>" + phases.getPhase() + "</white></gray>")
                .lore("<gray>Restzeit: <white>"
                        + de.melone.hideandseak.manager.MessageManager
                        .formatTime(phases.getRemainingSeconds()) + "</white></gray>")
                .lore(phases.isPaused()
                        ? Component.text("pausiert")
                        : Component.text("laeuft"))
                .glow()
                .build());

        // ── Bereiche ──
        link(29, Material.CLOCK, "Spiel & Phasen",
                "Dauern und Mindestbesetzung", gameMenu);
        link(30, Material.PLAYER_HEAD, "Rollen",
                "Namen, Farben, Auslosung", roleMenu);
        link(31, Material.BARRIER, "Weltgrenze",
                "Mittelpunkt, Radius, Schrumpfen", borderMenu);
        link(32, Material.ITEM_FRAME, "Anzeige",
                "Seitenleiste, Ueberschrift, Leiste oben", displayMenu);
        link(33, Material.SHIELD, "Schutz",
                "Kartenschutz, Schaden, Baumodus", protectionMenu);
        link(40, Material.RED_BED, "Spawns",
                "Lobby und Spielfeld festlegen", spawnMenu);

        fillEmpty();
    }

    /** Startet die Runde und erklaert bei einem Fehlschlag, woran es lag. */
    private void startRound(Player viewer) {
        PhaseManager.StartResult result = plugin.getPhaseManager().startGame();
        if (result.success()) {
            viewer.closeInventory();
            return;
        }

        viewer.sendMessage(describe(result));
        afterChange();
    }

    private Component describe(PhaseManager.StartResult result) {
        var messages = plugin.getMessageManager();
        var config = plugin.getConfigManager();

        return switch (result.failure()) {
            case ROUND_ALREADY_RUNNING -> messages.prefixed("start-failed.round-already-running");
            case LOBBY_SPAWN_MISSING -> messages.prefixed("start-failed.lobby-spawn-missing");
            case GAME_SPAWN_MISSING -> messages.prefixed("start-failed.game-spawn-missing");
            case NOT_ENOUGH_HIDERS -> messages.prefixed("start-failed.not-enough-hiders",
                    de.melone.hideandseak.manager.MessageManager.placeholder(
                            "rolle", config.getHiderName()),
                    de.melone.hideandseak.manager.MessageManager.placeholder(
                            "soll", result.required()),
                    de.melone.hideandseak.manager.MessageManager.placeholder(
                            "ist", result.actual()));
            case NOT_ENOUGH_SEEKERS -> messages.prefixed("start-failed.not-enough-seekers",
                    de.melone.hideandseak.manager.MessageManager.placeholder(
                            "rolle", config.getSeekerName()),
                    de.melone.hideandseak.manager.MessageManager.placeholder(
                            "soll", result.required()),
                    de.melone.hideandseak.manager.MessageManager.placeholder(
                            "ist", result.actual()));
        };
    }
}
