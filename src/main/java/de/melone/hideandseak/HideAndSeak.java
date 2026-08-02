package de.melone.hideandseak;

import de.melone.hideandseak.gui.ChatInput;
import de.melone.hideandseak.gui.MainMenu;
import de.melone.hideandseak.gui.MenuListener;
import de.melone.hideandseak.listener.CombatListener;
import de.melone.hideandseak.listener.ConnectionListener;
import de.melone.hideandseak.listener.MovementListener;
import de.melone.hideandseak.listener.WorldProtectionListener;
import de.melone.hideandseak.manager.BorderEnforcer;
import de.melone.hideandseak.manager.BorderManager;
import de.melone.hideandseak.manager.BuildModeManager;
import de.melone.hideandseak.manager.ConfigManager;
import de.melone.hideandseak.manager.MessageManager;
import de.melone.hideandseak.manager.PhaseManager;
import de.melone.hideandseak.manager.RoleManager;
import de.melone.hideandseak.manager.ScoreboardManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;

/**
 * Haupteinstiegspunkt des Plugins.
 *
 * <p>Architektur-Prinzip: Die gesamte Spiellogik lebt in den Manager-Klassen
 * ({@code manager/}) und wird dort als wiederverwendbare API bereitgestellt.
 * Commands, GUI und (spaeter) die Mod-Netzwerkschicht sind reine Zugriffswege,
 * die dieselben Manager-Methoden aufrufen - sie enthalten selbst keine Spiellogik.
 * So funktioniert das Plugin jederzeit vollstaendig standalone und der spaetere
 * Admin-Mod kann exakt dasselbe wie ein Admin mit Commands.
 */
public final class HideAndSeak extends JavaPlugin {

    private ConfigManager configManager;
    private MessageManager messageManager;
    private RoleManager roleManager;
    private PhaseManager phaseManager;
    private BorderManager borderManager;
    private BorderEnforcer borderEnforcer;
    private BuildModeManager buildModeManager;
    private ScoreboardManager scoreboardManager;
    private ChatInput chatInput;
    private MainMenu mainMenu;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.messageManager = new MessageManager(this);

        // Ein gemeinsames Spielbrett fuer Teams und spaeter die Seitenleiste.
        // Es wird hier erzeugt und hereingereicht, statt dass ein Manager es
        // beim anderen voraussetzt - so gibt es keine verdeckte Reihenfolge.
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();

        this.roleManager = new RoleManager(this, configManager, board);
        this.phaseManager = new PhaseManager(this, configManager, roleManager, messageManager);

        this.borderManager = new BorderManager(this, configManager);
        phaseManager.addListener(borderManager);

        this.borderEnforcer = new BorderEnforcer(this, configManager, phaseManager, messageManager);
        borderEnforcer.start();

        this.buildModeManager = new BuildModeManager();

        this.scoreboardManager = new ScoreboardManager(this, configManager, messageManager,
                roleManager, phaseManager, borderManager, board);
        phaseManager.addListener(scoreboardManager);
        scoreboardManager.start();

        this.chatInput = new ChatInput(this);
        this.mainMenu = new MainMenu(this, chatInput);

        registerListeners(
                new MenuListener(),
                chatInput,
                new ConnectionListener(phaseManager, roleManager, buildModeManager),
                new MovementListener(phaseManager, roleManager, buildModeManager),
                new CombatListener(configManager, phaseManager, roleManager, messageManager),
                new WorldProtectionListener(configManager, buildModeManager));

        // Beim Neuladen im laufenden Betrieb sind bereits Spieler online.
        for (Player player : Bukkit.getOnlinePlayers()) {
            roleManager.onPlayerJoin(player);
        }

        borderManager.applyLobbyBorder();

        warnAboutMissingSpawns();

        getLogger().info("HideAndSeak v" + getPluginMeta().getVersion() + " aktiviert.");
    }

    @Override
    public void onDisable() {
        if (scoreboardManager != null) {
            scoreboardManager.stop();
        }
        if (borderEnforcer != null) {
            borderEnforcer.stop();
        }
        if (borderManager != null) {
            borderManager.shutdown();
        }
        if (phaseManager != null) {
            phaseManager.shutdown();
        }
        if (roleManager != null) {
            roleManager.shutdown();
        }
        getLogger().info("HideAndSeak deaktiviert.");
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public RoleManager getRoleManager() {
        return roleManager;
    }

    public PhaseManager getPhaseManager() {
        return phaseManager;
    }

    public BorderManager getBorderManager() {
        return borderManager;
    }

    public BuildModeManager getBuildModeManager() {
        return buildModeManager;
    }

    public ScoreboardManager getScoreboardManager() {
        return scoreboardManager;
    }

    /** Das Einstellungsmenue. Wird in Phase 3 an /setup gehaengt. */
    public MainMenu getMainMenu() {
        return mainMenu;
    }

    private void registerListeners(Listener... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }

    /**
     * Weist beim Start darauf hin, wenn die Spawns noch nicht gesetzt sind.
     * Ohne sie laesst sich weder teleportieren noch die Weltgrenze zuordnen,
     * da diese sich nach der Welt des jeweiligen Spawns richtet.
     */
    private void warnAboutMissingSpawns() {
        if (configManager.getLobbySpawn() == null) {
            getLogger().warning("Lobby-Spawn ist nicht gesetzt - bitte /setlobbyspawn ausfuehren.");
        }
        if (configManager.getGameSpawn() == null) {
            getLogger().warning("Spielfeld-Spawn ist nicht gesetzt - bitte /setgamespawn ausfuehren.");
        }
    }
}
