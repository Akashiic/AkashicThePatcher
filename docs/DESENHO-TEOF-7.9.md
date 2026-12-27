# Desenho: achar e tirar o lag do TEOF 7.9

Feito em 27/12/2026 com o pacote TEOF 7.9 aberto em um servidor na nuvem: Java 21, 4 núcleos, 6 GB para o jogo e **sem placa de vídeo** (o processador desenha a tela). Por isso os números de FPS são baixos e só servem para comparar uma versão com a outra. Tempos de travada, contagens de mensagens e buscas repetidas valem para qualquer computador.

O que foi corrigido está na [beta.72-LagFinder](../versions/Akashic-ThePatcher-1.1.0-beta.72-LagFinder/README.md). Este documento diz como o lag foi procurado, o que foi achado, o que mudar nas configurações e como continuar procurando.

## Resumo

* **Abrir uma receita pouco depois de entrar no mundo parava o jogo de 5 a 28 segundos.** Agora são cerca de 0,6 segundo.
* **Uma máquina quebrada fechava o jogo** toda vez que o jogador voltava. Agora ela fica de fora da imagem e o log diz onde está.
* **Dentro do mundo, o jogo ficou de 15% a 20% mais rápido** nas rodadas iguais desta máquina de teste: parado em uma base, 11,6 → 13,8 quadros por segundo; girando, 11,0 → 12,8; ao voltar para o mundo, 10,4 → 12,0. São só duas rodadas de cada versão, e o resultado varia: em outras rodadas da beta.72, com outra memória ou outras configurações, o "parado" ficou entre 11,5 e 13,3. Trate como um ganho provável, não como um número garantido.
* **Blocos de mods são montados nas threads extras.** Em uma base com 11 mil deles, a linha principal gastava 18,5% do tempo com isso; agora, 4,3%.
* **Trocar o coletor de lixo do Java (G1 → ZGC)** deixa os primeiros segundos no mundo mais lisos e acaba com as pausas. É a mudança de configuração que mais vale testar no seu computador.
* **A primeira entrada depois de abrir o jogo continua sendo o momento mais pesado.** Não há um culpado único: dezenas de mods carregam ao mesmo tempo.

| Medida (duas rodadas de cada) | beta.71 | beta.72 |
| --- | --- | --- |
| Parado em uma base (quadros por segundo) | 12,4 e 10,7 | 14,0 e 13,6 |
| Girando a câmera | 10,9 e 11,1 | 12,0 e 13,5 |
| Voltando ao mundo, primeiros 10 s | 10,7 e 10,1 | 12,3 e 11,7 |
| Inventário aberto | 9,1 e 8,6 | 9,3 e 9,4 |
| Primeira entrada, primeiros segundos | 3,2 e 3,1 | 2,8 e 4,3 (sem ganho certo) |
| Receita aberta na hora ruim | 4,7 s e 12,9 s parado | 0,5 s e 0,7 s |

## Como o lag é procurado

São quatro perguntas, sempre nesta ordem. Pular uma delas foi o que fez versões antigas consertarem a coisa errada.

| Pergunta | Ferramenta | O que ela responde |
| --- | --- | --- |
| 1. **Quando** trava? | `/depurador entrada`, `/depurador 40` | o que o jogador fez (entrou no mundo, abriu uma tela, virou a câmera, andou para terra nova) e quanto custou |
| 2. **Quem** parou o jogo? | o mesmo relatório | método, mod, evento, bloco ou criatura; o que só a linha principal pode fazer; quem gera lixo de memória |
| 3. **Por quê?** | ler o código do mod | trabalho repetido, pergunta errada, espera por outra linha, trabalho jogado fora |
| 4. **Melhorou?** | a mesma cena, antes e depois, mais de uma vez | se não melhora na medida, não entra |

Cada correção do ThePatcher passa ainda por três travas: só muda a classe se ela tiver o formato conhecido; tem uma chave para desligar; e um teste compara o resultado com o do original no Java 8 e no 21.

### Como usar no seu computador

1. Dentro de um mundo, digite `/depurador entrada`. Saia e entre de novo no mundo ou no servidor. O relatório cobre os primeiros segundos.
2. Em uma base pesada, digite `/depurador 40` e jogue normalmente por 40 segundos: abra o inventário, vire a câmera rápido, olhe para o canto que pesa.
3. Se o lag aparece só de vez em quando, digite `/depurador vigiar`, jogue e termine com `/depurador parar`.
4. O jogo diz no chat onde salvou o relatório. A parte **"O QUE O JOGADOR FEZ E QUANTO CUSTOU"** responde às suas quatro queixas uma por uma; **"BLOCOS QUE SÓ A LINHA PRINCIPAL MONTA"** explica a travada ao olhar para um canto.

## O que foi achado e corrigido

Cada linha tem uma chave para desligar (veja o README da versão). "Contagem" quer dizer que o teste repetiu a mesma história com o código original e com o novo.

| Onde se sente | O que era | Antes → depois |
| --- | --- | --- |
| Abrir uma receita pouco depois de entrar (aqui, entre 12 e 22 s) | O NEI montava a tabela de reparos nas mesmas threads que procuram receitas. A receita esperava a fila inteira | jogo parado de **5 a 28 s → 0,5 s** |
| Entrar e o jogo fechar sozinho | Uma máquina sem os seus dados fechava o jogo ao ser desenhada, de novo a cada volta | o bloco fica de fora, o log diz qual é e onde está |
| Virar para um canto, terra nova | Os blocos da maioria dos mods só podiam ser montados pela linha principal | 184 desenhistas de blocos, de 30 mods, liberados para as threads extras; 201 recusados porque guardam dados que duas threads estragariam |
| Todo quadro | Um teste antigo do próprio ThePatcher perguntava 18 coisas por quadro ao driver de vídeo | 0 perguntas |
| Muitas criaturas na tela | O Wizardry seguia o olhar do jogador através dos blocos uma vez para **cada** criatura desenhada; o Mekanism, OreSpawn e Infernal Mobs faziam buscas parecidas | só com varinha na mão, ou uma vez por tick |
| Perto da borda do mapa carregado | O Dynamic Surroundings lia milhares de colunas de bioma por quadro porque faltava um "não" na pergunta | uma vez por segundo, ou quando algo muda |
| Servidor cheio | O Aether mandava o estado de cada jogador para **todos**, 6 vezes por tick. O custo cresce com o quadrado dos jogadores | 216.000 → 17.949 mensagens (contagem, 6 jogadores, 5 min) |
| Servidor, todo tick | O Aether olhava todas as criaturas atrás de uma chave de masmorra | 2.657.116 → 166.495 olhadas |
| Base com cabos | O IndustrialUpgrade procurava criaturas em volta de cada caminho de cabo, com o dano desligado | 10.031 → 0 buscas |
| Base com máquinas | O Matter Overdrive olhava todas as máquinas do mundo duas vezes por tick | uma vez |
| Baú aberto | O Ars Magica 2 criava um erro e o descartava a cada tick | cerca de 1 µs → 0,02 µs |
| Capacete com visão noturna | IC2 e IndustrialUpgrade mandavam o efeito 20 vezes por segundo | 9.343 → 1.989 mensagens |
| Jarros do Thaumic Exploration | Cada jarro ligado se mandava inteiro e refazia o terreno a cada tick | 120.000 → 8.035 mensagens |
| Um jogador | O Distant Horizons montava o terreno distante mesmo com o desenho dele desligado | não monta |

As correções do servidor só valem se o servidor também tiver o JAR.

## Configurações do pacote

Nenhuma foi mudada por mim: são arquivos do pacote, e a decisão é sua.

| Arquivo | Mudança | O que se sabe |
| --- | --- | --- |
| `config/hodgepodge.cfg` | `threadedWorldDataSaving=true` | em um jogador, o salvamento automático sai da linha do servidor. É o padrão do próprio mod; no pacote está desligado. Aqui o mundo salvou e reabriu bem. Ganho não medido. Se foi desligado por algum motivo, deixe como está |
| `config/dsurround/dsurround.cfg` | `Special Effect Range` de 16 para 10 | de 999 para 230 leituras de blocos por tick (cerca de 6% do tempo do jogo parado aqui, no máximo). Vapor, fogo e bolhas só aparecem até 10 blocos |
| `config/NEI/client.cfg` | `gridRenderingCacheMode=2` | a lista de itens ao lado do inventário custa de 7 a 10 ms por quadro aqui; com o cache, de 3 a 8 ms. Ganho pequeno; o brilho de itens encantados fica parado na lista. **Não use o modo 1**: piorou (8,9 → 7,1 quadros) |
| `journeymap.core.config` | `mapTopography=false`, `mapBiome=false` | o mapa deixa de ser desenhado três vezes. Tira dois tipos de mapa. Ganho não apareceu na medida |
| `options.txt` | testar `enableVsync:false` com `maxFps:60` | com VSync, um quadro atrasado pode esperar a volta seguinte do monitor. Só dá para ver em um monitor de verdade |

**Não mude:** desligar o `transformer_cache` do CoreTweaks parecia bom no papel. Medido, o jogo abriu cerca de 10 segundos mais devagar e a entrada no mundo piorou.

**Seu mod AkashicMixer:** ele lista os aparelhos de som a cada 2 segundos na linha principal. Se aparecer um engasgo de 2 em 2 segundos, teste `followDefaultDevice=false`. O conserto certo é levar essa pergunta para outra thread, no próprio mod.

**Ao montar o próximo pacote:** o `VillagerTradesLoader.cache` enviado está com a versão antiga e custa cerca de 5 segundos na primeira abertura. Envie o que o jogo regravou.

## Java

O pacote já roda em Java 21 do começo ao fim. As opções atuais estão corretas, com um porém: ele não diz quanta memória usar.

### Memória: 6 GB

O mundo aberto ocupa perto de 2,8 GB fixos.

| | 4 GB | 6 GB | 8 GB |
| --- | --- | --- | --- |
| Pausas somadas em 2 minutos de mundo | 1,4 s | 1,0 a 1,2 s | 1,1 s |
| Voltando ao mundo (quadros por segundo) | 10,7 | 12,3 e 11,7 | 10,8 |

Com 4 GB o jogo funciona, mas limpa a memória mais vezes (44 pausas contra 31 a 36). Com 8 GB não melhorou. **6 GB é a escolha sugerida** com o coletor atual. Foi só uma rodada com 4 GB e uma com 8 GB, então diferenças pequenas de quadros não querem dizer nada. O `/depurador` avisa quando há menos.

### ZGC: o teste que mais vale a pena

O Java 21 tem um segundo coletor de lixo, que trabalha ao lado do jogo em vez de pará-lo.

| beta.72 | G1 (atual), 4 rodadas | ZGC, 3 rodadas |
| --- | --- | --- |
| Pausas somadas em 2 minutos | 1.000 a 1.400 ms | **1 ms** |
| Maior pausa | 89 a 114 ms | menos de 0,1 ms |
| Primeiros segundos no mundo (quadros por segundo) | 2,5 a 4,3 | **4,6 a 5,4** |
| Os 15 segundos seguintes | 7,3 a 10,3 | **10,3 a 11,6** |
| Depois disso, parado | 11,6 a 14,0 | 12,7 a 13,2 (igual ou um pouco menor) |
| Tela de carregar o mundo, primeira vez | 9,6 a 10,0 s | 10,7 a 14,7 s (pior) |
| Tela de carregar, ao voltar | 6,4 a 7,1 s | 8,3 a 9,3 s (pior) |

Para testar, acrescente nos argumentos de Java do seu perfil:

```text
-XX:+UseZGC -XX:+ZGenerational
```

As rodadas do G1 usaram 4, 6, 6 e 8 GB; as do ZGC, 6, 6 e 8 GB. As opções do G1 que já estão lá podem ficar: com o ZGC elas não fazem nada. O ZGC gasta mais memória e mais processador ao fundo. Por isso a sugestão é testar em computadores com 16 GB de memória e 6 núcleos ou mais, e só pôr no pacote depois de alguns jogadores passarem uma semana sem problema. Em computador com 8 GB, fique no G1.

## O que foi investigado e não mudou

Ficou registrado para ninguém gastar tempo de novo com a mesma ideia:

| Ideia | Por que ficou como está |
| --- | --- |
| Ligar o cache de HUD do Angelica | testado aqui com e sem; não deu ganho, e ele é marcado pelos autores como "semi-estável" |
| CraftTweaker `antiStuck` | acelera a entrada em mundo de um jogador, mas o comando `/mt` deixa de funcionar direito |
| Trocar o filtro de textura | a suspeita não se confirmou no código |
| Servidor web e simulador do MTR em mundo de um jogador | existem, mas parados custam microssegundos |
| CoreTweaks `light_fix_stare` | estimado em 10 a 30 microssegundos por tick; não se sente |
| `-XX:MetaspaceSize=640m` | tiraria cerca de 0,16 s, só da tela de carregamento |
| `-XX:-UseCodeCacheFlushing` | só seria problema com os 512 MB cheios; o uso medido foi 267 MB |
| Dimensão do ChromatiCraft gerada ao abrir o jogo | ocupa memória, mas a correção pensada podia travar a entrada na dimensão. Precisa de outro desenho |
| Hodgepodge `preventEntityChunkLoading` | muda o que máquinas e criaturas enxergam na borda do mapa. Só com teste no seu servidor |
| Interface do inventário no primeiro quadro | 30 ms aqui; o peso está na receita e no painel do NEI, tratados acima |

## O que falta, e como dá para fazer

A nuvem não tem tudo. O que não deu para testar, e o caminho:

| Não testado aqui | Como dá para fazer |
| --- | --- |
| FPS com placa de vídeo de verdade, Windows, monitor com VSync | rodar `/depurador entrada` e `/depurador 40` no seu computador e mandar os dois relatórios |
| O servidor real, com jogadores | pôr a beta.72 no servidor de teste e comparar o tempo de tick antes e depois com a mesma gente |
| Som | a nuvem não tem placa de som; o AkashicMixer lista os aparelhos de som a cada 2 segundos na linha principal, e só o seu computador diz se isso pesa |
| Cabos do IC2 e do IndustrialUpgrade nas threads extras | é o maior ganho que ficou de fora: o desenho grava dados na máquina. Precisa reescrever o desenhista, não só liberar |
| CraftTweaker refaz todos os scripts em cada entrada no servidor | dá para pular quando os scripts são iguais; precisa do servidor real para provar que nenhuma receita se perde |

### Próximos passos, em ordem

1. Instalar a beta.72 e gravar os dois relatórios no computador que sente o lag.
2. Ler "O QUE O JOGADOR FEZ E QUANTO CUSTOU". O item com mais tempo perdido vira o próximo alvo.
3. Escrever o desenhista de cabos do IC2 para as threads extras, se "BLOCOS QUE SÓ A LINHA PRINCIPAL MONTA" apontar para eles.
4. Medir o CraftTweaker na entrada do servidor de teste.
