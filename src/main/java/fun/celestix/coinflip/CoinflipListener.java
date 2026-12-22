package fun.celestix.coinflip;

import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public class CoinflipListener implements Listener {

    private final CelesFlip plugin;

    public CoinflipListener(CelesFlip plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof CoinflipGUI.MainHolder)
                && !(holder instanceof CoinflipGUI.CreateHolder)
                && !(holder instanceof CoinflipGUI.SpinHolder)) {
            return;
        }

        event.setCancelled(true);
        if (event.getRawSlot() >= event.getInventory().getSize()) {
            return;
        }

        CoinflipManager manager = plugin.getManager();
        int slot = event.getRawSlot();

        if (holder instanceof CoinflipGUI.MainHolder mainHolder) {
            if (slot == 49) {
                CoinflipGUI.openCreateGUI(player, plugin);
                return;
            }
            if (slot == 53) {
                CoinflipGUI.openMainGUI(player, plugin);
                return;
            }

            UUID gameId = mainHolder.getGame(slot);
            if (gameId == null) {
                return;
            }

            CoinflipManager.CoinflipGame game = manager.getGame(gameId);
            if (game == null || game.isLocked()) {
                player.sendMessage(color(manager.getPrefix() + "&cThat coinflip is no longer available."));
                CoinflipGUI.openMainGUI(player, plugin);
                return;
            }

            if (game.getCreatorId().equals(player.getUniqueId())) {
                manager.cancelGame(player, gameId);
                CoinflipGUI.openMainGUI(player, plugin);
            } else {
                player.closeInventory();
                manager.startSpin(player, gameId);
            }
            return;
        }

        if (holder instanceof CoinflipGUI.CreateHolder) {
            double current = manager.getDraftAmount(player.getUniqueId());
            switch (slot) {
                case 10 -> {
                    manager.setDraftAmount(player.getUniqueId(), current - 1000.0);
                    CoinflipGUI.openCreateGUI(player, plugin);
                }
                case 11 -> {
                    manager.setDraftAmount(player.getUniqueId(), current - 100.0);
                    CoinflipGUI.openCreateGUI(player, plugin);
                }
                case 15 -> {
                    manager.setDraftAmount(player.getUniqueId(), current + 100.0);
                    CoinflipGUI.openCreateGUI(player, plugin);
                }
                case 16 -> {
                    manager.setDraftAmount(player.getUniqueId(), current + 1000.0);
                    CoinflipGUI.openCreateGUI(player, plugin);
                }
                case 20 -> {
                    manager.setAwaitingChatAmount(player.getUniqueId(), true);
                    player.closeInventory();
                    player.sendMessage(color(manager.getPrefix() + "&eType your bet amount in chat (or &ccancel&e):"));
                }
                case 22 -> {
                    if (manager.createGame(player, current)) {
                        CoinflipGUI.openMainGUI(player, plugin);
                    }
                }
                case 24 -> CoinflipGUI.openMainGUI(player, plugin);
                default -> {
                }
            }
        }
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        CoinflipManager manager = plugin.getManager();
        if (!manager.isAwaitingChatAmount(player.getUniqueId())) {
            return;
        }

        event.setCancelled(true);
        manager.setAwaitingChatAmount(player.getUniqueId(), false);

        String input = event.getMessage().trim();
        if (input.equalsIgnoreCase("cancel")) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                player.sendMessage(color(manager.getPrefix() + "&eCancelled custom amount entry."));
                CoinflipGUI.openCreateGUI(player, plugin);
            });
            return;
        }

        double parsed;
        try {
            parsed = Double.parseDouble(input.replace(",", ""));
        } catch (NumberFormatException e) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                player.sendMessage(color(manager.getPrefix() + "&cInvalid number."));
                CoinflipGUI.openCreateGUI(player, plugin);
            });
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            manager.setDraftAmount(player.getUniqueId(), parsed);
            CoinflipGUI.openCreateGUI(player, plugin);
        });
    }

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
