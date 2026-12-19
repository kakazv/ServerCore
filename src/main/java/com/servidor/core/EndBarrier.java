package com.servidor.core;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Barreira do The End (world border):
 * - ate o dia "dias-fechado" (7) o End fica fechado;
 * - no dia 7 a ilha principal e liberada (raio-inicial) e o raio cresce todo dia;
 * - no dia "dias-total" (60) a barreira some.
 */
public final class EndBarrier implements Listener, CommandExecutor, TabCompleter {
    private static final long DAY_MS = 86_400_000L;
    private static final double MAX_SIZE = 59_999_968.0;

    private final CorePlugin plugin;
    private final File file;
    private long startMs;
    private long lastRadius = Long.MIN_VALUE;

    public EndBarrier(CorePlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "barreira.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        this.startMs = cfg.getLong("inicio", 0L);
        if (startMs <= 0) {
            startMs = System.currentTimeMillis();
            save();
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::apply, 40L, 1200L); // confere a cada minuto
    }

    private void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.set("inicio", startMs);
        try {
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Nao foi possivel salvar barreira.yml: " + ex.getMessage());
        }
    }

    private boolean enabled() { return plugin.getConfig().getBoolean("barreira-end.ativo", true); }

    /** Dia atual (0 = primeiro dia do servidor). */
    public long day() { return Math.max(0, (System.currentTimeMillis() - startMs) / DAY_MS); }

    private int closedDays() { return plugin.getConfig().getInt("barreira-end.dias-fechado", 7); }

    private int totalDays() { return Math.max(closedDays() + 1, plugin.getConfig().getInt("barreira-end.dias-total", 60)); }

    public boolean isClosed() { return enabled() && day() < closedDays(); }

    /** Raio em blocos; 0 = fechado; -1 = sem barreira. */
    public long radius() {
        if (!enabled()) return -1;
        long d = day();
        int closed = closedDays();
        int total = totalDays();
        if (d < closed) return 0;
        if (d >= total) return -1;
        long r0 = plugin.getConfig().getLong("barreira-end.raio-inicial", 200);
        long r1 = plugin.getConfig().getLong("barreira-end.raio-final", 6000);
        return r0 + (d - closed) * (r1 - r0) / (total - closed);
    }

    private World endWorld() {
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() == World.Environment.THE_END) return w;
        }
        return null;
    }

    public void apply() {
        World w = endWorld();
        if (w == null) return;
        long r = radius();
        WorldBorder b = w.getWorldBorder();
        b.setCenter(0, 0);
        b.setWarningDistance(8);
        if (r < 0) {
            b.setSize(MAX_SIZE);
        } else if (r == 0) {
            b.setSize(100);
        } else {
            double size = r * 2.0;
            if (lastRadius > 0 && r > lastRadius) b.setSize(size, 10); // cresce suavemente
            else b.setSize(size);
        }
        lastRadius = r;
    }

    // ---------------- Bloqueio de entrada enquanto fechado ----------------

    private void warnClosed(Player p) {
        long left = closedDays() - day();
        Util.err(p, "O The End ainda esta fechado! Abre em &e" + left + " dia(s)&c.");
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent e) {
        Location to = e.getTo();
        if (to == null || to.getWorld() == null) return;
        if (to.getWorld().getEnvironment() != World.Environment.THE_END) return;
        if (!isClosed() || e.getPlayer().hasPermission("core.admin")) return;
        e.setCancelled(true);
        warnClosed(e.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (p.getWorld().getEnvironment() != World.Environment.THE_END) return;
        if (!isClosed() || p.hasPermission("core.admin")) return;
        warnClosed(p);
        p.teleportAsync(e.getFrom().getSpawnLocation(), PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    // ---------------- Comando ----------------

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
        if (a.length >= 1 && sender.hasPermission("core.admin")) {
            if (a[0].equalsIgnoreCase("dia") && a.length >= 2) {
                try {
                    long d = Long.parseLong(a[1]);
                    startMs = System.currentTimeMillis() - Math.max(0, d) * DAY_MS;
                    save();
                    apply();
                    Util.ok(sender, "Barreira ajustada para o dia " + d + ".");
                } catch (NumberFormatException ex) {
                    Util.err(sender, "Numero invalido.");
                }
                return true;
            }
            if (a[0].equalsIgnoreCase("reiniciar")) {
                startMs = System.currentTimeMillis();
                save();
                apply();
                Util.ok(sender, "Barreira reiniciada (dia 0).");
                return true;
            }
        }
        if (!enabled()) { Util.info(sender, "A barreira do The End esta desativada."); return true; }
        long r = radius();
        long d = day();
        int closed = closedDays();
        int total = totalDays();
        Util.info(sender, "&5The End &7- dia &f" + d + "&7 do servidor");
        if (r == 0) {
            Util.info(sender, "&cFechado. &7A ilha principal libera em &e" + (closed - d) + " dia(s)&7.");
        } else if (r < 0) {
            Util.info(sender, "&aSem barreira! O The End inteiro esta liberado.");
        } else {
            Util.info(sender, "Area liberada: raio de &e" + r + " blocos &7(aumenta todo dia).");
            Util.info(sender, "Sem barreira em &e" + (total - d) + " dia(s)&7.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 1 && s.hasPermission("core.admin")) return Util.match(List.of("dia", "reiniciar"), a[0]);
        return List.of();
    }
}
