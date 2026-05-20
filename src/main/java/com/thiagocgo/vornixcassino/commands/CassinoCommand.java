package com.thiagocgo.vornixcassino.commands;

import com.thiagocgo.vornixcassino.VornixCassino;
import com.thiagocgo.vornixcassino.config.ConfigHandler;
import com.thiagocgo.vornixcassino.utils.CrateObject;
import com.thiagocgo.vornixcassino.managers.CrateManager;
import com.thiagocgo.vornixcassino.managers.KeyManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class CassinoCommand implements CommandExecutor, TabCompleter {
    private final VornixCassino plugin;
    private final CrateManager crateManager;
    private final KeyManager keyManager;
    private final ConfigHandler configHandler;

    public CassinoCommand(VornixCassino plugin, CrateManager crateManager, KeyManager keyManager, ConfigHandler configHandler) {
        this.plugin = plugin;
        this.crateManager = crateManager;
        this.keyManager = keyManager;
        this.configHandler = configHandler;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                String cmd = configHandler.getTeleportCommand();
                if (cmd != null && !cmd.isEmpty()) {
                    player.performCommand(cmd.replace("/", ""));
                }
                return true;
            }
            sender.sendMessage("§cApenas jogadores podem se teleportar.");
            return true;
        }

        if (!sender.hasPermission("vornixcassino.admin")) {
            sender.sendMessage(configHandler.getMessageHandler().getMessage("no-permission"));
            return true;
        }

        String subCommand = args[0].toLowerCase();

        if (subCommand.equals("crate")) {
            if (args.length < 2) {
                sendHelpMessage(sender);
                return true;
            }
            String action = args[1].toLowerCase();
            if (action.equals("place")) {
                if (sender instanceof Player player) {
                    if (args.length < 3) {
                        sendHelpMessage(sender);
                        return true;
                    }
                    String crateType = args[2];
                    org.bukkit.Location location = new org.bukkit.Location(player.getLocation().getWorld(), Math.floor(player.getLocation().getX()) + 0.5F, Math.floor(player.getLocation().getY()), Math.floor(player.getLocation().getZ()) + 0.5F);
                    this.crateManager.placeCrate(player, crateType, location);
                    return true;
                } else {
                    sender.sendMessage("§cEste comando só pode ser usado por jogadores.");
                    return true;
                }
            } else if (action.equals("remove")) {
                if (args.length < 3) {
                    sendHelpMessage(sender);
                    return true;
                }

                // COMANDO NEAREST FUNCIONANDO E SEGURO
                if (args[2].equalsIgnoreCase("nearest")) {
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage("§cApenas jogadores podem usar 'nearest'.");
                        return true;
                    }
                    CrateObject nearest = null;
                    double minDistance = Double.MAX_VALUE;

                    for (CrateObject crate : crateManager.getPlacedCrates().values()) {
                        if (!crate.getLocation().getWorld().equals(player.getWorld())) continue;
                        double dist = crate.getLocation().distanceSquared(player.getLocation());
                        if (dist < minDistance) {
                            minDistance = dist;
                            nearest = crate;
                        }
                    }

                    if (nearest != null) {
                        crateManager.removeCrate(nearest.getId());
                        sender.sendMessage("§aCrate mais próxima removida com sucesso!");
                    } else {
                        sender.sendMessage("§cNenhuma crate encontrada neste mundo.");
                    }
                    return true;
                }

                try {
                    UUID crateId = UUID.fromString(args[2]);
                    this.crateManager.removeCrate(crateId);
                    sender.sendMessage(this.configHandler.getMessageHandler().getMessage("crate-removed"));
                } catch (IllegalArgumentException var14) {
                    sender.sendMessage(this.configHandler.getMessageHandler().getMessage("invalid-crate-id"));
                }
                return true;
            }
        } else if (subCommand.equals("givekey")) {
            if (args.length < 3) {
                sender.sendMessage(this.configHandler.getMessageHandler().getMessage("usage-givekey"));
                return true;
            }
            String crateType = args[1];
            String playerName = args[2];
            int amount = 1;
            if (args.length > 3) {
                try {
                    amount = Integer.parseInt(args[3]);
                } catch (NumberFormatException var15) {
                    sender.sendMessage(this.configHandler.getMessageHandler().getMessage("usage-givekey"));
                    return true;
                }
            }

            if (amount <= 0) {
                sender.sendMessage("§cA quantidade deve ser maior que zero.");
                return true;
            }

            OfflinePlayer target = null;
            for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
                if (offline.getName() != null && offline.getName().equalsIgnoreCase(playerName)) {
                    target = offline;
                    break;
                }
            }

            if (target == null) {
                sender.sendMessage(this.configHandler.getMessageHandler().getMessage("player-not-found"));
                return true;
            }

            Player onlineTarget = target.getPlayer();
            if (onlineTarget != null && onlineTarget.isOnline()) {
                this.keyManager.giveKey(onlineTarget, crateType, amount);
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("amount", String.valueOf(amount));
                placeholders.put("type", crateType);
                placeholders.put("player", playerName);
                sender.sendMessage(this.configHandler.getMessageHandler().getMessage("keys-given", placeholders));
            } else {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("amount", String.valueOf(amount));
                placeholders.put("type", crateType);
                placeholders.put("player", playerName);
                sender.sendMessage(this.configHandler.getMessageHandler().getMessage("keys-given-offline", placeholders));
            }
            return true;

        } else if (subCommand.equals("reload")) {
            this.configHandler.reloadConfig();
            this.crateManager.reloadCrates();
            sender.sendMessage(this.configHandler.getMessageHandler().getMessage("config-reloaded"));
            return true;
        }

        sendHelpMessage(sender);
        return true;
    }

    private void sendHelpMessage(CommandSender sender) {
        sender.sendMessage(ChatColor.translateAlternateColorCodes('&', this.configHandler.getMessageHandler().getPrefix() + "&6Comandos disponíveis:"));
        sender.sendMessage("§e/cassino §7- Teleporta para o cassino");
        if (sender.hasPermission("vornixcassino.admin")) {
            sender.sendMessage("§e/cassino crate place <tipo> §7- Coloca uma crate (inclui 'daily')");
            sender.sendMessage("§e/cassino crate remove <crateID | nearest> §7- Remove uma crate (ou a mais próxima)");
            sender.sendMessage("§e/cassino givekey <tipo> <jogador> [qtd] §7- Dá chaves");
            sender.sendMessage("§e/cassino reload §7- Recarrega configs");
        }
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (!sender.hasPermission("vornixcassino.admin")) return completions;

        if (args.length == 1) {
            completions.addAll(Arrays.asList("crate", "givekey", "reload"));
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase();
            if (sub.equals("crate")) {
                completions.addAll(Arrays.asList("place", "remove"));
            } else if (sub.equals("givekey")) {
                completions.addAll(this.crateManager.getCrateConfigKeys());
            }
        } else if (args.length == 3) {
            String sub = args[0].toLowerCase();
            if (sub.equals("crate") && args[1].equalsIgnoreCase("place")) {
                completions.addAll(this.crateManager.getCrateConfigKeys());
                completions.add("daily");
            } else if (sub.equals("crate") && args[1].equalsIgnoreCase("remove")) {
                completions.add("nearest"); // Tab complete para o nearest!
            } else if (sub.equals("givekey")) {
                Bukkit.getOnlinePlayers().forEach((p) -> completions.add(p.getName()));
            }
        } else if (args.length == 4 && args[0].equalsIgnoreCase("givekey")) {
            completions.addAll(Arrays.asList("1", "2", "3", "5", "10", "64"));
        }
        return completions.stream().filter((s) -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase())).sorted().collect(Collectors.toList());
    }
}