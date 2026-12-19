package com.servidor.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Boas-vindas ao logar + bot de ajuda que ensina os comandos (/ajuda, dicas periodicas). */
public final class BotManager implements Listener, CommandExecutor, TabCompleter {
    private final CorePlugin plugin;
    private final Map<String, String[]> topics = new LinkedHashMap<>();
    private final List<String> tips = new ArrayList<>();
    private int tipIndex = 0;

    public BotManager(CorePlugin plugin) {
        this.plugin = plugin;

        topics.put("teleporte", new String[]{
                "Para ir ate um amigo use /tpa NOME. Ele recebe botoes para aceitar ou negar.",
                "O pedido expira em 30 segundos. Depois de aceito, ha uma contagem de 5s na tela.",
                "Se voce levar dano durante a contagem, o teleporte e cancelado.",
                "Outros: /tpahere NOME, /tpaccept, /tpdeny, /tpacancel, /tptoggle e /back."});
        topics.put("homes", new String[]{
                "Marque sua casa com /sethome NOME e volte com /home NOME.",
                "Veja suas casas com /homes e apague com /delhome NOME.",
                "O /spawn leva ao spawn e o /rtp teleporta para um lugar aleatorio."});
        topics.put("clan", new String[]{
                "Digite /clan para abrir o menu: la voce cria e gerencia o seu cla.",
                "Convide amigos pelo menu ou com /clan convidar NOME.",
                "Chat privado do cla: /cc MENSAGEM. Casa do cla: /clan home.",
                "Veja o ranking com /clan top e a lista com /clan lista."});
        topics.put("loja", new String[]{
                "Abra a loja com /loja. La voce vende itens do inventario por coins.",
                "Atalhos: /vender abre a janela de venda e /vender mao vende o item da mao.",
                "Veja seu saldo com /coins e envie coins com /pagar NOME VALOR."});
        topics.put("trocar", new String[]{
                "Use /trocar NOME para trocar itens com outro jogador.",
                "Os dois escolhem itens do inventario e clicam em Confirmar.",
                "Quando ambos confirmam, a troca acontece apos 3 segundos."});
        topics.put("encantamento", new String[]{
                "O encantamento 3x3 so e vendido na /loja (aba Comprar).",
                "Arraste o livro sobre uma picareta no inventario para aplicar.",
                "Com ele, a picareta quebra 3x3 blocos. Agache para quebrar so 1 bloco."});
        topics.put("cabecas", new String[]{
                "Quando voce mata um jogador, a cabeca dele cai no chao.",
                "Venda cabecas na /loja (Vender). Quanto mais kills a vitima tinha, mais ela vale."});
        topics.put("end", new String[]{
                "O The End tem uma barreira que vai crescendo. Veja o status com /barreira.",
                "Depois de 1 semana a ilha principal libera e a area cresce todo dia.",
                "Depois de 2 meses o The End inteiro fica sem barreira."});
        topics.put("enderchest", new String[]{
                "Use /enderchest (ou /ec) para abrir seu bau do fim de qualquer lugar."});
        topics.put("cargos", new String[]{
                "Seu cargo aparece ao lado do seu nome no chat, na lista de jogadores e acima da cabeca.",
                "O cargo e dado pela administracao do servidor."});

        tips.add("Dica: use /clan para criar o seu cla e jogar em equipe!");
        tips.add("Dica: vender itens na /loja rende coins. Use /vender mao para vender o item da mao.");
        tips.add("Dica: nao se esqueca de marcar sua casa com /sethome NOME.");
        tips.add("Dica: troque itens com seguranca usando /trocar NOME.");
        tips.add("Dica: o encantamento 3x3 da picareta so e vendido na /loja.");
        tips.add("Dica: cabecas de jogadores que voce mata valem coins na /loja!");
        tips.add("Dica: veja o andamento da barreira do The End com /barreira.");
        tips.add("Dica: digite /ajuda para falar comigo e aprender os comandos.");

        long minutes = Math.max(1, plugin.getConfig().getLong("bot.dicas-a-cada-minutos", 10));
        Bukkit.getScheduler().runTaskTimer(plugin, this::broadcastTip, minutes * 1200L, minutes * 1200L);
    }

    private String botName() { return plugin.getConfig().getString("bot.nome", "&6&lAjudante"); }

    private Component botPrefix() { return Util.color(botName() + " &8» &f"); }

    /** Transforma palavras que comecam com / em texto clicavel (sugere o comando no chat). */
    private Component clickable(String line) {
        Component out = Component.empty();
        String[] words = line.split(" ");
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            String clean = w.replaceAll("[.,;:!?]+$", "");
            String tail = w.substring(clean.length());
            if (clean.startsWith("/") && clean.length() > 1) {
                out = out.append(Component.text(clean, NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.suggestCommand(clean))
                        .hoverEvent(HoverEvent.showText(Component.text("Clique para usar", NamedTextColor.GRAY))));
                out = out.append(Component.text(tail, NamedTextColor.WHITE));
            } else {
                out = out.append(Component.text(w, NamedTextColor.WHITE));
            }
            if (i < words.length - 1) out = out.append(Component.text(" "));
        }
        return out;
    }

    private void say(Player p, String line) {
        p.sendMessage(Component.empty().append(botPrefix()).append(clickable(line)));
    }

    // ---------------- Boas-vindas ----------------

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        boolean first = !p.hasPlayedBefore();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            p.showTitle(Title.title(
                    Util.color(plugin.getConfig().getString("bot.boas-vindas-titulo", "&bBem-vindo!")),
                    Util.color("&f" + p.getName()),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2500), Duration.ofMillis(500))));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);

            p.sendMessage(Component.empty());
            p.sendMessage(Util.color("&8&m        &r &b&lBEM-VINDO(A) &8&m        "));
            p.sendMessage(Util.color("&7Ola, &f" + p.getName() + "&7! Que bom ter voce aqui."));
            p.sendMessage(Util.color("&7Jogadores online: &a" + Bukkit.getOnlinePlayers().size()));
            p.sendMessage(Component.empty());

            say(p, "Oi! Eu sou o bot de ajuda do servidor.");
            if (first) {
                tutorial(p);
            } else {
                say(p, "Digite /ajuda se quiser rever os comandos.");
            }
        }, 20L);
    }

    private void tutorial(Player p) {
        String[] steps = {
                "Vou te mostrar o basico! Para ir ate um amigo: /tpa NOME.",
                "Marque sua casa com /sethome e volte com /home.",
                "Crie ou entre em um cla com /clan.",
                "Venda itens por coins na /loja e veja seu saldo em /coins.",
                "Troque itens com seguranca usando /trocar NOME.",
                "Para ver tudo, use /ajuda a qualquer momento. Boa jogatina!"
        };
        for (int i = 0; i < steps.length; i++) {
            String line = steps[i];
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) {
                    say(p, line);
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.6f, 1.4f);
                }
            }, 80L * (i + 1));
        }
    }

    private void broadcastTip() {
        if (tips.isEmpty() || Bukkit.getOnlinePlayers().isEmpty()) return;
        String tip = tips.get(tipIndex % tips.size());
        tipIndex++;
        for (Player p : Bukkit.getOnlinePlayers()) say(p, tip);
    }

    // ---------------- /ajuda ----------------

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
        if (!(sender instanceof Player p)) {
            Util.err(sender, "Apenas jogadores podem usar este comando.");
            return true;
        }
        if (a.length == 0) {
            say(p, "Sobre o que voce quer aprender? Clique em um topico:");
            Component list = Component.empty();
            for (String t : topics.keySet()) {
                list = list.append(Component.text("[" + t + "] ", NamedTextColor.GREEN)
                        .clickEvent(ClickEvent.runCommand("/ajuda " + t))
                        .hoverEvent(HoverEvent.showText(Component.text("Clique para ver", NamedTextColor.GRAY))));
            }
            p.sendMessage(list);
            return true;
        }
        String key = a[0].toLowerCase(Locale.ROOT);
        String[] lines = topics.get(key);
        if (lines == null) {
            say(p, "Nao conheco esse topico. Use /ajuda para ver a lista.");
            return true;
        }
        say(p, "Topico: " + key);
        for (String l : lines) p.sendMessage(Component.text("  ").append(clickable(l)));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 1) return Util.match(new ArrayList<>(topics.keySet()), a[0]);
        return List.of();
    }
}
