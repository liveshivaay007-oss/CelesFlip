package fun.celestix.coinflip;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

public class CelesFlip extends JavaPlugin {

    private static CelesFlip instance;
    private Economy economy;
    private CoinflipManager manager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        if (!setupEconomy()) {
            getLogger().severe("Vault economy plugin not found! Disabling CelesFlip.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.manager = new CoinflipManager(this);

        CoinflipCommand command = new CoinflipCommand(this);
        if (getCommand("coinflip") != null) {
            getCommand("coinflip").setExecutor(command);
        }

        getServer().getPluginManager().registerEvents(new CoinflipListener(this), this);
        getLogger().info("CelesFlip enabled.");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.refundAllActive();
        }
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        economy = rsp.getProvider();
        return economy != null;
    }

    public static CelesFlip getInstance() {
        return instance;
    }

    public Economy getEconomy() {
        return economy;
    }

    public CoinflipManager getManager() {
        return manager;
    }
}
