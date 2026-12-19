package com.servidor.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.RayTraceResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Encantamento 3x3: o livro so e vendido na /loja. Arraste o livro sobre uma picareta (no inventario)
 * para aplicar. Com a picareta na mao, quebra 3x3; agachado, quebra so 1 bloco.
 */
public final class MiningEnchant implements Listener {
    private final CorePlugin plugin;
    private final NamespacedKey keyEnchant;
    private final NamespacedKey keyBook;

    public MiningEnchant(CorePlugin plugin) {
        this.plugin = plugin;
        this.keyEnchant = new NamespacedKey(plugin, "ench_3x3");
        this.keyBook = new NamespacedKey(plugin, "livro_3x3");
    }

    public ItemStack createBook() {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = book.getItemMeta();
        meta.displayName(Util.color("&dLivro de Encantamento: &b3x3").decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Util.color("&7Arraste este livro sobre uma &fpicareta").decoration(TextDecoration.ITALIC, false));
        lore.add(Util.color("&7no seu inventario para aplicar.").decoration(TextDecoration.ITALIC, false));
        lore.add(Util.color("&8Agache para quebrar 1 bloco so.").decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(keyBook, PersistentDataType.BYTE, (byte) 1);
        book.setItemMeta(meta);
        return book;
    }

    public boolean isBook(ItemStack it) {
        return it != null && it.getType() == Material.ENCHANTED_BOOK && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(keyBook, PersistentDataType.BYTE);
    }

    private static boolean isPickaxe(ItemStack it) {
        return it != null && it.getType().name().endsWith("_PICKAXE");
    }

    public boolean has3x3(ItemStack it) {
        return isPickaxe(it) && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(keyEnchant, PersistentDataType.BYTE);
    }

    // ---------------- Aplicar o livro na picareta ----------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onApply(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT) return;
        ItemStack cursor = e.getCursor();
        ItemStack target = e.getCurrentItem();
        if (!isBook(cursor) || !isPickaxe(target)) return;

        e.setCancelled(true);
        if (has3x3(target)) {
            Util.err(p, "Essa picareta ja tem o encantamento 3x3.");
            return;
        }
        ItemMeta meta = target.getItemMeta();
        meta.getPersistentDataContainer().set(keyEnchant, PersistentDataType.BYTE, (byte) 1);
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Util.color("&7Encantamento: &b3x3").decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        target.setItemMeta(meta);
        e.setCurrentItem(target);

        if (cursor.getAmount() <= 1) e.setCursor(null);
        else {
            cursor.setAmount(cursor.getAmount() - 1);
            e.setCursor(cursor);
        }
        Util.ok(p, "Encantamento &b3x3 &aaplicado na picareta! Agache para quebrar 1 bloco so.");
    }

    // ---------------- Quebrar 3x3 ----------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.isSneaking()) return;
        if (p.getGameMode() != GameMode.SURVIVAL) return;
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!has3x3(tool)) return;

        Block center = e.getBlock();
        BlockFace face = faceOf(p, center);

        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                if (a == 0 && b == 0) continue;
                int dx = 0;
                int dy = 0;
                int dz = 0;
                switch (face) {
                    case UP, DOWN -> { dx = a; dz = b; }
                    case NORTH, SOUTH -> { dx = a; dy = b; }
                    default -> { dz = a; dy = b; }
                }
                Block t = center.getRelative(dx, dy, dz);
                if (!canBreak(t, tool)) continue;
                if (!useDurability(tool)) return;
                t.breakNaturally(tool);
            }
        }
        p.getInventory().setItemInMainHand(tool);
    }

    private BlockFace faceOf(Player p, Block center) {
        RayTraceResult r = p.rayTraceBlocks(7.0);
        if (r != null && r.getHitBlockFace() != null) return r.getHitBlockFace();
        float pitch = p.getLocation().getPitch();
        if (pitch > 50) return BlockFace.UP;
        if (pitch < -50) return BlockFace.DOWN;
        BlockFace f = p.getFacing();
        return f.getOppositeFace();
    }

    private boolean canBreak(Block b, ItemStack tool) {
        Material m = b.getType();
        if (m.isAir() || b.isLiquid()) return false;
        if (m.getHardness() < 0) return false;                 // bedrock etc.
        if (b.getState() instanceof TileState) return false;    // baus, spawners, placas...
        return b.getBlockData().isPreferredTool(tool);          // so o que a picareta quebra bem
    }

    /** Gasta 1 de durabilidade; devolve false se a picareta esta quase quebrando. */
    private boolean useDurability(ItemStack tool) {
        ItemMeta meta = tool.getItemMeta();
        if (!(meta instanceof Damageable d)) return true;
        int max = tool.getType().getMaxDurability();
        if (max <= 0) return true;
        if (d.getDamage() >= max - 3) return false;
        d.setDamage(d.getDamage() + 1);
        tool.setItemMeta(d);
        return true;
    }
}
