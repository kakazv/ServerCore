package com.servidor.core;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Kills, mortes e tempo jogado (usado no scoreboard e no valor das cabecas). */
public final class StatsManager implements Listener {
    private static final class Stat {
        int kills;
        int deaths;
        long seconds;
    }

    private final CorePlugin plugin;
    private final File file;
    private final Map<UUID, Stat> stats = new ConcurrentHashMap<>();
    private final Map<UUID, Long> sessionStart = new ConcurrentHashMap<>();

    public StatsManager(CorePlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "stats.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = cfg.getConfigurationSection("jogadores");
        if (s != null) {
            for (String k : s.getKeys(false)) {
                try {
                    Stat st = new Stat();
                    st.kills = s.getInt(k + ".kills");
                    st.deaths = s.getInt(k + ".mortes");
                    st.seconds = s.getLong(k + ".segundos");
                    stats.put(UUID.fromString(k), st);
                } catch (IllegalArgumentException ignored) { }
            }
        }
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) sessionStart.put(p.getUniqueId(), now);

        Bukkit.getScheduler().runTaskTimer(plugin, this::save, 6000L, 6000L);
    }

    private Stat of(UUID id) { return stats.computeIfAbsent(id, k -> new Stat()); }

    public int kills(UUID id) { return of(id).kills; }

    public int deaths(UUID id) { return of(id).deaths; }

    public void addKill(UUID id) { of(id).kills++; }

    public void addDeath(UUID id) { of(id).deaths++; }

    public String ratio(UUID id) {
        Stat s = of(id);
        double r = s.deaths == 0 ? s.kills : (double) s.kills / s.deaths;
        return String.format(java.util.Locale.US, "%.2f", r);
    }

    /** Tempo jogado total em segundos (inclui a sessao atual). */
    public long playSeconds(UUID id) {
        long base = of(id).seconds;
        Long start = sessionStart.get(id);
        if (start != null) base += (System.currentTimeMillis() - start) / 1000L;
        return base;
    }

    public static String formatTime(long secs) {
        long d = secs / 86400;
        long h = (secs % 86400) / 3600;
        long m = (secs % 3600) / 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        return m + "m";
    }

    private void closeSession(UUID id) {
        Long start = sessionStart.remove(id);
        if (start != null) of(id).seconds += (System.currentTimeMillis() - start) / 1000L;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        sessionStart.put(e.getPlayer().getUniqueId(), System.currentTimeMillis());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        closeSession(e.getPlayer().getUniqueId());
        save();
    }

    public synchronized void save() {
        long now = System.currentTimeMillis();
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Stat> e : stats.entrySet()) {
            long secs = e.getValue().seconds;
            Long start = sessionStart.get(e.getKey());
            if (start != null) secs += (now - start) / 1000L;
            String p = "jogadores." + e.getKey();
            cfg.set(p + ".kills", e.getValue().kills);
            cfg.set(p + ".mortes", e.getValue().deaths);
            cfg.set(p + ".segundos", secs);
        }
        try {
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Nao foi possivel salvar stats.yml: " + ex.getMessage());
        }
    }
}
