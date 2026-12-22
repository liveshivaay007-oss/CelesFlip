package fun.celestix.coinflip;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

public class CoinflipGUI {

    public static class MainHolder implements InventoryHolder {
        private final Map<Integer, UUID> slotToGame = new HashMap<>();

        public void setGame(int slot, UUID id) {
            slotToGame.put(slot, id);
        }

        public UUID getGame(int slot) {
            return slotToGame.get(slot);
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public static class CreateHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public static class SpinHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public static void openMainGUI(Player player, CelesFlip plugin) {
        MainHolder holder = new MainHolder();
        Inventory inv = Bukkit.createInventory(holder, 54, color("&d&lCeles &5Flip"));

        ItemStack filler = makeItem(Material.PURPLE_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 54; i++) {
            if (i < 9 || i >= 45) {
                inv.setItem(i, filler);
            }
        }

        int slot = 9;
        for (CoinflipManager.CoinflipGame game : plugin.getManager().getActiveGames()) {
            if (slot >= 45) break;

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            if (meta != null) {
                meta.setOwningPlayer(Bukkit.getOfflinePlayer(game.getCreatorId()));
                meta.setDisplayName(color("&d" + game.getCreatorName() + " &7- &a$" + plugin.getManager().formatMoney(game.getAmount())));

                List<String> lore = new ArrayList<>();
                lore.add(color("&7Bet Amount: &a$" + plugin.getManager().formatMoney(game.getAmount())));
                lore.add(color("&7Total Pot: &6$" + plugin.getManager().formatMoney(game.getAmount() * 2.0)));
                lore.add("");
                if (game.getCreatorId().equals(player.getUniqueId())) {
                    lore.add(color("&cClick to cancel & refund"));
                } else {
                    lore.add(color("&eClick to accept & spin!"));
                }
                meta.setLore(lore);
                head.setItemMeta(meta);
            }

            inv.setItem(slot, head);
            holder.setGame(slot, game.getId());
            slot++;
        }

        ItemStack createBtn = makeItem(
                Material.EMERALD_BLOCK,
                color("&a&lCreate Coinflip"),
                color("&7Set your amount in GUI & register")
        );
        inv.setItem(49, createBtn);

        ItemStack refreshBtn = makeItem(
                Material.ARROW,
                color("&eRefresh"),
                color("&7Reload active games")
        );
        inv.setItem(53, refreshBtn);

        player.openInventory(inv);
    }

    public static void openCreateGUI(Player player, CelesFlip plugin) {
        CreateHolder holder = new CreateHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, color("&5Create &dCoinflip"));

        ItemStack pane = makeItem(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, pane);
        }

        double draft = plugin.getManager().getDraftAmount(player.getUniqueId());
        inv.setItem(10, makeItem(Material.RED_STAINED_GLASS_PANE, color("&c-1,000")));
        inv.setItem(11, makeItem(Material.ORANGE_STAINED_GLASS_PANE, color("&6-100")));

        ItemStack amountDisplay = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) amountDisplay.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(player);
            meta.setDisplayName(color("&d&lCurrent Bet: &a$" + plugin.getManager().formatMoney(draft)));
            meta.setLore(Arrays.asList(
                    color("&7Balance: &a$" + plugin.getManager().formatMoney(plugin.getEconomy().getBalance(player))),
                    color("&7Use +/- buttons or type custom amount")
            ));
            amountDisplay.setItemMeta(meta);
        }
        inv.setItem(13, amountDisplay);

        inv.setItem(15, makeItem(Material.LIME_STAINED_GLASS_PANE, color("&a+100")));
        inv.setItem(16, makeItem(Material.GREEN_STAINED_GLASS_PANE, color("&2+1,000")));

        inv.setItem(20, makeItem(Material.NAME_TAG, color("&eType Custom Amount"), color("&7Click to enter in chat")));
        inv.setItem(22, makeItem(Material.EMERALD, color("&a&lConfirm & Register"), color("&7Lock balance & list coinflip")));
        inv.setItem(24, makeItem(Material.BARRIER, color("&cBack"), color("&7Return to coinflip list")));

        player.openInventory(inv);
    }

    public static void openSpinInventory(Player player, CoinflipManager.CoinflipGame game) {
        SpinHolder holder = new SpinHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, color("&6&lSpinning Coinflip..."));
        player.openInventory(inv);
        updateSpinInventory(player, game, true);
    }

    public static void updateSpinInventory(Player player, CoinflipManager.CoinflipGame game, boolean creatorHighlight) {
        Inventory inv = player.getOpenInventory().getTopInventory();
        if (!(inv.getHolder() instanceof SpinHolder)) return;

        ItemStack pane = makeItem(creatorHighlight ? Material.PURPLE_STAINED_GLASS_PANE : Material.ORANGE_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, pane);
        }

        inv.setItem(11, makeHead(game.getCreatorId(), color("&d" + game.getCreatorName())));
        inv.setItem(13, makeItem(Material.GOLD_INGOT, color("&6&lVS"), color("&7Amount: &a$" + CelesFlip.getInstance().getManager().formatMoney(game.getAmount()))));
        inv.setItem(15, makeItem(creatorHighlight ? Material.LIME_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE, color("&eRolling...")));
    }

    public static void showSpinResult(Player player, CoinflipManager.CoinflipGame game, String winnerName, boolean youWon) {
        Inventory inv = player.getOpenInventory().getTopInventory();
        if (!(inv.getHolder() instanceof SpinHolder)) return;

        Material glass = youWon ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
        ItemStack pane = makeItem(glass, " ");
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, pane);
        }

        inv.setItem(13, makeItem(
                youWon ? Material.DIAMOND : Material.BARRIER,
                color(youWon ? "&a&lYOU WON!" : "&c&lYOU LOST"),
                color("&7Winner: &e" + winnerName),
                color("&7Pot: &6$" + CelesFlip.getInstance().getManager().formatMoney(game.getAmount() * 2.0))
        ));
    }

    private static ItemStack makeHead(UUID uuid, String name) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
            meta.setDisplayName(name);
            head.setItemMeta(meta);
        }
        return head;
    }

    private static ItemStack makeItem(Material mat, String name, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) {
                meta.setLore(Arrays.asList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private static String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
