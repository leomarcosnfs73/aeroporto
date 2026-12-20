# LCS Aeroporto

Mod para **Minecraft 1.20.1 / Forge 47.x** com blocos para montar aeroportos (feito para usar junto do
Immersive Aircraft) e com **aeronaves próprias**: avião, helicóptero e drone de carga, com controles no estilo
do GTA V para PC. Tudo fica na aba **LCS Aeroporto** do menu criativo (é também o nome que o Jade mostra).

## Blocos

| Grupo | Blocos |
|---|---|
| Pista | Asfalto de Pista e Asfalto Desgastado (+ lajes) |
| Marcações brancas | Faixa Central, Faixa Lateral, Faixas de Cabeceira, Seta, Asfalto Pintado de Branco, Números 0–9, Letras L/R/C |
| Marcações amarelas | Linha de Taxiamento, Curva de Taxiamento, Linha de Espera, Asfalto Pintado de Amarelo |
| Desgastadas | Versão "Desgastada" de todas as faixas (tinta falhando, asfalto rachado) |
| Iluminação | Luzes de Borda (branca, azul, vermelha, verde, amarela), Luz de Aproximação Sequencial, Farol Rotativo, Luz de Obstáculo (as 16 cores dos corantes) |
| Sinalização | Placa de Taxiway (A–H, setas, PARE), Biruta, Cone |
| Estruturas | Portão de Hangar, Radar de Aeródromo, Bomba de Combustível (reservatório), Destilador de AVGAS, Destilador Acoplado |
| Hangar | Chapa Ondulada (cinza, branca, verde-oliva, enferrujada), Telhado de Chapa (+ escada e laje), Viga de Aço, Piso de Hangar (liso e com faixa amarela), Faixa Zebrada, Luminária de Hangar |
| Heliponto | Piso de Heliponto, Borda, Canto, Lateral e Centro do H, Farol de Heliponto (pisca branco, verde e amarelo); as luzes de perímetro são as Luzes de Borda verdes |

## Plantas (construções prontas)

Feitas na bancada; com a planta na mão, o contorno aparece no chão mirado (azul, com a entrada em amarelo).
Clicando no chão, a construção monta à sua frente com a entrada virada para você, e a planta é gasta (no criativo,
não). O piso substitui a camada do chão clicado e, onde o terreno é mais baixo, ganha fundação de concreto.
Precisa de espaço livre: grama, flores, neve e folhas saem sozinhas; qualquer outra coisa no caminho impede a
montagem (nada é mexido) e é marcada com partículas, com a posição no chat.

| Planta | Tamanho (L × F × A) | Para |
|---|---|---|
| Hangar (Avião) | 13 × 12 × 10, vão livre de 11, portão 9 × 5 | o avião (asa de ~7 blocos) |
| Hangar Pequeno | 9 × 9 × 8, vão livre de 7, portão 7 × 4 | helicóptero (rotor de 6) ou drone |
| Heliponto | 9 × 9, H 3 × 3 no centro | pouso de helicóptero |

Os hangares vêm com chapa, vigas nos cantos e a cada 4 blocos, telhado em duas águas, faixa zebrada na soleira,
faixa amarela no meio do piso e 4 luminárias. O portão é o Portão de Hangar normal (clique ou redstone abre).


## Aeronaves

| Aeronave | Lugares | Velocidade máx. | Tanque | Observação |
|---|---|---|---|---|
| Avião Monomotor | 2 (sentados) | ~120 km/h (~140 com o trem recolhido, mais em mergulho) | 36 000 | Precisa de pista: decola em ~25 blocos |
| Helicóptero | 2 (sentados) | ~75 km/h | 30 000 | Rotor leva ~8 s para pegar rotação e ~20 s para parar |
| Drone de Carga | 1 (sentado no deck) | ~40 km/h | 20 000 | Mais estável e econômico |

**Uso:** clique no chão com o item para colocar a aeronave virada para onde você olha. Clique nela para embarcar
(o primeiro a entrar é o piloto). A tecla de **agachar** desembarca (Shift por padrão), como em barcos e carrinhos. Ao embarcar a câmera vai para
a terceira pessoa, mais afastada que o normal para a cauda não tapar a visão (avião 9 blocos, helicóptero 8,
drone 5,5; F5 troca; em primeira pessoa a câmera inclina com a aeronave). Se você girar a câmera para olhar em volta e
soltar o mouse, depois de 2,5 s ela volta sozinha, suavemente, para trás da aeronave (mexer o mouse cancela).
O boneco fica parado no assento ou no deck: o corpo acompanha a aeronave, sem balançar as pernas nem a capa. O painel no canto mostra
velocidade, altitude, potência/rotor, combustível, estrutura, trem de pouso e aviso de **ESTOL**.

**Paraquedas (só no avião monomotor):** quem sai do avião com mais de 5 blocos de altura abre um paraquedas
vermelho e branco na hora (fecha sozinho ao tocar o chão ou cair na água, sem dano de queda). Durante a descida:
**W** plana mais rápido, **S** freia a queda, **A/D** desviam para os lados e o paraquedas vira para onde você olha.
Não dá para soltar no meio do caminho. **Punição:** o avião largado no ar sem ninguém dentro explode de forma
inevitável ao bater (chão, parede, água ou lava): sobra só sucata. Ele só pode explodir 3 s depois do pulo (se bater
antes, explode ao completar os 3 s), para não explodir junto com o salto. A explosão machuca quem estiver perto,
mas não quebra blocos. Se alguém embarcar de novo antes do impacto, o avião volta ao normal. Perto do chão (até 5
blocos) sair funciona como sempre, sem paraquedas e sem explosão.

**Ajuda de controles:** no canto inferior direito, ao embarcar, um painel mostra por 5 segundos cada tecla desenhada com o que
ela faz em palavras simples ("Mais rápido", "Subir ↑", "Virar ← →", "Sair da aeronave"), com textos próprios para o
avião e para helicóptero/drone. A tecla acende em amarelo enquanto está apertada; as do teclado numérico são azuis e
aparecem só com o número. Usa as teclas que o jogador configurou. Depois some sozinho para não poluir a tela (fica só
"H: ver controles" pequeno no canto); **H** deixa o painel fixo e outro H esconde (configurável). Ele encolhe
sozinho para caber ao lado da barra de itens.

**Controles padrão (inspirados no GTA V para PC; mudam em Opções → Controles → "Aeroporto: aeronaves"):**

| Tecla | Avião | Helicóptero / Drone |
|---|---|---|
| W / S | acelera / desacelera (S com potência zero no chão: freia e, parado, dá ré até ~7 km/h) | sobe / desce (soltando, fica pairando) |
| A / D | leme (no chão, vira a roda do nariz) | gira no próprio eixo |
| Numpad 5 / Numpad 8 | nariz para cima / para baixo | inclina para trás (freia) / para frente (anda) |
| Numpad 4 / Numpad 6 | rola para a esquerda / direita (a inclinação faz a curva) | inclina para os lados |
| G | recolhe / baixa o trem de pouso | — |
| C (segurar) | olhar para trás | olhar para trás |

**Olhar para trás (C):** enquanto segura, em terceira pessoa a câmera vai para a frente da aeronave virada para trás
(como no GTA); em primeira pessoa olha para trás de dentro da cabine. Soltou, volta ao normal. No modpack o C também é
usado pelo mod Butchery (prensar nariz de pillager/vindicator); as duas funcionam, mas dá para trocar em Controles.

W/S/A/D são as próprias teclas de andar do Minecraft. Dicas do GTA que valem aqui: no helicóptero, W + Numpad 8
anda para frente sem perder altura; no avião, solte os Numpads 4/6 e as asas voltam a nivelar sozinhas.

**Sons:** cada aeronave tem seu som gravado (arquivos enviados pelo dono do modpack): motor de Cessna 172 no avião
(com marcha lenta, mais alto e mais agudo com a potência), partida + rotor + desligamento no helicóptero (a partida toca quando
ele liga parado e passa para o rotor quando ele pega rotação, ~8 s; quando o piloto desce ou o combustível acaba,
o motor desliga e as pás perdem giro devagar, ~20 s, com o som do rotor parando) e hélices no drone. No avião soa o **alarme de estol** de Airbus junto com
o aviso ESTOL do painel (só quem está dentro ouve) — ver "Estol" abaixo. Ouve-se de longe: avião até
72 blocos, helicóptero 80, drone 36. Os loops saem de `tools/make_sound_loops.py` e ficam em
`assets/aeroporto/sounds/` (mono, para o som vir da direção certa).

**Estol (avião):** funciona pelo ângulo de ataque, como na vida real. Subir íngreme demais (ou com pouca potência)
vai gastando a velocidade; o avião começa a afundar com o nariz alto e, quando o nariz fica mais de ~18° acima da
trajetória (ou abaixo de ~45 km/h), a asa estola: o nariz cai sozinho, o profundor não levanta mais o nariz e uma asa
tende a cair. Para sair: **nariz abaixo do horizonte + potência** até passar de ~54 km/h. O aviso (painel + alarme)
começa ~1 s antes, com o nariz ~10° acima da trajetória ou abaixo de ~57 km/h. Com potência máxima o avião
sustenta uns 22° de subida. Pousando (trem baixado, até 10 blocos do chão) o aviso só soa abaixo de ~40 km/h, e a
aproximação normal (~60–70 km/h) não estola.

**Velocidade máxima (avião):** o velocímetro do painel tem faixas como num Cessna 172: branco até 150 km/h,
**amarelo** (cautela) até 180 km/h e **vermelho** acima da VNE ("never exceed", 180 km/h). Em voo reto com potência
máxima o avião chega a ~141 km/h; passar disso só mergulhando. Acima da VNE aparece **OVERSPEED!** piscando e toca o
alarme de overspeed (o "clacker" do 737), só para quem está dentro; desliga abaixo de 175 km/h.

**Luzes:** padrão de aviação nas três aeronaves, acesas enquanto o motor tem força. Navegação fixa (vermelha à
esquerda, verde à direita, branca atrás), anticolisão vermelha piscando em cima e embaixo, e strobe branco com flash
duplo nas pontas das asas do avião em voo. No drone: vermelha e verde nos motores da frente, brancas nos de trás.
Acesas brilham no escuro; apagadas ficam como lentes escuras.

**Pinturas (como no GTA):** cada aeronave nova sai com uma pintura sorteada (avião 8, helicóptero 8, drone 6), seja
colocada pelo item, pelo criativo ou por `/summon`. Ao colocar, a barra de ação mostra qual saiu. Desmontada, ela vira
um item que guarda a pintura (aparece no ícone e na dica do item) e volta igual ao ser colocada de novo.

| Aeronave | Pinturas |
|---|---|
| Avião | Clássico, Corrida, Esportivo, Militar, Noturno, Céu, Pôr do sol, Prata |
| Helicóptero | Resgate, Polícia, Imprensa, Executivo, Militar, Aeromédico, Guarda costeira, Prata |
| Drone | Grafite, Branco, Furtivo, Obra, Azul, Camuflado |

**Combustível (AVGAS):** as aeronaves do mod só voam com **Galão de AVGAS** (gasolina de aviação, 20 L). Clique
na aeronave com o galão na mão (Shift: coloca todos) ou estacione a até 6 blocos da Bomba de Combustível, que
abastece direto do reservatório dela; o galão vazio volta para você. Cada galão põe 12 000 no tanque: o avião em potência máxima gasta 1 por
tick, ou seja, 10 min por galão; tanque cheio = 3 galões no avião, 2,5 no helicóptero, 1,7 no drone. Carvão, lava
etc. não entram direto (aparece um aviso): vão para o Destilador. Sem combustível o motor apaga: o avião plana e
perde velocidade, o helicóptero desce. No criativo não gasta combustível.

### Destilador de AVGAS
Clique para abrir. À esquerda entra a matéria-prima: qualquer item que alimenta os aviões do Immersive Aircraft
(a regra dele: combustíveis de fornalha e o `fuelList`). Cada item é destilado para o tanque interno (60 L) e
rende **tempo de queima × 2,5 mL**; à direita, galões vazios em cima viram Galões de AVGAS embaixo (20 L cada).

| Item | AVGAS | Tempo |
|---|---|---|
| Carvão / carvão vegetal | 4 L (5 = 1 galão) | 10 s |
| Bloco de carvão | 40 L (2 galões) | 20 s |
| Balde de lava (o balde fica) | 50 L | 20 s |
| Vara de blaze | 6 L | 15 s |
| Pó de blaze | 3 L | 7,5 s |
| Tábua de madeira | 0,75 L | 2 s |

A fornalha acende, solta fumaça e borbulha enquanto destila. Funis: por cima entra a matéria-prima, pelos lados os
galões vazios, por baixo saem os galões cheios (e o balde vazio da lava). O comparador lê o tanque. Passe o mouse no
tanque da tela para ver os litros. O Galão de AVGAS também serve nos aviões do Immersive Aircraft e queima em
fornalha (devolvendo o galão).

**Dano:** batidas fortes em paredes, quedas e pouso de barriga (trem recolhido) danificam a estrutura. Lingote de
ferro na mão conserta 25% (botão direito). Golpes corpo a corpo de jogador desmontam a aeronave sem gastar a
estrutura (~8 socos no avião, 7 no helicóptero, 4 no drone; zera se parar de bater por 3 s) e ela cai como item no
chão. O item guarda pintura, estrutura e combustível (aparecem na descrição), e a aeronave volta no mesmo estado:
recolher e colocar de novo não conserta. Tiros, explosões e mobs causam dano de verdade em voo. No criativo, um golpe
some com ela. Destruída (estrutura a zero), ela explode em sucata (alguns lingotes de ferro).

**Estacionada (ninguém dentro):** só jogador causa dano. Zumbis, hordas, mobs, fogo, lava e explosões sem jogador
por trás não a atingem, e nenhuma batida ou queda a destrói: no máximo fica avariada com estrutura 1. Toda aeronave
destruída, desmontada ou removida fica registrada no `logs/latest.log` (`[Aeroporto] ... em X Y Z: motivo`).

## Servidor (multijogador)

Funciona em servidor dedicado; o mod precisa estar no servidor e em todos os jogadores. Tudo que é visual fica só
no cliente; o servidor manda em dano, combustível, pintura e portas. O voo é calculado no jogo de quem pilota (como
barcos) e o servidor confere. As aeronaves nunca contam como "veículo flutuando", então `allow-flight=false` não
expulsa o piloto. Servidor travando (geração de terreno) pode dar "puxões" no voo: pré-gere o mapa.

Teste local: `gradlew runServer` sobe um servidor em `run-server/` (crie `eula.txt` com `eula=true` e use
`online-mode=false`) e `gradlew runClient -Pmp` abre um jogo em `run-mp/` que já entra nele como "Piloto".

## Como usar

- **Marcações** apontam para onde você está olhando ao colocar: setas, números e curvas ficam de pé para quem vem de trás.
- **Luz de Aproximação Sequencial:** coloque em fila andando na direção da pista. Cada luz continua a fase da
  anterior (até 6 blocos atrás), e o flash "corre" pela fila. Mão vazia ajusta a fase (Shift volta).
- **Placa de Taxiway:** a frente vira para quem colocou. Mão vazia troca o símbolo (Shift volta).
- **Biruta:** aponta para onde o vento sopra. O vento é igual para todas as birutas do mundo, muda a cada
  5 minutos de jogo e fica mais forte com chuva (moderado) e tempestade (forte).

- **Portão de Hangar:** monte uma parede de painéis (todos no mesmo plano formam um só portão, até 2048
  painéis). Clique num painel (sem estar segurando painéis) ou dê sinal de redstone em qualquer um: as fileiras
  recolhem de baixo para cima, uma a cada 4 ticks, e a fileira do topo vira o rolo (continua sólida, dá para
  clicar nela para fechar). Sem redstone, o portão fecha descendo de cima para baixo. A faixa amarela e preta aparece sozinha na
  fileira de baixo.
- **Radar:** a antena gira acima do bloco (uma volta a cada 4 s). Deixe 1 bloco livre em cima e 1,5 para os lados.
  Só visual, sem custo no servidor.
- **Bomba de Combustível:** é um reservatório de **1000 L de AVGAS** (50 galões). Enche de dois jeitos: com um
  **Destilador Acoplado** encostado nela, ou pondo Galões de AVGAS no slot de cima da tela (são despejados e o
  galão vazio sai embaixo). Galão vazio no slot de cima sai cheio embaixo (20 L do tanque): é assim que se leva
  AVGAS no inventário para viagens longas. A cada meio segundo ela abastece, num raio de 6 blocos, as aeronaves do
  mod direto do tanque (3 L por vez, o avião enche em ~10 s) e as do Immersive Aircraft com galões de AVGAS nos
  slots de combustível. Mangueira de partículas azuis até a aeronave, visor aceso enquanto bombeia, barra do visor
  e comparador mostram o nível; na tela, o tanque mostra os litros. Funis: por cima e pelos lados entram galões,
  por baixo saem. Quebrada, a bomba guarda o AVGAS no item (aparece na descrição).
- **Destilador Acoplado:** o Destilador de AVGAS com uma bombinha e um cano atrás; destila no **dobro da
  velocidade** e manda o AVGAS direto para a bomba encostada (qualquer lado; ao colocar ao lado de uma bomba o cano
  já vira para ela). Alimente com o mesmo combustível do destilador (carvão, lava, blaze...), à mão ou por funil.

As animações (sequência, farol, luz de obstáculo) são texturas animadas: não usam ticks nem recalculam a luz do mundo.

**Acender e apagar:** Luzes de Borda, Luz de Obstáculo, Farol Rotativo, Farol de Heliponto e Luminária de Hangar
grudam onde forem colocadas (no chão ficam em pé, na lateral de um bloco deitam na parede, embaixo de um bloco
ficam penduradas de cabeça para baixo; a luminária de hangar nasce no teto e também vai no chão ou na parede);
saem acesas; clique com a mão vazia para apagar ou acender (som de alavanca). Apagadas não iluminam e a lente fica
escura. A Luz de Aproximação não apaga: o clique dela ajusta a fase da sequência.

## Compatibilidade

### Shaders (Oculus + Complementary / Euphoria Patches)
Ao abrir o jogo, o mod coloca seus blocos nas listas de "luz de mod" do `shaders/block.properties` de todo
shaderpack **extraído em pasta** no padrão Euphoria Patches (ex.: `ComplementaryUnbound_... + EuphoriaPatches_...`):

| ID do shader | Blocos |
|---|---|
| `21000` branca | Luz de Borda Branca, Luz de Aproximação, Farol Rotativo, Luminária de Hangar, Farol de Heliponto, Luzes de Obstáculo Branca, Cinza-Claro, Cinza e Preta |
| `21002` marrom | Luz de Obstáculo Marrom |
| `21004` vermelha | Luz de Borda Vermelha, Luz de Obstáculo, Placa PARE |
| `21006` laranja | Luz de Obstáculo Laranja |
| `21008` amarela | Luz de Borda Amarela, Luz de Obstáculo Amarela, Placas de posição e direção |
| `21010` verde-limão | Luz de Obstáculo Verde-Limão |
| `21012` verde | Luz de Borda Verde, Luz de Obstáculo Verde |
| `21014` ciano | Luz de Obstáculo Ciano |
| `21016` azul-claro | Luz de Obstáculo Azul-Claro |
| `21018` azul | Luz de Borda Azul, Luz de Obstáculo Azul |
| `21020` roxa | Luz de Obstáculo Roxa |
| `21022` magenta | Luz de Obstáculo Magenta |
| `21024` rosa | Luz de Obstáculo Rosa |

Com isso as luzes ganham luz colorida e brilho calculado pelos pixels claros da textura (o flash das luzes
animadas brilha, o quadro apagado não). A correção é idempotente e é refeita a cada abertura, então vale também
para as pastas novas que o Euphoria Patcher cria quando atualiza. A cópia original fica em
`block.properties.aeroporto-backup`. Shaderpacks em `.zip` (ex.: Photon) não são alterados.
Código: `compat/ShaderPackCompat.java`. As luzes que apagam entram só no estado aceso (`:lit=true`), então
apagadas não brilham no shader.

### Distant Horizons
Não precisa de nada. Nas LODs (o terreno distante), o DH trata como luminoso todo bloco cujo estado emite luz,
então as luzes acesas brilham ao longe e as apagadas não. A cor da luz na LOD vem do primeiro elemento do modelo,
que nas luzes é a lente. Como as luzes têm colisão, elas entram nas LODs mesmo com a opção padrão do modpack
`blocksToIgnore = "NON_COLLIDING"`.

### Physics Mod
Não precisa de nada: a física de quebra usa o modelo 3D do bloco, e os blocos do mod seguem a regra principal
de blocos (menu do Physics Mod → Blocks). Dá para criar regras próprias por bloco em Blocks → Customize.

## Receitas

| Item | Receita |
|---|---|
| 8 Asfalto de Pista | 8 cascalho em volta de 1 carvão/carvão vegetal |
| Asfalto/faixa desgastada | bloco + cascalho (sem forma) |
| 6 Lajes | 3 asfaltos em linha (ou cortador de pedras: 1 → 2) |
| 8 Asfalto Pintado (branco/amarelo) | 8 asfaltos em volta do corante |
| Faixas, números, letras | **cortador de pedras** a partir do Asfalto Pintado (branco ou amarelo, normal ou desgastado) |
| 2 Luzes de Borda | pepita de ferro + painel de vidro + pó de pedra luminosa + corante da cor |
| 2 Luzes de Aproximação | lingote de ferro + painel de vidro + pó de pedra luminosa + redstone + corante branco |
| Farol Rotativo | lâmpada de redstone + vidro + lingote de ferro + corantes verde e branco |
| 2 Luzes de Obstáculo | pepita de ferro + painel de vidro + pó de pedra luminosa + redstone + corante (vermelho ou a cor desejada) |
| Trocar a cor | qualquer Luz de Obstáculo + corante da nova cor |
| Placa de Taxiway | qualquer placa + corantes preto e amarelo + pepita de ferro |
| Biruta | 3 barras de ferro na coluna esquerda + lã laranja e lã branca |
| 4 Cones | terracota laranja em "V" invertido com corante branco no meio |
| 8 Portões de Hangar | 6 lingotes de ferro (2 linhas de 3) |
| Radar | ferro em volta, bússola no topo central, redstone no centro |
| Bomba de Combustível | ferro nas laterais, painel de vidro em cima, funil no meio, balde embaixo |
| 8 Chapas Onduladas Cinza | `INI / INI`: lingotes de ferro com pepitas no meio |
| 8 Chapas de outra cor | 8 chapas cinza em volta do corante (branco, verde = oliva, marrom = enferrujada) |
| 8 Telhados de Chapa | 3 pepitas de ferro em cima de 3 lingotes |
| 4 Escadas / 6 Lajes de Telhado | como as de pedra (ou cortador de pedras) |
| 6 Vigas de Aço | 7 lingotes de ferro em "H" |
| 8 Pisos de Hangar | 8 pedras lisas em volta do corante cinza (+ amarelo: 8 com faixa) |
| 4 Faixas Zebradas | concreto amarelo e preto em xadrez 2 × 2 |
| 2 Luminárias de Hangar | corrente em cima, lingote + pedra luminosa + lingote embaixo |
| 8 Pisos de Heliponto | 8 concretos cinza em volta do corante verde (+ branco: 8 bordas) |
| Canto e partes do H | **cortador de pedras** a partir da Borda de Heliponto |
| Farol de Heliponto | lâmpada de redstone + vidro + lingote de ferro + corantes branco, verde e amarelo |
| Planta de Hangar (Avião) | `IDI / BPB / ILI`: blocos de ferro, Portão de Hangar, corante azul, papel, pedra luminosa |
| Planta de Hangar Pequeno | igual, com lingotes de ferro no lugar dos blocos |
| Planta de Heliponto | `GCG / BPB / GCG`: Luz de Borda verde, concreto verde, corante azul, papel |
| 2 Galões Vazios | `II_ / IRI / III`: lingotes de ferro com corante vermelho no meio |
| Destilador de AVGAS | `CGC / CBC / IFI`: lingotes de cobre, vidro, balde, lingotes de ferro, alto-forno embaixo |
| Destilador Acoplado | `C_C / CDC / IHI`: cobre, Destilador de AVGAS no meio, ferro e funil embaixo |
| Motor de Aeronave | `IPI / RFR / IPI`: ferro, pistão, redstone, fornalha no centro |
| Hélice | 4 tábuas em cruz com 1 lingote de ferro no meio |
| Avião Monomotor | `WGW / IEI / WPW`: lã branca, vidro, ferro, motor no centro, hélice embaixo |
| Helicóptero | `PPP / GEI / B B`: 3 hélices em cima, vidro + motor + ferro, barras de ferro como esquis |
| Drone de Carga | `P P / IEI / P P`: 4 hélices nos cantos, ferro e motor no meio |

## Desenvolvimento

Texturas, modelos, blockstates, loot tables, tags, receitas e traduções são **gerados** por
`tools/gen_assets.py` (requer Pillow). Depois de mexer nele:

```powershell
python tools/gen_assets.py
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=$env:USERPROFILE\.gradle\uds"
.\gradlew.bat build
```

O jar sai em `build/libs/aeroporto-1.0.0.jar`; copie para a pasta `mods` da instância.
Os nomes dos blocos no gerador precisam bater com os registros em `Aeroporto.java`.

```
src/main/java/com/aeroporto/
├── Aeroporto.java               registro de todos os blocos, itens, entidades e aba criativa
├── aircraft/
│   ├── AircraftEntity.java      base: assentos, combustível, dano, sincronia piloto → servidor
│   ├── PlaneEntity.java         física do avião (potência, sustentação, estol, rolagem faz curva)
│   ├── RotorcraftEntity.java    física de helicóptero/drone (pairar, inclinar para andar)
│   ├── HelicopterEntity.java, DroneEntity.java   números de cada um
│   └── AircraftItem.java        item que coloca a aeronave
├── network/AeroNetwork.java     pacote de controle (rolagem, potência, trem)
├── client/AircraftClient.java   teclas, painel, câmera; AircraftRenderer (modelos models/aircraft/*.json); AircraftSound
└── block/
    ├── MarkingBlock.java        asfalto pintado com direção
    ├── LampBlock.java           blocos pequenos sem rotação (luzes, farol, cone)
    ├── ApproachLightBlock.java  luz sequencial (direção + fase 0–7)
    ├── TaxiSignBlock.java       placa (direção + símbolo 0–13)
    ├── WindsockBlock.java       biruta (direção do vento + força 0–2)
    ├── HangarDoorBlock.java     painel do portão (eixo, aberto, topo, base, energizado)
    ├── RadarBlock.java          radar (a antena é desenhada por client/RadarRenderer)
    ├── FuelPumpBlock.java       bomba (direção, bombeando, nível 0–4)
    └── entity/                  RadarBlockEntity, FuelPumpBlockEntity (inventário e abastecimento)
door/HangarDoorScheduler.java    animação fileira por fileira do portão
compat/ImmersiveAircraftCompat   ponte por reflexão com o Immersive Aircraft (slots "boiler")
compat/ShaderPackCompat          luzes nos shaderpacks Euphoria
test/AeroportoGameTests          testes automáticos (portão, bomba, queda/pouso das 3 aeronaves, abastecimento, desmontar)
```

### Testes automáticos

```powershell
.\gradlew.bat runGameTestServer
```

Sobe um servidor de teste, monta os blocos num mundo vazio e confere o portão (por clique e por redstone), a bomba,
a queda e o pouso sem piloto de cada aeronave, o abastecimento pela bomba (com o balde de lava voltando vazio)
e o jogador desmontando o avião em poucos golpes, o Destilador (balde de lava → 2 galões) e a aeronave recusando
carvão, além das três plantas (montagem bloco a bloco, portão do hangar
abrindo e recusa quando há algo no caminho). O voo pilotado roda no cliente do piloto e não entra nos testes.
No jogo normal os testes ficam desligados. O abastecimento das aeronaves não entra nos testes, porque o
Immersive Aircraft não roda no ambiente de desenvolvimento.

### Como funciona o voo
A física roda no cliente de quem pilota (igual aos barcos do vanilla), então a aeronave responde sem atraso
mesmo em servidor. A posição vai pelo pacote padrão de veículo; rolagem, potência e trem vão por
`AeroNetwork.Control`. Sem piloto, quem simula é o servidor (a aeronave cai e freia sozinha). O servidor
cuida do combustível e do dano de batida.
