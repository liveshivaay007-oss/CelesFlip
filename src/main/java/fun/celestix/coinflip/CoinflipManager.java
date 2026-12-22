package fun.celestix.coinflip;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class CoinflipManager {

    public static class CoinflipGame {
        private final UUID id;
        private final UUID creatorId;
        private final String creatorName;
        private final double amount;
        private boolean locked;

        public CoinflipGame(UUID id, UUID creatorId, String creatorName, double amount) {
            this.id = id;
            this.creatorId = creatorId;
            this.creatorName = creatorName;
            this.amount = amount;
            this.locked = false;
        }

        public UUID getId() {
            return id;
        }

        public UUID getCreatorId() {
            return creatorId;
        }

        public String getCreatorName() {
            return creatorName;
        }

        public double getAmount() {
            return amount;
        }

        public boolean isLocked() {
            return locked;
        }

        public void setLocked(boolean locked) {
            this.locked = locked;
        }
    }

    private final CelesFlip plugin;
    private final Map<UUID, CoinflipGame> activeGames = new ConcurrentHashMap<>();
    private final Map<UUID, Double> draftAmounts = new ConcurrentHashMap<>();
    private final Set<UUID> awaitingChatAmount = ConcurrentHashMap.newKeySet();

    public CoinflipManager(CelesFlip plugin) {
        this.plugin = plugin;
    }

    public Collection<CoinflipGame> getActiveGames() {
        return activeGames.values();
    }

    public CoinflipGame getGame(UUID id) {
        return activeGames.get(id);
    }

    public double getDraftAmount(UUID playerId) {
        double min = plugin.getConfig().getDouble("settings.min-amount", 100.0);
        return draftAmounts.getOrDefault(playerId, min);
    }

    public void setDraftAmount(UUID playerId, double amount) {
        double min = plugin.getConfig().getDouble("settings.min-amount", 100.0);
        double max = plugin.getConfig().getDouble("settings.max-amount", 10000000.0);
        double clamped = Math.max(min, Math.min(max, amount));
        draftAmounts.put(playerId, clamped);
    }

    public void setAwaitingChatAmount(UUID playerId, boolean awaiting) {
        if (awaiting) {
            awaitingChatAmount.add(playerId);
        } else {
            awaitingChatAmount.remove(playerId);
        }
    }

    public boolean isAwaitingChatAmount(UUID playerId) {
        return awaitingChatAmount.contains(playerId);
    }

    public boolean createGame(Player player, double amount) {
        double min = plugin.getConfig().getDouble("settings.min-amount", 100.0);
        double max = plugin.getConfig().getDouble("settings.max-amount", 10000000.0);

        if (amount < min || amount > max || Double.isNaN(amount) || Double.isInfinite(amount)) {
            player.sendMessage(color(getPrefix() + getMessage("invalid-amount")));
            return false;
        }

        if (!plugin.getEconomy().has(player, amount)) {
            player.sendMessage(color(getPrefix() + getMessage("not-enough-money")));
            return false;
        }

        plugin.getEconomy().withdrawPlayer(player, amount);

        UUID gameId = UUID.randomUUID();
        CoinflipGame game = new CoinflipGame(gameId, player.getUniqueId(), player.getName(), amount);
        activeGames.put(gameId, game);

        playSound(player, "sounds.create", Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
        String msg = getMessage("created").replace("%amount%", formatMoney(amount));
        player.sendMessage(color(getPrefix() + msg));
        return true;
    }

    public boolean cancelGame(Player player, UUID gameId) {
        CoinflipGame game = activeGames.get(gameId);
        if (game == null || game.isLocked()) {
            return false;
        }
        if (!game.getCreatorId().equals(player.getUniqueId())) {
            return false;
        }

        activeGames.remove(gameId);
        plugin.getEconomy().depositPlayer(player, game.getAmount());

        String msg = getMessage("cancelled").replace("%amount%", formatMoney(game.getAmount()));
        player.sendMessage(color(getPrefix() + msg));
        return true;
    }

    public void startSpin(Player challenger, UUID gameId) {
        CoinflipGame game = activeGames.get(gameId);
        if (game == null || game.isLocked()) {
            return;
        }

        double amount = game.getAmount();
        if (!plugin.getEconomy().has(challenger, amount)) {
            challenger.sendMessage(color(getPrefix() + getMessage("not-enough-money")));
            return;
        }

        game.setLocked(true);
        activeGames.remove(gameId);
        plugin.getEconomy().withdrawPlayer(challenger, amount);

        Player creator = Bukkit.getPlayer(game.getCreatorId());
        List<Player> participants = new ArrayList<>();
        participants.add(challenger);
        if (creator != null && creator.isOnline()) {
            participants.add(creator);
        }

        int totalTicks = plugin.getConfig().getInt("settings.spin-ticks", 24);
        long period = Math.max(1L, plugin.getConfig().getLong("settings.spin-period-ticks", 2L));

        new BukkitRunnable() {
            int step = 0;
            final Random random = new Random();

            @Override
            public void run() {
                if (step < totalTicks) {
                    boolean creatorTurn = (step % 2 == 0);
                    for (Player p : participants) {
                        if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() instanceof CoinflipGUI.SpinHolder) {
                            CoinflipGUI.updateSpinInventory(p, game, creatorTurn);
                            playSound(p, "sounds.tick", Sound.BLOCK_NOTE_BLOCK_HAT);
                        }
                    }
                    step++;
                    return;
                }

                boolean creatorWins = random.nextBoolean();
                UUID winnerId = creatorWins ? game.getCreatorId() : challenger.getUniqueId();

                String winnerName = creatorWins ? game.getCreatorName() : challenger.getName();
                String loserName = creatorWins ? challenger.getName() : game.getCreatorName();

                double totalPot = amount * 2.0;
                plugin.getEconomy().depositPlayer(Bukkit.getOfflinePlayer(winnerId), totalPot);

                for (Player p : participants) {
                    if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() instanceof CoinflipGUI.SpinHolder) {
                        CoinflipGUI.showSpinResult(p, game, winnerName, p.getUniqueId().equals(winnerId));
                        if (p.getUniqueId().equals(winnerId)) {
                            playSound(p, "sounds.win", Sound.ENTITY_PLAYER_LEVELUP);
                        } else {
                            playSound(p, "sounds.lose", Sound.ENTITY_VILLAGER_NO);
                        }
                    }
                }

                String broadcast = getMessage("won")
                        .replace("%winner%", winnerName)
                        .replace("%loser%", loserName)
                        .replace("%amount%", formatMoney(amount))
                        .replace("%total%", formatMoney(totalPot));
                Bukkit.broadcastMessage(color(getPrefix() + broadcast));
                cancel();
            }
        }.runTaskTimer(plugin, 0L, period);

        for (Player p : participants) {
            CoinflipGUI.openSpinInventory(p, game);
        }
    }

    public void refundAllActive() {
        for (CoinflipGame game : activeGames.values()) {
            plugin.getEconomy().depositPlayer(Bukkit.getOfflinePlayer(game.getCreatorId()), game.getAmount());
        }
        activeGames.clear();
    }

    private void playSound(Player player, String path, Sound fallback) {
        String soundName = plugin.getConfig().getString(path, fallback.name());
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase(Locale.ROOT));
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException ignored) {
            player.playSound(player.getLocation(), fallback, 1.0f, 1.0f);
        }
    }

    public String getPrefix() {
        return plugin.getConfig().getString("prefix", "&8[&dCeles&5Flip&8] ");
    }

    public String getMessage(String key) {
        return plugin.getConfig().getString("messages." + key, "");
    }

    public String formatMoney(double amount) {
        return String.format(Locale.US, "%,.2f", amount);
    }

    public static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
