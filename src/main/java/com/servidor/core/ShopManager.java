package com.servidor.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /loja (vender, comprar) e /vender. Vende itens do inventario e cabecas por coins. */
public final class ShopManager implements Listener, CommandExecutor, TabCompleter {
    private enum Kind { MAIN, SELL, BUY }

    private static final class ShopHolder implements InventoryHolder {
        final Kind kind;
        Inventory inventory;

        ShopHolder(Kind kind) { this.kind = kind; }

        @Override
        public Inventory getInventory() { return inventory; }
    }

    private static final int SELL_AREA = 45;
    private static final int SELL_BUTTON = 49;

    private final CorePlugin plugin;
    private final Map<Material, Long> prices = new EnumMap<>(Material.class);

    public ShopManager(CorePlugin plugin) {
        this.plugin = plugin;
        loadPrices();
    }

    public void loadPrices() {
        prices.clear();
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("loja.precos");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            Material m = Material.matchMaterial(k);
            if (m == null) {
                plugin.getLogger().warning("Material invalido em loja.precos: " + k);
                continue;
            }
            prices.put(m, s.getLong(k));
        }
    }

    /** Preco por unidade; 0 se o item nao pode ser vendido. */
    private long unitPrice(ItemStack it) {
        if (it == null || it.getType().isAir()) return 0;
        long head = plugin.heads().headValue(it);
        if (head > 0) return head;
        if (it.hasItemMeta()) return 0; // itens com nome/encantamento/metadados nao sao vendaveis
        return prices.getOrDefault(it.getType(), 0L);
    }

    // ---------------- Comandos ----------------

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
        if (!(sender instanceof Player p)) {
            Util.err(sender, "Apenas jogadores podem usar este comando.");
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("loja")) {
            open(p, Kind.MAIN);
            return true;
        }
        if (a.length > 0 && (a[0].equalsIgnoreCase("mao") || a[0].equalsIgnoreCase("hand"))) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            long unit = unitPrice(hand);
            if (unit <= 0) { Util.err(p, "Esse item nao pode ser vendido."); return true; }
            long total = unit * hand.getAmount();
            p.getInventory().setItemInMainHand(null);
            plugin.economy().add(p.getUniqueId(), total);
            Util.ok(p, "Vendido por &e" + plugin.economy().format(total) + " coins&a.");
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
            return true;
        }
        open(p, Kind.SELL);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (cmd.getName().equalsIgnoreCase("vender") && a.length == 1) return Util.match(List.of("mao"), a[0]);
        return List.of();
    }

    // ---------------- Janelas ----------------

    private ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Util.color(name).decoration(TextDecoration.ITALIC, false));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Util.color(s).decoration(TextDecoration.ITALIC, false));
        meta.lore(l);
        it.setItemMeta(meta);
        return it;
    }

    private void fillPanes(Inventory inv, int from, int to) {
        for (int i = from; i < to; i++) {
            if (inv.getItem(i) == null) inv.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));
        }
    }

    private void open(Player p, Kind kind) {
        ShopHolder h = new ShopHolder(kind);
        EconomyManager eco = plugin.economy();
        switch (kind) {
            case MAIN -> {
                h.inventory = Bukkit.createInventory(h, 27, Component.text("Loja do servidor"));
                h.inventory.setItem(11, item(Material.CHEST, "&aVender itens",
                        "&7Coloque itens (e cabecas de jogadores)", "&7e receba coins."));
                h.inventory.setItem(13, item(Material.EMERALD, "&bComprar", "&7Encantamentos e mais."));
                h.inventory.setItem(15, item(Material.GOLD_INGOT, "&eSeus coins",
                        "&f" + eco.format(eco.get(p.getUniqueId())) + " coins"));
                fillPanes(h.inventory, 0, 27);
            }
            case BUY -> {
                h.inventory = Bukkit.createInventory(h, 27, Component.text("Loja - Comprar"));
                long price = plugin.getConfig().getLong("loja.encantamento-3x3.preco", 25000);
                h.inventory.setItem(11, item(Material.ENCHANTED_BOOK, "&dLivro de Encantamento: &b3x3",
                        "&7Faz a picareta quebrar &f3x3 &7blocos.", "&7Agache para quebrar 1 bloco so.",
                        "", "&7Preco: &e" + eco.format(price) + " coins", "&aClique para comprar"));
                h.inventory.setItem(15, item(Material.GOLD_INGOT, "&eSeus coins",
                        "&f" + eco.format(eco.get(p.getUniqueId())) + " coins"));
                h.inventory.setItem(22, item(Material.ARROW, "&7Voltar"));
                fillPanes(h.inventory, 0, 27);
            }
            case SELL -> {
                h.inventory = Bukkit.createInventory(h, 54, Component.text("Loja - Vender"));
                for (int i = SELL_AREA; i < 54; i++) h.inventory.setItem(i, item(Material.GRAY_STAINED_GLASS_PANE, " "));
                updateSellButton(h.inventory);
            }
        }
        p.openInventory(h.inventory);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
    }

    private long sellTotal(Inventory inv) {
        long total = 0;
        for (int i = 0; i < SELL_AREA; i++) {
            ItemStack it = inv.getItem(i);
            total += unitPrice(it) * (it == null ? 0 : it.getAmount());
        }
        return total;
    }

    private void updateSellButton(Inventory inv) {
        long total = sellTotal(inv);
        inv.setItem(SELL_BUTTON, item(Material.EMERALD_BLOCK, "&a✔ Vender tudo",
                "&7Total: &e" + plugin.economy().format(total) + " coins",
                "&8Itens sem preco voltam para voce."));
    }

    // ---------------- Eventos ----------------

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof ShopHolder h)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        if (h.kind == Kind.SELL) {
            boolean inTop = e.getClickedInventory() == top;
            if (inTop && e.getSlot() >= SELL_AREA) {
                e.setCancelled(true);
                if (e.getSlot() == SELL_BUTTON) sell(p, top);
                return;
            }
            // clique normal: deixa mover itens e atualiza o total no proximo tick
            Bukkit.getScheduler().runTask(plugin, () -> updateSellButton(top));
            return;
        }

        e.setCancelled(true);
        if (e.getClickedInventory() != top) return;
        int slot = e.getSlot();
        if (h.kind == Kind.MAIN) {
            if (slot == 11) open(p, Kind.SELL);
            else if (slot == 13) open(p, Kind.BUY);
        } else if (h.kind == Kind.BUY) {
            if (slot == 22) open(p, Kind.MAIN);
            else if (slot == 11) buyBook(p);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof ShopHolder h)) return;
        if (h.kind != Kind.SELL) { e.setCancelled(true); return; }
        for (int raw : e.getRawSlots()) {
            if (raw >= SELL_AREA && raw < 54) { e.setCancelled(true); return; }
        }
        Bukkit.getScheduler().runTask(plugin, () -> updateSellButton(top));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        Inventory inv = e.getInventory();
        if (!(inv.getHolder() instanceof ShopHolder h) || h.kind != Kind.SELL) return;
        if (!(e.getPlayer() instanceof Player p)) return;
        for (int i = 0; i < SELL_AREA; i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || it.getType().isAir()) continue;
            inv.setItem(i, null);
            for (ItemStack rest : p.getInventory().addItem(it).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), rest);
            }
        }
    }

    private void sell(Player p, Inventory inv) {
        long total = 0;
        int sold = 0;
        for (int i = 0; i < SELL_AREA; i++) {
            ItemStack it = inv.getItem(i);
            long unit = unitPrice(it);
            if (unit <= 0) continue;
            total += unit * it.getAmount();
            sold += it.getAmount();
            inv.setItem(i, null);
        }
        if (total <= 0) {
            Util.err(p, "Nenhum item vendavel na janela.");
            return;
        }
        plugin.economy().add(p.getUniqueId(), total);
        Util.ok(p, "Voce vendeu &f" + sold + " &aitem(ns) por &e" + plugin.economy().format(total) + " coins&a.");
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        updateSellButton(inv);
    }

    private void buyBook(Player p) {
        long price = plugin.getConfig().getLong("loja.encantamento-3x3.preco", 25000);
        EconomyManager eco = plugin.economy();
        if (!eco.take(p.getUniqueId(), price)) {
            Util.err(p, "Voce precisa de " + eco.format(price) + " coins (tem " + eco.format(eco.get(p.getUniqueId())) + ").");
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        for (ItemStack rest : p.getInventory().addItem(plugin.enchants().createBook()).values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), rest);
        }
        Util.ok(p, "Voce comprou o livro &b3x3&a! Arraste-o sobre uma picareta no inventario.");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        open(p, Kind.BUY);
    }

    /** Devolve itens de janelas de venda abertas (chamado ao desligar). */
    public void shutdown() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof ShopHolder) p.closeInventory();
        }
    }
}
