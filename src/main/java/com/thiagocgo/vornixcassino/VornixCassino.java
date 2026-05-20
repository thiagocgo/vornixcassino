package com.thiagocgo.vornixcassino;

import com.thiagocgo.vornixcassino.animation.CrateRouletteAnimation;
import com.thiagocgo.vornixcassino.commands.CassinoCommand;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.listener.CrateListener;
import com.thiagocgo.vornixcassino.managers.*;
import com.thiagocgo.vornixcassino.ui.InventoryUI;
import com.thiagocgo.vornixcassino.utils.DebugLogger;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class VornixCassino extends JavaPlugin {

    // Dependências injetadas (imutáveis depois do onEnable)
    private ConfigHandler configHandler;
    private DebugLogger debugLogger;
    private CrateManager crateManager;
    private KeyManager keyManager;
    private LogManager logManager;
    private DailyCrateManager dailyCrateManager;
    private InventoryUI inventoryUI;
    private CrateRouletteAnimation crateAnimation;

    @Override
    public void onEnable() {
        // 1. Config + Debug (primeiro, porque tudo depende)
        this.configHandler = new ConfigHandler(this);
        this.debugLogger = new DebugLogger(this, configHandler);
        configHandler.initializeAfterDebug();

        // 2. Managers principais
        this.crateManager = new CrateManager(configHandler);
        this.keyManager = new KeyManager(this, configHandler, configHandler.getMessageHandler());
        this.logManager = new LogManager(configHandler);
        this.dailyCrateManager = new DailyCrateManager(configHandler);

        // 3. UI + GUI
        this.inventoryUI = new InventoryUI(crateManager);

        // 4. Animação da roleta
        this.crateAnimation = new CrateRouletteAnimation(
                crateManager,
                keyManager,
                configHandler,
                configHandler.getMessageHandler(),
                logManager
        );

        // 5. Comandos
        CassinoCommand cassinoCommand = new CassinoCommand(
                this, crateManager, keyManager, configHandler
        );
        getCommand("cassino").setExecutor(cassinoCommand);
        getCommand("cassino").setTabCompleter(cassinoCommand);

        // 6. Listeners
        getServer().getPluginManager().registerEvents(keyManager, this);
        getServer().getPluginManager().registerEvents(crateAnimation, this);
        getServer().getPluginManager().registerEvents(inventoryUI, this);
        getServer().getPluginManager().registerEvents(
                new CrateListener(crateManager, keyManager, configHandler,
                        configHandler.getMessageHandler(), logManager, dailyCrateManager), this);

        // 7. Carregamento de mundos esperados
        loadExpectedWorlds();

        // 8. Carregamento final das crates
        crateManager.loadCratesFromFile();

        debugLogger.essential("VornixCassino habilitado com sucesso!");
    }

    @Override
    public void onDisable() {
        if (crateManager != null) crateManager.saveAllCrates();
        if (dailyCrateManager != null) dailyCrateManager.saveData();
        if (crateAnimation != null) crateAnimation.clearAllAnimations();

        if (debugLogger != null) {
            debugLogger.essential("VornixCassino desabilitado.");
        }
    }

    private void loadExpectedWorlds() {
        debugLogger.essential("Inicializando mundos disponíveis...");

        for (World world : getServer().getWorlds()) {
            debugLogger.essential("Mundo carregado: " + world.getName());
        }

        List<String> expectedWorlds = configHandler.getConfig().getStringList("expected-worlds");
        if (expectedWorlds.isEmpty()) {
            getLogger().warning("Nenhum mundo definido em 'expected-worlds'. Usando 'world'.");
            expectedWorlds = List.of("world");
        }

        for (String worldName : expectedWorlds) {
            World world = getServer().getWorld(worldName);
            if (world == null) {
                debugLogger.essential("Carregando mundo: " + worldName);
                WorldCreator creator = new WorldCreator(worldName);
                world = creator.createWorld();
                if (world != null) {
                    debugLogger.essential("Mundo '" + worldName + "' carregado.");
                }
            }
        }
    }

    // ================== GETTERS MINIMIZADOS (só o que realmente precisa ser público) ==================
    // A maioria dos managers agora só é acessada internamente ou por classes que já recebem por injeção.
    // Mantive apenas os que ainda são usados fora (ex: EconomyManager em GUIManager)


    public CrateRouletteAnimation getCrateAnimation() {
        return crateAnimation;
    }

    public DailyCrateManager getDailyCrateManager() {
        return dailyCrateManager;
    }

    public DebugLogger getDebugLogger() {
        return debugLogger;
    }

    public ConfigHandler getConfigHandler() {
        return configHandler;
    }

    public CrateManager getCrateManager() {
        return crateManager;
    }

    public KeyManager getKeyManager() {
        return keyManager;
    }

    // Instância do plugin (só pra casos realmente necessários)
    public VornixCassino getInstance() {
        return this;
    }
}