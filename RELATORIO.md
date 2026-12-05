# Relatório do grupo: Compras Coletivas de Supermercado

**Grupo:** _(nome do grupo)_
**Integrantes (8):** _(nome, matrícula, @usuário no Git)_

> Este relatório é o seu roteiro para a defesa oral. Preencha com **fatos verificáveis** (hashes de commit, nomes de testes). Ele não substitui o domínio individual do código.

## 1. Visão geral da arquitetura

_Em até 10 linhas: antes (o legado) e depois (suas classes e responsabilidades). Um diagrama simples é bem-vindo._

**Antes (legado):** quase todo o sistema estava no `SistemaCompras.fecharRodada()`, um método de ~90 linhas que agrupava as listas, cotava, escolhia o vencedor, comprava, pedia o frete, dividia a conta e salvava os pedidos. `Pedido` e `ResultadoRodada` eram só dados, com setters e campos públicos, e o `PedidoRepositorioJdbc` montava SQL por concatenação. Diagrama inicial: `docs/class-v0.svg`.

**Estado atual (separação do `fecharRodada`):** o método virou uma sequência de chamadas a `agruparLote`, `cotarMercados`, `comprarComFailOver` e `fracionarESalvar`, sem mudar o comportamento na extração original. Detalhes em `docs/extracoes-de-metodo.md`. As extrações `comprarNoVencedor` e `pedirFrete` foram depois absorvidas pelo TDD das RN-05 e RN-08 (ver seção 3).

**Depois (visão geral):** _(a completar pelas demais duplas)_

**Nossa parte (RN-03 a RN-06 e RN-08 — cotação e compra):** o `cotarMercados` deixou de devolver "o melhor mercado" e passou a devolver **todas** as cotações válidas, ordenadas, num `record Cotacao` (mercado, preços, frete, total). A validação de cada mercado saiu para `cotarMercado(m, lote)`, que devolve `Optional<Cotacao>` e desqualifica com log de uma linha quem não cumpre a RN-04. O total passou a ser `BigDecimal` arredondado linha a linha com `HALF_EVEN`, com o frete incluído, e o desempate passou a ser pelo menor `nome()`. A compra virou `comprarComFailOver`, que percorre a fila da mais barata para a mais cara até uma aceitar. O lote e os preços são entregues aos mercados como mapas imutáveis.

**Nossa parte (RN-07/RN-09):** a divisão da conta saiu do `SistemaCompras` e virou cálculo puro em três classes: `DivisaoProporcional` (maior resto, com desempate pelo menor identificador), `Dinheiro` (`BigDecimal` ↔ centavos, escala 2, `HALF_EVEN`) e `Fracionador` (valores por SKU, subtotais, frete proporcional e `totalLote`). O `fecharRodada()` ficou só com a orquestração: `Fracionador.calcular(...)` devolve um `Fracionamento`, e o `SistemaCompras` monta e salva um `Pedido` por comprador, em ordem alfabética.

## 2. Code smells e refatorações

| # | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|
| 1 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: agrupamento das listas | Extrair Método → `agruparLote()` | `legadoSomaAsQuantidadesDeTodasAsListasNoLote`, `legadoEntregaOMesmoLoteMutavelParaCotacaoECompra` | `35b71c9` |
| 2 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: cotação e escolha do vencedor | Extrair Método → `cotarMercados()`, devolvendo o record privado `Cotacao` | `legadoEscolheOMenorTotalDosItensIgnorandoOFrete`, `legadoEmEmpateVenceOPrimeiroDaLista`, `legadoCotaCadaMercadoUmaUnicaVez`, `legadoChamaNomeDoMercadoQueFalhaNaCotacao`, `legadoMercadoQueAlteraOsPrecosNaCompraMudaOValorDoPedido` | `52cc45d` |
| 3 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: compra no vencedor | Extrair Método → `comprarNoVencedor()` | `legadoNaoFazFailOverEAceitaCompraQueFalhouComProtocoloNulo`, `legadoChamaOsMercadosEORepositorioNestaOrdem` | `97ce31d` |
| 4 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: pedido do frete | Extrair Método → `pedirFrete()` | `legadoFalhaNoFreteAconteceDepoisDaCompra`, `legadoChamaOsMercadosEORepositorioNestaOrdem` | `f4b7846` |
| 5 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: divisão e salvamento dos pedidos | Extrair Método → `fracionarESalvar()` | `legadoCalculaOsValoresEmDoubleEDivideOFreteEmPartesIguais`, `legadoSalvaCadaPedidoAntesDeMontarProximo`, `legadoCompraDeNovoSeOSalvamentoFalhou` | `47b0999` |
| 6 | Obsessão por primitivos (*Primitive Obsession*) | `SistemaCompras.receberLista()`: parâmetro do método |  Substituir Tipo Código por Classes → `Comprador()`, `Sku()`, `Quantidade()` | `compradorAceitaIdentificadorValido`, `compradorRejeitaIdentificadorComInicialMaiúscula`, `compradorRejeitaIdentificadorComMenosDeTresCaracteres`, `compradorRejeitaIdentificadorComMaisDeTrintaCaracteres`, `compradorRejeitaIdentificadorComEspacos`, `compradorRejeitaIdentificadorComMaiúsculasNoMeio`, `compradorRejeitaIdentificadorNulo`, `skuAceitaValorValido`, `quantidadeAceitaValorUm`, `quantidadeAceitaValor999` | `4650613`, `466b43a`, `3ce7bfa`, `c7e0277`, `55d969d`, `6f1408b`, `1d97e0f`, `09e20b9`, `d053187`, ` 5cf365b`, `5cf365b`,  `e9c61ae` |
| 7 | Obsessão por primitivos (*Primitive Obsession*) | `SistemaCompras.fracionarESalvar()`: dinheiro em `double` e arredondamento com `Math.round` | Substituir Tipo Código por Classes → `Dinheiro` (`BigDecimal` ↔ centavos, escala 2, `HALF_EVEN`) | `DinheiroTest`, `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `naoPerdeCentavosNosArredondamentos` | `a9fc4c6`, `35605bc`, `156bb56`, `e02db5f` |
| 8 | Método longo (*Long Method*) | `SistemaCompras.fracionarESalvar()`: cálculo de valores, rateio do frete e montagem dos pedidos no mesmo laço | Extrair Classe → `Fracionador` (valores, subtotais, frete e `totalLote`) e `DivisaoProporcional` (maior resto) | `DivisaoProporcionalTest`, `FracionadorTest`, `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `naoPerdeCentavosNosArredondamentos`, `devolveOsPedidosEmOrdemDeComprador` | `79a7b17`, `c3202cf`, `a9fc4c6`, `35605bc`, `adceadc`, `846c435`, `e02db5f` |
| 9 | Obsessão por primitivos (*Primitive Obsession*) e variáveis temporárias correlatas | `SistemaCompras.cotarMercados()`: mercado, preços e total viajavam em três variáveis soltas, e o método devolvia só o "melhor" | Introduzir Objeto de Parâmetro → `record Cotacao`; `cotarMercados` passa a devolver a lista ordenada | `legadoEscolheOMenorTotalDosItensIgnorandoOFrete`, `legadoEmEmpateVenceOPrimeiroDaLista`, `legadoCotaCadaMercadoUmaUnicaVez` | `e3fc835`, `2eebe8e` |
| 10 | Método longo e aninhamento excessivo | `SistemaCompras.cotarMercados()`: laço de SKUs dentro do `try` dentro do laço de mercados | Extrair Método (*Extract Function*) → `totalDosItens(precos, lote)`, `static` e puro | suíte verde antes e depois, inclusive os três testes de ordem de eventos | `b1d1ab3` |
| 11 | Nome que mente | `SistemaCompras.fecharRodada()`: variável `melhorPrecos` — depois do fail-over da RN-08, a cotação que compra pode não ser a mais barata | Renomear Variável (*Rename Variable*) → `precosDoVencedor` | nenhum teste alterado | `b13fadb` |
| 12 | Campos públicos e exposição de estruturas internas | `SistemaCompras`: `mercados`, `repo` e `listas` públicos e mutáveis | Encapsular Campo (*Encapsulate Field*) → `private final` nos três | nenhum teste alterado; nenhum código fora da classe os acessava | `143af38` |
| 13 | Método longo, aninhamento excessivo e variável de controle como sinalizador | `SistemaCompras.cotarMercados()`: quatro níveis de aninhamento depois das validações da RN-04 | Extrair Método → `cotarMercado(m, lote)` devolvendo `Optional<Cotacao>`; o laço virou `cotarMercado(m, lote).ifPresent(cotacoes::add)` | `CotacaoMercadoTest` inteira e os três testes de ordem de eventos | `dfdc109` |
| 14 | `null` como sinal | `cotarMercados()`: cotação ausente sinalizada por `continue` sobre variáveis `null` acumuladas fora do `try` | Substituir Código de Erro por Tipo Opcional → `Optional<Cotacao>` | mesmos testes acima | `dfdc109` |
| 15 | Código duplicado (*DRY*) | cinco montagens idênticas da mensagem de desqualificação no log | Extrair Método → `registrarDesqualificacao(nome, motivo)` e os predicados `nomeValido`, `freteValido`, `temPrecoValidoParaTodoOLote` | `rn04_deveRegistrarDesqualificacaoEmLogDeUmaUnicaLinhaViaJavaUtilLogging` | `dfdc109` |
| 16 | Laço manual onde existe operação de biblioteca | `agruparLote()`: `if (containsKey) put(get + x) else put(x)` | Substituir Laço por Operação de Coleção → `lote.merge(sku, qtd, Integer::sum)` | `legadoSomaAsQuantidadesDeTodasAsListasNoLote` | `dfdc109` |

Rede de segurança das refatorações acima: dublês em `1d692d6`, testes de caracterização em `9f146fa` (`CaracterizacaoReceberListaTest`) e `623d14e` (`CaracterizacaoFecharRodadaTest`). Os demais *smells* do legado foram mantidos de propósito nessas extrações e estão listados, por método, em `docs/extracoes-de-metodo.md`.

Comentários que mentiam (`// frete a gente soma depois`, `// sort estável: em empate vence quem veio antes`) foram removidos nos commits `fix:` que os invalidaram (`bef6a2a`, `be1c1fd`), nunca num `refactor:`.

Os testes de caracterização que afirmavam os defeitos corrigidos foram atualizados de propósito em `156bb56`: `legadoCalculaOsValoresEmDoubleEDivideOFreteEmPartesIguais` virou `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `legadoPerdeCentavosNosArredondamentos` virou `naoPerdeCentavosNosArredondamentos` e `legadoDevolveOsPedidosNaOrdemDeChegada` virou `devolveOsPedidosEmOrdemDeComprador`. Os demais continuam protegendo o legado.

## 3. TDD: regra por regra

| Regra | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|
| RN-01 | Todos os métodos da `IdentificadorCompradorTest` | `4650613`, `3ce7bfa` | `466b43a`, `c7e0277` | — |
| RN-02 | `skuAceitaValorValido`, `skuRejeitaValorComMenosDeTresLetras`; `quantidadeAceitaValorValido`, `quantidadeRejeitaValorNegativo`; `listaRejeitaMapaNulo`, `listaRejeitaMapaVazio`, `listaRejeitaMapaComMaisDeVinteItens`, `listaRejeitaChaveNula`, `listaRejeitaValorNulo`, `listaRejeitaSkuInvalido` e `listaRejeitaQuantidadeInvalida` em `ListaComprasTest` | `5cf365b`, `04f29d6`, `dd0a424`, `9cc9032`, `ad48451`, `d651c0e`, `09fbb26`, `93e7ca7`, `0090634`, `8a4ec44`, `f36215d` | `273bf90`, `2ca115e`, `4dfb600`, `691f94d`, `aec7cbd`, `81007be`, `3fd78e3`, `4d85b2d`, `aabd18f`, `902f1fe`, `d867461` | `83cb414`, `b956ac7` |
| RN-03 | `rn03_deveEntregarLoteAgregadoComoMapaImutavelAoMercado` (`CotacaoMercadoTest`) | `c4ce220`, `253df19` | `eae7747` | `dfdc109` |
| RN-04 | `CotacaoMercadoTest`: `rn04_deveDesqualificarMercadoQuandoFaltarSkuDoLote`, `rn04_devePropagarErrorLancadoPeloMercado`, `rn04_devePropagarErrorLancadoNoCalculoDeFrete`, `rn04_deveDesqualificarMercadoComPrecoMenorQueUmCentavo`, `rn04_deveDesqualificarMercadoComFreteNuloNegativoOuComFalha`, `rn04_deveDesqualificarMercadoComNomeNuloOuEmBranco`, `rn04_deveFazerCopiaDefensivaDoMapaDePrecosCotados`, `rn04_deveRegistrarDesqualificacaoEmLogDeUmaUnicaLinhaViaJavaUtilLogging`, `rn04_deveDesqualificarMercadoQuandoCotacaoDevolvidaForNula` | `4539a62`, `0f73f4b`, `5a02ae0`, `8892d46`, `ace5e7f`, `d90436c`, `2a3cea2`, `935ff4b` | `5064fab`, `0536682`, `94a8720`, `44c8659`, `bced14d`, `389d132`, `9ae1b71`, `a3da4b8`, `9dc4dcf` | `dfdc109` |
| RN-05 | `CotacaoECompraTest`: `oFreteEntraNaEscolhaDoMercado`, `totalArredondaCadaSkuAntesDeSomar`, `mercadoQueFalhaNoFreteEDesqualificado` | `3f33a9d`, `a36f1ad` | `bef6a2a`, `28a87e6` | `b1d1ab3`, `b13fadb` |
| RN-06 | `emEmpateVenceOMercadoDeMenorNome` (`CotacaoECompraTest`) | `0608e11` | `be1c1fd` | `143af38` |
| RN-07 | `DivisaoProporcionalTest`: `reparteExemploDoEnunciado`, `reparteValoresComRestosDiferentes`, `empateDeRestoVaiParaMenorIdentificador`, `empateDeRestoComDoisCentavos`, `somaDasPartesSempreIgualAoTotal`, `totalZeroDevolveTudoZero`, `umUnicoParticipanteRecebeTudo`, `pesoZeroRecebeZero`, `todosOsPesosZeroComTotalZeroDevolveTudoZero`, `todosOsPesosZeroComTotalPositivoFalha`. `FracionadorTest`: `reparteCadaSkuProporcionalmenteAQuantidadePedida`, `somaDosValoresDeCadaSkuIgualALinhaDoLote`, `calculaSubtotalComoSomaDosValoresPorSku`, `linhaDoLoteArredondaAntesDeRepartir`, `reparteFreteProporcionalAoSubtotal`, `empateDeFreteVaiParaMenorIdentificador`, `somaDosTotaisDosPedidosIgualAoTotalLote`, `freteZeroNaoAlteraOsTotais`, `quantidadeZeroProduzValorZero`, `rejeitaPrecoAusenteParaSkuDoLote`, `rejeitaFreteNegativo`, `rejeitaProtocoloEmBranco`, `montaPedidoComIdProtocoloEMercado`, `pedidosSaemOrdenadosPorComprador`, `copiaOsItensDoComprador`. `CaracterizacaoFecharRodadaTest`: `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `naoPerdeCentavosNosArredondamentos`, `devolveOsPedidosEmOrdemDeComprador`, `skuAusenteFalhaAoFracionar`, `falhaNoFreteFalhaAoFracionar` | `79a7b17`, `a9fc4c6`, `adceadc`, `156bb56` | `c3202cf`, `35605bc`, `846c435`, `e02db5f` | `e02db5f` (`fracionar` passa a reutilizar `calcular`) |
| RN-08 | `CotacaoECompraTest`: `semNenhumaCotacaoValidaLancaSemCotacaoValida`, `quandoOMercadoRecusaACompraLancaCompraNaoRealizada`, `quandoACompraFalhaTentaOProximoMercado`, `protocoloEmBrancoContaComoCompraRecusada` | `df734ce`, `13b2dfd`, `2fa49e3` | `a4da6d4`, `f40e144`, `385e5ce`, `a5c4e97` | `e3fc835`, `2eebe8e` |
| RN-09 | `DinheiroTest`: `converteParaCentavos`, `converteDeCentavosComEscalaDois`, `arredondaComHalfEven`, `arredondaProdutoDePrecoPorQuantidade`, `rejeitaValorNulo`. `FracionadorTest`: `calculaSubtotalComoSomaDosValoresPorSku`, `montaPedidoComIdProtocoloEMercado`, `pedidosSaemOrdenadosPorComprador`, `somaDosTotaisDosPedidosIgualAoTotalLote`. `CaracterizacaoFecharRodadaTest`: `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `naoPerdeCentavosNosArredondamentos`, `devolveOsPedidosEmOrdemDeComprador`. `CaracterizacaoReceberListaTest`: `legadoGuardaOMapaDoChamadorSemCopia` | `a9fc4c6`, `156bb56` | `35605bc`, `e02db5f` | — |
| RN-10 | | | | |
| RN-11 | | | | |
| RN-12 | | | | |

Ao final desta entrega, a suíte completa roda `OK (105 tests)` com `./build.sh && ./test.sh`.

**Testes de caracterização removidos ou alterados pela área de cotação e compra.** Todos em commits `test:` ou `fix:`, nunca em `refactor:`:

| teste | o que aconteceu | commit |
|---|---|---|
| `legadoEscolheOMenorTotalDosItensIgnorandoOFrete` | removido — documentava o frete fora da comparação | `bef6a2a` |
| `legadoFalhaNoFreteAconteceDepoisDaCompra` | removido — a compra era efetivada antes de descobrir a falha de frete | `bef6a2a` |
| `falhaNoFreteFalhaAoFracionar` | removido — o mercado não chega mais ao fracionamento | `bef6a2a` |
| `legadoEmEmpateVenceOPrimeiroDaLista` | removido — documentava o desempate acidental pela ordem da lista | `be1c1fd` |
| `legadoFecharSemListasCompraUmLoteVazio` | removido — documentava a compra de lote vazio | `23a2415` |
| `legadoNaoFazFailOverEAceitaCompraQueFalhouComProtocoloNulo` | removido — documentava a ausência de fail-over | `385e5ce` |
| `legadoEntregaOMesmoLoteMutavelParaCotacaoECompra` | removido — o lote passou a ser imutável | `2a89120` |
| `legadoCompraComOMesmoMapaDePrecosDevolvidoPeloMercado` | removido — a cópia defensiva quebra a identidade do mapa | `036cdbd` |
| `legadoMercadoQueAlteraOsPrecosNaCompraMudaOValorDoPedido` | removido — a cópia defensiva impede a alteração | `036cdbd` |
| `legadoEngoleErrorDaCotacao` | removido — o multi-catch deixa `Error` propagar | `0536682` |
| `skuAusenteFalhaAoFracionar` | removido — o mercado é desqualificado antes do fracionamento | `5064fab` |
| `legadoChamaOsMercadosEORepositorioNestaOrdem`, `legadoChamaNomeDoMercadoQueFalhaNaCotacao`, `legadoSalvaCadaPedidoAntesDeMontarOProximo` | atualizados — `nome:` e `frete:` mudaram de posição na sequência | `bef6a2a`, `bced14d` |
| `legadoConsomeAsListasDepoisDeUmaRodadaBemSucedida` | renomeado para `consomeAsListasDepoisDeUmaRodadaBemSucedida` | `23a2415` |
| `legadoIgnoraListaNulaSemErro` | atualizado — asserção mais forte, pela pré-condição | `5d6d6f3` |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada | `ListaCompras.validar( )` | Impede que mapa ou itens inválidos sigam para o restante do sistema | Testes de `ListaComprasTest`, `SkuValidoTest` e `QuantidadeValidaTest` | |
| Fail fast / pré-condição | `validarEstrutura()` e `validarItens()` em [ListaCompras](src/main/java/supercompras/ListaCompras.java) | Rejeita imediatamente mapa inválido | Testes de `ListaComprasTest` | |
| Fail fast / pré-condição | `Fracionador.validar(...)`, `Fracionador.calcular(...)` e `DivisaoProporcional.repartir(...)` | Rejeita lote/preço/lista nulos, preço ausente, frete negativo, quantidade negativa e total positivo sem peso antes de montar pedidos | `rejeitaPrecoAusenteParaSkuDoLote`, `rejeitaFreteNegativo`, `rejeitaProtocoloEmBranco`, `todosOsPesosZeroComTotalPositivoFalha`, `rejeitaValorNulo` | Até RN-04/RN-08/RN-10, a falha aparece como `IllegalArgumentException` no meio do `fecharRodada` em vez de desqualificar o mercado ou manter as listas pendentes |
| Barricada | construtor de `SistemaCompras` (`mercados` nulo ou vazio, `repo` nulo) | objeto construído "pela metade" só falhava na primeira rodada, longe da causa | `construtorRejeitaListaDeMercadosVazia`, `construtorRejeitaRepositorioNulo` | impossível instanciar o sistema sem mercado ou sem repositório, nem em teste exploratório (`3f94f4d`) |
| Fail fast / pré-condição | `SistemaCompras.fecharRodada()`: nenhuma lista pendente | o legado fechava uma compra real de lote vazio, com protocolo emitido | `fecharRodadaSemListaRecebidaFalhaRapido` | quem chamava `fecharRodada()` em laço sem listas recebia resultado vazio e agora recebe `IllegalStateException` (`23a2415`, `5d6d6f3`) |
| Fail fast | `comprarComFailOver`: protocolo nulo ou em branco conta como recusa | o legado montava pedidos com protocolo nulo depois de uma compra falha | `protocoloEmBrancoContaComoCompraRecusada` | mercado que devolve protocolo vazio por engano perde a venda (`a5c4e97`) |
| Validação de dado externo | `cotarMercado`: `nomeValido`, mapa de preços nulo, `temPrecoValidoParaTodoOLote`, `freteValido` | mercado é sistema externo; no legado, SKU ausente contava como preço zero e o mercado ganhava a cotação | os seis testes `rn04_deveDesqualificar...` em `CotacaoMercadoTest` | mercado com dado ruim perde a venda em vez de vender errado; a rodada segue com os demais (`5064fab`, `94a8720`, `44c8659`, `bced14d`, `a3da4b8`) |
| Captura seletiva de exceções | `catch (MercadoIndisponivelException \| RuntimeException e)` em `cotarMercado` | `catch (Throwable)` engolia `Error` — problema da JVM tratado como "mercado ruim" | `rn04_devePropagarErrorLancadoPeloMercado`, `rn04_devePropagarErrorLancadoNoCalculoDeFrete` | um `Error` passa a derrubar a rodada inteira, em vez de desqualificar um mercado (`0536682`) |
| Asserção | `comprarComFailOver`: invariante de que a fila de cotações chega ordenada da mais barata para a mais cara | bug interno em que o fail-over tentasse a cotação mais cara primeiro | `invarianteDaFilaDeCotacoesExigeOrdemCrescente`, que ataca `emOrdemCrescenteDeTotal` diretamente | só é avaliada com `-ea`; em produção não custa nada **e também não protege nada** (`d07cfcd`, `16a3bb1`) |
| Exceção com contexto | guardas do construtor; `SemCotacaoValidaException`; `CompraNaoRealizadaException` | a mensagem diz qual caso ocorreu; o legado usava `e.printStackTrace()` e seguia com protocolo nulo | `construtorRejeitaListaDeMercadosVazia` e `construtorRejeitaRepositorioNulo` afirmam o conteúdo da mensagem; `semNenhumaCotacaoValidaLancaSemCotacaoValida`; `quandoOMercadoRecusaACompraLancaCompraNaoRealizada` | mensagens a manter (`3f94f4d`, `a4da6d4`, `f40e144`) |
| Cópia defensiva / imutabilidade | `Fracionador.fracionar(...)`: `new TreeMap<>(...)` em itens e valores; `Resultado` usa `List.copyOf` | Impede que alterações no mapa do chamador mudem o `Pedido` devolvido pelo cálculo puro | `copiaOsItensDoComprador` | O caminho de produção (`SistemaCompras.fracionarESalvar`) ainda passa o mapa original; a cópia defensiva completa é da RN-12 |
| Cópia defensiva / imutabilidade | `agruparLote()` devolve `Collections.unmodifiableMap`; `Map.copyOf(precos)` em `cotarMercado`, **antes** da chamada de `frete()`; `List.copyOf(mercados)` e `private final` no construtor | mercado hostil alterava o lote durante a cotação e o mapa de preços durante a compra, mudando o valor cobrado; e a lista de mercados podia ser esvaziada por fora, furando a barricada | `rn03_deveEntregarLoteAgregadoComoMapaImutavelAoMercado`, `rn04_deveFazerCopiaDefensivaDoMapaDePrecosCotados`, `construtorRejeitaListaDeMercadosVazia` | mercado legítimo que quisesse ordenar o mapa recebido passa a receber `UnsupportedOperationException`; uma cópia por mercado por rodada (`eae7747`, `389d132`, `9dc4dcf`, `3f94f4d`, `143af38`) |
| `try-with-resources` | | | | |
| Consulta parametrizada | | | | |
| Log seguro | `registrarDesqualificacao(nome, motivo)` via `java.util.logging`, com `sanitizarLog` trocando `\r`, `\n` e caracteres de controle por espaço | o legado fazia `System.out.println("erro no mercado " + m.nome())`: sem a causa, sem nível, e um mercado com `\n` no nome injetava linhas falsas no log (*log injection*) | `rn04_deveRegistrarDesqualificacaoEmLogDeUmaUnicaLinhaViaJavaUtilLogging`, que instala um `Handler` e verifica que saiu **uma** linha | uma configuração de log a manter (`9ae1b71`, `dfdc109`) |
| Tipos fortes | Tipo Comprador, criado em [Comprador.java](src/main/java/supercompras/Comprador.java), tipo Sku em [Sku.Java](src/main/java/supercompras/Sku.java) e tipo Quantidade em [Quantidade.java](src/main/java/supercompras/Quantidade.java) | Torna estados inválidos dos atributos irrepresentáveis | Testes da classe `IdentificadorCompradorTest` | Uma nova classe para representar o tipo |

## 5. Onde NÃO aplicamos defesa (e por quê)

_Defesa em excesso também é defeito. Cite pelo menos três lugares onde o grupo decidiu **não** validar ou **não** capturar algo, com a justificativa._

A RN-07/RN-09 optou por não duplicar defesas que pertencem a outras regras:

1. **Protocolo e mercado não são validados no cálculo.** `Fracionador.calcular(...)` não olha para protocolo nem para o nome do mercado; isso é responsabilidade da RN-08. Validar aqui faria a RN-07 rejeitar entradas que a RN-08 ainda precisa tratar com *fail-over*.
2. **Rodada sem compradores não lança exceção.** `Fracionador.calcular(...)` devolve `totalLote = 0.00` quando `listas` está vazia, preservando o comportamento legado. A RN-10 é quem deve transformar isso em `IllegalStateException`.
3. **O mapa de itens não é copiado no caminho de produção.** `SistemaCompras.fracionarESalvar(...)` passa `listas.get(c)` direto para `Pedido.setItens(...)`; a cópia defensiva e a imutabilidade são da RN-12.
4. **Quantidade `0` é tolerada.** O `Fracionador` rejeita apenas quantidade negativa. A barricada da RN-02 em `receberLista` é o lugar correto para rejeitar `0`; enquanto ela não integra, o cálculo aceita e produz valor `0.00` (teste `quantidadeZeroProduzValorZero`).
5. **Preço ausente falha rápido, mas não desqualifica o mercado.** ~~A RN-04/RN-05 deve remover da cotação o mercado que não tem todos os preços.~~ **Resolvido:** a RN-04 passou a desqualificar na cotação (`5064fab`). O `Fracionador` mantém a verificação como defesa em profundidade, porque é cálculo puro e pode ser chamado de outro lugar.

A área de cotação e compra decidiu **não** aplicar defesa em mais três lugares:

6. **O `assert` da fila de cotações não virou validação.** Nenhuma entrada externa pode desordenar a fila: ela é construída e ordenada dentro da própria classe. Transformar isso em exceção seria validar contra um caso impossível e pagar o custo em produção, onde `assert` não roda.
7. **Nada é revalidado depois da barricada do construtor.** Como `mercados` e `repo` são `private final` e validados na construção, repetir checagem de `null` em cada método seria código morto.
8. **Mapas já imutáveis não são copiados de novo.** `Map.copyOf` devolve um mapa imutável; copiá-lo outra vez ao repassar para `comprar()` seria custo sem ganho.

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

1. **Quantidade `0`: tolerar no `Fracionador` ou mudar o teste da RN-02?** A alternativa mais simples era tornar o `Fracionador` estrito e alterar `legadoAceitaIdentificadorESkuInvalidos` para usar quantidade `1`. Optamos por tolerar `0` temporariamente (Opção A) para não mexer no teste de caracterização da outra dupla e deixar a barricada da RN-02 como dona da regra. Critério: menor acoplamento entre as entregas; a dívida fica documentada e some quando a RN-02 integrar.
2. **`Fracionador.calcular(...)` devolve `Fracionamento` ou `List<Pedido>`?** Devolver pedidos prontos seria mais direto, mas obrigaria o `SistemaCompras` a salvar em bloco ou a reconstruir a ordem. Optamos por devolver os valores e deixar o `SistemaCompras` montar e salvar **um pedido por vez**, preservando `legadoChamaOsMercadosEORepositorioNestaOrdem` e `legadoSalvaCadaPedidoAntesDeMontarProximo`. Critério: manter a ordem observável dos eventos e não invadir a RN-10.
3. **Soma de pesos zero: devolver zeros ou falhar?** Para o frete, pesos todos zero com total zero devolvem zeros; com total positivo, falham. A alternativa de sempre falhar quebraria o caso legado de quantidade `0`; a de sempre devolver zeros esconderia um erro de rateio. Critério: distinguir “não há o que repartir” de “há total sem critério de rateio”.

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa._

- **RN-02:** quantidade `0` ainda é aceita no `Fracionador`; a barricada em `receberLista` ainda não integra a rejeição.
- ~~**RN-04/RN-05:** mercado sem preço para algum SKU do lote ainda pode vencer a cotação.~~ **Resolvido** em `5064fab`: o mercado é desqualificado na cotação, com log.
- ~~**RN-08:** protocolo nulo ou em branco continua aceito; a compra não faz *fail-over*.~~ **Resolvido** em `385e5ce` e `a5c4e97`: a compra percorre as cotações da mais barata para a mais cara, e protocolo nulo ou em branco conta como recusa.
- **RN-10:** rodada sem listas já lança `IllegalStateException` pela pré-condição em `fecharRodada` (`23a2415`), mas a mensagem e o tipo de exceção devem ser revistos quando a RN-10 for implementada; e uma falha de repositório interrompe o laço, sem salvar os pedidos restantes.
- **RN-12:** `Pedido` continua mutável e o caminho de produção não copia o mapa de itens; `legadoExpoeAsColecoesInternasSemProtecao` ainda passa de propósito.
- ~~**Frete negativo sem compradores.**~~ **Coberto:** frete nulo ou negativo desqualifica o mercado na cotação (`44c8659`), e a rodada sem listas já falha antes (`23a2415`).
- **Estado estático:** `SistemaCompras.contador` continua sendo campo `static` nunca lido, mantido de propósito porque removê-lo altera `legadoContadorEstaticoAumentaUmaVezPorRodada` e não caberia num commit `refactor:`.
- **Preços com mais de duas casas:** a linha do lote é arredondada com `HALF_EVEN` antes da repartição; o sistema não guarda a precisão original do preço.

## 8. Quem fez o quê

| Integrante | Principais contribuições (commits, testes, partes do código) |
|---|---|
| João (@JoaoComTil) | `.gitignore` e permissão dos scripts (`38122bb`); dublês `MercadoFalso` e `RepositorioEmMemoria` (`1d692d6`); testes de caracterização (`9f146fa`, `623d14e`); separação do `fecharRodada` em cinco extrações (`35b71c9`, `52cc45d`, `97ce31d`, `f4b7846`, `47b0999`); `docs/extracoes-de-metodo.md` (`1e18af8`) |
| [Matheus Henrick](https://github.com/MatheusHenrickSantos) | Implementação da RN-01 por tipos fortes: criação do record `Comprador` e validação do identificador em `Comprador.java` (`466b43a`, `c7e0277`); testes de aceitação e rejeição em `IdentificadorCompradorTest` (`4650613`, `3ce7bfa`, `55d969d`, `6f1408b`, `1d97e0f`, `09e20b9`, `d053187`) |
| [Matheus Henrick](https://github.com/MatheusHenrickSantos) | Implementação de parte da RN-02: criação dos tipos fortes `Sku` e `Quantidade` (`273bf90`, `4dfb600`); validação dos formatos e intervalos (`2ca115e`, `691f94d`); criação de `ListaCompras` e validação de mapa nulo, vazio, tamanho máximo e itens (`aec7cbd`, `81007be`, `3fd78e3`, `4d85b2d`, `aabd18f`, `902f1fe`, `d867461`, `83cb414`); testes em `SkuValidoTest`, `QuantidadeValidaTest` e `ListaComprasTest` |
| [Daniel Barros](https://github.com/daniel-de-sousa) | RN-07: `DivisaoProporcional` com o método do maior resto (`79a7b17`, `c3202cf`); `Fracionador` com valores por SKU e subtotais (`a9fc4c6`, `35605bc`); frete proporcional e montagem de pedidos (`adceadc`, `846c435`); integração ao `fecharRodada` (`156bb56`, `e02db5f`); testes `DivisaoProporcionalTest` e `FracionadorTest` |
| [Daniel Barros](https://github.com/daniel-de-sousa) | RN-09: `Dinheiro` com `BigDecimal` e escala exata 2 (`a9fc4c6`, `35605bc`); `getId`, ordenação dos pedidos e `totalLote` (`e02db5f`); atualização dos testes de caracterização para escala 2 e ordem por comprador (`156bb56`); testes `DinheiroTest` |
| [João Pedro](https://github.com/RivaFilho) (@Jadequilin) | RN-08: `cotarMercados` devolvendo todas as cotações ordenadas no `record Cotacao` (`e3fc835`, `2eebe8e`); `SemCotacaoValidaException` (`df734ce`, `a4da6d4`); `CompraNaoRealizadaException` (`13b2dfd`, `f40e144`); `comprarComFailOver` (`2fa49e3`, `385e5ce`); protocolo em branco como recusa (`a5c4e97`). RN-05: frete dentro do total (`3f33a9d`, `bef6a2a`); arredondamento `HALF_EVEN` linha a linha (`a36f1ad`, `28a87e6`). RN-06: desempate pelo menor `nome()` (`0608e11`, `be1c1fd`). Refatorações `b1d1ab3`, `b13fadb`, `143af38`. Blindagem: pré-condição em `fecharRodada` (`f310abb`, `23a2415`, `5d6d6f3`), barricada no construtor (`b9a5b7d`, `3f94f4d`), asserção da invariante de ordenação (`d07cfcd`, `16a3bb1`). Testes em `CotacaoECompraTest` |
| [Cristiano Borges de Morais](https://github.com/luizfaria1989) | RN-03: lote agregado imutável (`c4ce220`, `253df19`, `eae7747`). RN-04: SKU ausente desqualifica (`4539a62`, `5064fab`); `Error` propaga (`0f73f4b`, `0536682`); preço mínimo de `0,01` (`5a02ae0`, `94a8720`); frete nulo ou negativo (`8892d46`, `44c8659`); nome nulo ou em branco (`ace5e7f`, `bced14d`); cópia defensiva dos preços (`d90436c`, `389d132`, `9dc4dcf`); log de uma linha com `java.util.logging` e sanitização (`2a3cea2`, `9ae1b71`); cotação nula desqualifica (`935ff4b`, `a3da4b8`). Refatoração `dfdc109` (`cotarMercado` com `Optional`, predicados de validação, `merge` no `agruparLote`). Testes em `CotacaoMercadoTest` |