package com.servidor.core;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Economia interna em "coins": /coins, /pagar e /eco (admin). */
public final class EconomyManager implements Listener, CommandExecutor, TabCompleter {
    private final CorePlugin plugin;
    private final File file;
    private final Map<UUID, Long> balances = new ConcurrentHashMap<>();
    private final NumberFormat nf = NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"));

    public EconomyManager(CorePlugin plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "economia.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = cfg.getConfigurationSection("saldos");
        if (s != null) {
            for (String k : s.getKeys(false)) {
                try {
                    balances.put(UUID.fromString(k), s.getLong(k));
                } catch (IllegalArgumentException ignored) { }
            }
        }
    }

    public synchronized void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<UUID, Long> e : balances.entrySet()) cfg.set("saldos." + e.getKey(), e.getValue());
        try {
            cfg.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Nao foi possivel salvar economia.yml: " + ex.getMessage());
        }
    }

    public long get(UUID id) { return balances.getOrDefault(id, 0L); }

    public boolean has(UUID id, long amount) { return get(id) >= amount; }

    public void add(UUID id, long amount) {
        balances.merge(id, amount, Long::sum);
        save();
    }

    public boolean take(UUID id, long amount) {
        if (!has(id, amount)) return false;
        balances.merge(id, -amount, Long::sum);
        save();
        return true;
    }

    public void set(UUID id, long amount) {
        balances.put(id, Math.max(0, amount));
        save();
    }

    public String format(long n) { return nf.format(n); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (!balances.containsKey(id)) {
            balances.put(id, (long) plugin.getConfig().getInt("economia.inicial", 0));
            save();
        }
    }

    // ---------------- Comandos ----------------

    @SuppressWarnings("deprecation")
    private OfflinePlayer findPlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        OfflinePlayer op = Bukkit.getOfflinePlayer(name);
        return op.hasPlayedBefore() ? op : null;
    }

    private long parseAmount(String s) {
        try {
            long v = Long.parseLong(s);
            return v > 0 ? v : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "coins" -> {
                if (a.length == 0) {
                    if (!(sender instanceof Player p)) { Util.err(sender, "Use /coins <jogador>"); return true; }
                    Util.info(p, "Seu saldo: &e" + format(get(p.getUniqueId())) + " coins");
                } else {
                    OfflinePlayer t = findPlayer(a[0]);
                    if (t == null) { Util.err(sender, "Jogador nao encontrado."); return true; }
                    Util.info(sender, "Saldo de &b" + a[0] + "&7: &e" + format(get(t.getUniqueId())) + " coins");
                }
            }
            case "pagar" -> {
                if (!(sender instanceof Player p)) { Util.err(sender, "Apenas jogadores."); return true; }
                if (a.length < 2) { Util.err(p, "Use /pagar <jogador> <valor>"); return true; }
                OfflinePlayer t = findPlayer(a[0]);
                long v = parseAmount(a[1]);
                if (t == null) { Util.err(p, "Jogador nao encontrado."); return true; }
                if (v <= 0) { Util.err(p, "Valor invalido."); return true; }
                if (t.getUniqueId().equals(p.getUniqueId())) { Util.err(p, "Voce nao pode pagar a si mesmo."); return true; }
                if (!take(p.getUniqueId(), v)) { Util.err(p, "Voce nao tem coins suficientes."); return true; }
                add(t.getUniqueId(), v);
                Util.ok(p, "Voce enviou &e" + format(v) + " coins &apara " + a[0] + ".");
                Player on = t.getPlayer();
                if (on != null) Util.ok(on, "Voce recebeu &e" + format(v) + " coins &ade " + p.getName() + ".");
            }
            case "eco" -> {
                if (a.length < 3) { Util.err(sender, "Use /eco <dar|tirar|definir> <jogador> <valor>"); return true; }
                OfflinePlayer t = findPlayer(a[1]);
                if (t == null) { Util.err(sender, "Jogador nao encontrado."); return true; }
                long v;
                try { v = Long.parseLong(a[2]); } catch (NumberFormatException ex) { Util.err(sender, "Valor invalido."); return true; }
                if (v < 0) { Util.err(sender, "Valor invalido."); return true; }
                switch (a[0].toLowerCase(Locale.ROOT)) {
                    case "dar" -> add(t.getUniqueId(), v);
                    case "tirar" -> set(t.getUniqueId(), get(t.getUniqueId()) - v);
                    case "definir" -> set(t.getUniqueId(), v);
                    default -> { Util.err(sender, "Use dar, tirar ou definir."); return true; }
                }
                Util.ok(sender, "Saldo de " + a[1] + ": &e" + format(get(t.getUniqueId())) + " coins");
            }
            default -> { return false; }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] a) {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        String n = cmd.getName().toLowerCase(Locale.ROOT);
        if (n.equals("eco")) {
            if (a.length == 1) return Util.match(List.of("dar", "tirar", "definir"), a[0]);
            if (a.length == 2) return Util.match(names, a[1]);
        } else if (a.length == 1) {
            return Util.match(names, a[0]);
        }
        return List.of();
    }
}
