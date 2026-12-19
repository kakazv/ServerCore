# ServidorCore (Paper 26.3 / Java 25)

## O que tem
- **Teleportes (estilo EssentialsX)**: /tpa /tpahere /tpaccept /tpdeny /tpacancel /tptoggle /back /home /sethome /delhome /homes /spawn /setspawn /rtp + admin (/tp /tphere /tppos /tpall)
  - Pedido aparece no chat com botões **[✔ ACEITAR]** / **[✖ NEGAR]**, expira em 30s
  - **Contagem de 5s na tela para TODOS (inclusive OP)**; cancela se levar dano
- **Cargos** ao lado do nome (chat, TAB, cabeça): /cargo
- **Clã**: /clan abre o menu de criação/manutenção; /cc chat do clã
- **/trocar NOME**: janela de troca, confirmar/recusar, 3s após os dois confirmarem
- **/enderchest** (/ec)
- **Economia (coins)**: /coins, /pagar NOME VALOR, /eco dar|tirar|definir (admin)
- **Loja**: /loja (Vender / Comprar), /vender (janela de venda), /vender mao
  - Preços de venda em `config.yml` → `loja.precos`
  - Cabeças de jogadores também são vendidas na janela de venda
- **Encantamento 3x3**: livro vendido só na /loja (`loja.encantamento-3x3.preco`). Arraste o livro sobre a picareta no inventário. Agachar = quebra 1 bloco.
- **Cabeças**: quem mata outro jogador faz a cabeça dele cair. Valor = `valor-base + por-kill × kills da vítima`. Anti-farm: mesma vítima em 10 min não dropa.
- **Barreira do The End** (/barreira): fechado nos 7 primeiros dias; no dia 7 libera a ilha principal (raio 200); o raio cresce todo dia; no dia 60 a barreira some. Admin: `/barreira dia <n>` e `/barreira reiniciar`.
- **Scoreboard**: Player, Cargo, Dinheiro, Ktd (kills/mortes e K/D), Tempo jogado
- **Boas-vindas + bot de ajuda**: mensagem ao logar, tutorial para jogador novo, dicas a cada 10 min e /ajuda [topico]

## Como compilar (sem instalar nada)
1. Crie um repositório no GitHub e envie esta pasta inteira (inclui `.github/workflows/build.yml`).
2. Aba **Actions** > "Compilar plugin" > espere terminar > baixe o artefato **ServidorCore** (o .jar).

## No PC
JDK 25 + Maven: `mvn package` → jar em `target/`.

## Instalação
Coloque o .jar em `plugins/` do Paper 26.3 (Java 25) e reinicie. Se já tinha um `config.yml` antigo, o plugin completa com as chaves novas sozinho.

## Permissões úteis
core.admin (tp/setspawn/eco/barreira admin), core.cargo.admin (/cargo), core.homes.<n>, core.teleport.bypass-warmup (pular contagem; ninguém tem por padrão), core.enderchest.others
