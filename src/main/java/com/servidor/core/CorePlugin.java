package com.servidor.core;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class CorePlugin extends JavaPlugin {
    private static CorePlugin instance;

    private TeleportManager teleports;
    private RankManager ranks;
    private ClanManager clans;
    private ClanGui gui;
    private TradeManager trades;
    private EconomyManager economy;
    private StatsManager stats;
    private HeadManager heads;
    private MiningEnchant enchants;
    private ShopManager shop;
    private EndBarrier endBarrier;
    private SidebarManager sidebar;
    private BotManager bot;

    public static CorePlugin get() { return instance; }
    public TeleportManager teleports() { return teleports; }
    public RankManager ranks() { return ranks; }
    public ClanManager clans() { return clans; }
    public ClanGui gui() { return gui; }
    public EconomyManager economy() { return economy; }
    public StatsManager stats() { return stats; }
    public HeadManager heads() { return heads; }
    public MiningEnchant enchants() { return enchants; }
    public ShopManager shop() { return shop; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        // completa o config.yml existente com chaves novas (sem apagar o que voce ja mudou)
        getConfig().options().copyDefaults(true);
        saveConfig();

        economy = new EconomyManager(this);
        stats = new StatsManager(this);
        heads = new HeadManager(this);
        enchants = new MiningEnchant(this);
        teleports = new TeleportManager(this);
        ranks = new RankManager(this);
        clans = new ClanManager(this);
        gui = new ClanGui(this);
        trades = new TradeManager(this);
        shop = new ShopManager(this);
        endBarrier = new EndBarrier(this);
        bot = new BotManager(this);

        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(economy, this);
        pm.registerEvents(stats, this);
        pm.registerEvents(heads, this);
        pm.registerEvents(enchants, this);
        pm.registerEvents(teleports, this);
        pm.registerEvents(ranks, this);
        pm.registerEvents(clans, this);
        pm.registerEvents(gui, this);
        pm.registerEvents(trades, this);
        pm.registerEvents(shop, this);
        pm.registerEvents(endBarrier, this);
        pm.registerEvents(bot, this);
        pm.registerEvents(new ChatListener(this), this);

        TeleportCommands tc = new TeleportCommands(this);
        for (String n : new String[]{"tpa", "tpahere", "tpaccept", "tpdeny", "tpacancel", "tptoggle",
                "tp", "tphere", "tppos", "tpall", "back", "home", "sethome", "delhome", "homes",
                "spawn", "setspawn", "rtp"}) {
            bind(n, tc);
        }
        bind("trocar", trades);
        bind("cargo", new RankCommands(this));
        ClanCommands cc = new ClanCommands(this);
        bind("clan", cc);
        bind("cc", cc);
        MiscCommands misc = new MiscCommands(this);
        bind("enderchest", misc);
        bind("core", misc);
        bind("coins", economy);
        bind("pagar", economy);
        bind("eco", economy);
        bind("loja", shop);
        bind("vender", shop);
        bind("barreira", endBarrier);
        bind("ajuda", bot);

        sidebar = new SidebarManager(this);
        ranks.refreshAll();
        endBarrier.apply();
        getLogger().info("ServidorCore ativado.");
    }

    @Override
    public void onDisable() {
        if (shop != null) shop.shutdown();
        if (trades != null) trades.shutdown();
        if (teleports != null) teleports.shutdown();
        if (economy != null) economy.save();
        if (stats != null) stats.save();
        if (ranks != null) { ranks.save(); ranks.clearTeams(); }
        if (clans != null) clans.save();
    }

    private void bind(String name, CommandExecutor executor) {
        PluginCommand c = getCommand(name);
        if (c == null) {
            getLogger().warning("Comando nao encontrado no plugin.yml: " + name);
            return;
        }
        c.setExecutor(executor);
        if (executor instanceof TabCompleter tab) c.setTabCompleter(tab);
    }
}
