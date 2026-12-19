package com.servidor.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Cabecas de jogadores mortos: valor depende das kills que a VITIMA ja tinha. Vendidas na /loja. */
public final class HeadManager implements Listener {
    private final CorePlugin plugin;
    private final NamespacedKey keyKills;
    private final NamespacedKey keyOwner;
    /** assassino -> (vitima -> ultimo momento) */
    private final Map<UUID, Map<UUID, Long>> recent = new HashMap<>();

    public HeadManager(CorePlugin plugin) {
        this.plugin = plugin;
        this.keyKills = new NamespacedKey(plugin, "cabeca_kills");
        this.keyOwner = new NamespacedKey(plugin, "cabeca_dono");
    }

    public long valueFor(int kills) {
        long base = plugin.getConfig().getLong("cabecas.valor-base", 100);
        long per = plugin.getConfig().getLong("cabecas.por-kill", 50);
        return base + per * kills;
    }

    public ItemStack createHead(Player victim, int victimKills) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(victim);
        sm.displayName(Util.color("&cCabeca de &f" + victim.getName()).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Util.color("&7Kills da vitima: &f" + victimKills).decoration(TextDecoration.ITALIC, false));
        lore.add(Util.color("&7Vale &e" + valueFor(victimKills) + " coins &7na &e/loja").decoration(TextDecoration.ITALIC, false));
        sm.lore(lore);
        PersistentDataContainer pdc = sm.getPersistentDataContainer();
        pdc.set(keyKills, PersistentDataType.INTEGER, victimKills);
        pdc.set(keyOwner, PersistentDataType.STRING, victim.getName());
        head.setItemMeta(sm);
        return head;
    }

    /** Valor por unidade se o item for uma cabeca de jogador; -1 caso contrario. */
    public long headValue(ItemStack it) {
        if (it == null || it.getType() != Material.PLAYER_HEAD || !it.hasItemMeta()) return -1;
        Integer kills = it.getItemMeta().getPersistentDataContainer().get(keyKills, PersistentDataType.INTEGER);
        return kills == null ? -1 : valueFor(kills);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        StatsManager stats = plugin.stats();
        int victimKills = stats.kills(victim.getUniqueId());

        stats.addDeath(victim.getUniqueId());
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) return;
        stats.addKill(killer.getUniqueId());

        // anti-farm: mesma vitima pelo mesmo assassino dentro do cooldown nao dropa cabeca
        long cooldown = plugin.getConfig().getLong("cabecas.cooldown-mesmo-jogador-minutos", 10) * 60_000L;
        Map<UUID, Long> map = recent.computeIfAbsent(killer.getUniqueId(), k -> new HashMap<>());
        long now = System.currentTimeMillis();
        Long last = map.get(victim.getUniqueId());
        map.put(victim.getUniqueId(), now);
        if (last != null && now - last < cooldown) {
            Util.info(killer, "&cEssa vitima foi morta por voce ha pouco tempo: nao dropou cabeca.");
            return;
        }

        victim.getWorld().dropItemNaturally(victim.getLocation(), createHead(victim, victimKills));
        Util.ok(killer, "A cabeca de &c" + victim.getName() + " &adropou! Vale &e" + valueFor(victimKills) + " coins &ana /loja.");
    }
}
