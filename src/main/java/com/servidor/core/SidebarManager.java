package com.servidor.core;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.UUID;

/** Scoreboard lateral: Player, Cargo, Dinheiro, Ktd e Tempo jogado. */
public final class SidebarManager {
    private static final int LINES = 7;
    private final CorePlugin plugin;

    public SidebarManager(CorePlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, 20L, 20L);
    }

    private String entry(int i) { return "\u00a7" + Integer.toHexString(i); }

    private void updateAll() {
        if (!plugin.getConfig().getBoolean("scoreboard.ativo", true)) return;
        for (Player p : Bukkit.getOnlinePlayers()) update(p);
    }

    private void update(Player p) {
        Scoreboard sb = plugin.ranks().boardOf(p);
        if (p.getScoreboard() != sb) p.setScoreboard(sb);

        Objective obj = sb.getObjective("core_side");
        if (obj == null) {
            obj = sb.registerNewObjective("core_side", Criteria.DUMMY,
                    Util.color(plugin.getConfig().getString("scoreboard.titulo", "&b&lSERVIDOR")));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            for (int i = 0; i < LINES; i++) {
                Team t = sb.getTeam("core_l" + i);
                if (t == null) t = sb.registerNewTeam("core_l" + i);
                t.addEntry(entry(i));
                obj.getScore(entry(i)).setScore(LINES - i);
            }
        }

        UUID id = p.getUniqueId();
        RankManager.Rank rank = plugin.ranks().getRank(p);
        String cargo = rank == null ? "&7Sem cargo" : rank.prefix;
        String[] lines = {
                "",
                "&bPlayer: &f" + p.getName(),
                "&bCargo: &f" + cargo,
                "&bDinheiro: &e" + plugin.economy().format(plugin.economy().get(id)),
                "&bKtd: &f" + plugin.stats().kills(id) + "/" + plugin.stats().deaths(id)
                        + " &7(" + plugin.stats().ratio(id) + ")",
                "&bTempo jogado: &f" + StatsManager.formatTime(plugin.stats().playSeconds(id)),
                ""
        };
        for (int i = 0; i < LINES; i++) {
            Team t = sb.getTeam("core_l" + i);
            if (t != null) t.prefix(lines[i].isEmpty() ? Component.empty() : Util.color(lines[i]));
        }
    }
}
