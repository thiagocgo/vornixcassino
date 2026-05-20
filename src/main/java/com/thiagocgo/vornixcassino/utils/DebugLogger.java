package com.thiagocgo.vornixcassino.utils;

import com.thiagocgo.vornixcassino.config.ConfigHandler;
import org.bukkit.plugin.java.JavaPlugin;

public class DebugLogger {
    private final JavaPlugin plugin;
    private final ConfigHandler configHandler;

    public DebugLogger(JavaPlugin plugin, ConfigHandler configHandler) {
        this.plugin = plugin;
        this.configHandler = configHandler;
    }

    public void essential(String message) {
        this.plugin.getLogger().info("[ESSENCIAL] " + message);
    }

    public void warning(String message) {
        this.plugin.getLogger().warning("[AVISO] " + message);
    }

    public void severe(String message) {
        this.plugin.getLogger().severe("[ERRO] " + message);
    }

    public void debug(String message) {
        if (this.configHandler.isDebugEnabled()) {
            this.plugin.getLogger().info("[DEBUG] " + message);
        }
    }

    public void info(String message) {
        this.debug(message);
    }
}

