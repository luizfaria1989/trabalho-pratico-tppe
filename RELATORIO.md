# Relatório do grupo: Compras Coletivas de Supermercado

**Grupo:** _(nome do grupo)_
**Integrantes (8):** _(nome, matrícula, @usuário no Git)_

> Este relatório é o seu roteiro para a defesa oral. Preencha com **fatos verificáveis** (hashes de commit, nomes de testes). Ele não substitui o domínio individual do código.

## 1. Visão geral da arquitetura

_Em até 10 linhas: antes (o legado) e depois (suas classes e responsabilidades). Um diagrama simples é bem-vindo._

**Antes (legado):** quase todo o sistema estava no `SistemaCompras.fecharRodada()`, um método de ~90 linhas que agrupava as listas, cotava, escolhia o vencedor, comprava, pedia o frete, dividia a conta e salvava os pedidos. `Pedido` e `ResultadoRodada` eram só dados, com setters e campos públicos, e o `PedidoRepositorioJdbc` montava SQL por concatenação. Diagrama inicial: `docs/class-v0.svg`.

**Estado atual (separação do `fecharRodada`):** o método virou uma sequência de chamadas a `agruparLote`, `cotarMercados`, `comprarNoVencedor`, `pedirFrete` e `fracionarESalvar`, sem mudar o comportamento. Detalhes em `docs/extracoes-de-metodo.md`.

**Depois (visão geral):** _(a completar pelas demais duplas)_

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

Rede de segurança das refatorações acima: dublês em `1d692d6`, testes de caracterização em `9f146fa` (`CaracterizacaoReceberListaTest`) e `623d14e` (`CaracterizacaoFecharRodadaTest`). Os demais *smells* do legado foram mantidos de propósito nessas extrações e estão listados, por método, em `docs/extracoes-de-metodo.md`.

Os testes de caracterização que afirmavam os defeitos corrigidos foram atualizados de propósito em `156bb56`: `legadoCalculaOsValoresEmDoubleEDivideOFreteEmPartesIguais` virou `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `legadoPerdeCentavosNosArredondamentos` virou `naoPerdeCentavosNosArredondamentos` e `legadoDevolveOsPedidosNaOrdemDeChegada` virou `devolveOsPedidosEmOrdemDeComprador`. Os demais continuam protegendo o legado.

## 3. TDD: regra por regra

| Regra | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|
| RN-01 | Todos os métodos da `IdentificadorCompradorTest` | `4650613`, `3ce7bfa` | `466b43a`, `c7e0277` | — |
| RN-02 | `skuAceitaValorValido`, `skuRejeitaValorComMenosDeTresLetras`; `quantidadeAceitaValorValido`, `quantidadeRejeitaValorNegativo`; `listaRejeitaMapaNulo`, `listaRejeitaMapaVazio`, `listaRejeitaMapaComMaisDeVinteItens`, `listaRejeitaChaveNula`, `listaRejeitaValorNulo`, `listaRejeitaSkuInvalido` e `listaRejeitaQuantidadeInvalida` em `ListaComprasTest` | `5cf365b`, `04f29d6`, `dd0a424`, `9cc9032`, `ad48451`, `d651c0e`, `09fbb26`, `93e7ca7`, `0090634`, `8a4ec44`, `f36215d` | `273bf90`, `2ca115e`, `4dfb600`, `691f94d`, `aec7cbd`, `81007be`, `3fd78e3`, `4d85b2d`, `aabd18f`, `902f1fe`, `d867461` | `83cb414`, `b956ac7` |
| RN-03 | | | | |
| RN-04 | | | | |
| RN-05 | | | | |
| RN-06 | | | | |
| RN-07 | `DivisaoProporcionalTest`: `reparteExemploDoEnunciado`, `reparteValoresComRestosDiferentes`, `empateDeRestoVaiParaMenorIdentificador`, `empateDeRestoComDoisCentavos`, `somaDasPartesSempreIgualAoTotal`, `totalZeroDevolveTudoZero`, `umUnicoParticipanteRecebeTudo`, `pesoZeroRecebeZero`, `todosOsPesosZeroComTotalZeroDevolveTudoZero`, `todosOsPesosZeroComTotalPositivoFalha`. `FracionadorTest`: `reparteCadaSkuProporcionalmenteAQuantidadePedida`, `somaDosValoresDeCadaSkuIgualALinhaDoLote`, `calculaSubtotalComoSomaDosValoresPorSku`, `linhaDoLoteArredondaAntesDeRepartir`, `reparteFreteProporcionalAoSubtotal`, `empateDeFreteVaiParaMenorIdentificador`, `somaDosTotaisDosPedidosIgualAoTotalLote`, `freteZeroNaoAlteraOsTotais`, `quantidadeZeroProduzValorZero`, `rejeitaPrecoAusenteParaSkuDoLote`, `rejeitaFreteNegativo`, `rejeitaProtocoloEmBranco`, `montaPedidoComIdProtocoloEMercado`, `pedidosSaemOrdenadosPorComprador`, `copiaOsItensDoComprador`. `CaracterizacaoFecharRodadaTest`: `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `naoPerdeCentavosNosArredondamentos`, `devolveOsPedidosEmOrdemDeComprador`, `skuAusenteFalhaAoFracionar`, `falhaNoFreteFalhaAoFracionar` | `79a7b17`, `a9fc4c6`, `adceadc`, `156bb56` | `c3202cf`, `35605bc`, `846c435`, `e02db5f` | `e02db5f` (`fracionar` passa a reutilizar `calcular`) |
| RN-08 | | | | |
| RN-09 | `DinheiroTest`: `converteParaCentavos`, `converteDeCentavosComEscalaDois`, `arredondaComHalfEven`, `arredondaProdutoDePrecoPorQuantidade`, `rejeitaValorNulo`. `FracionadorTest`: `calculaSubtotalComoSomaDosValoresPorSku`, `montaPedidoComIdProtocoloEMercado`, `pedidosSaemOrdenadosPorComprador`, `somaDosTotaisDosPedidosIgualAoTotalLote`. `CaracterizacaoFecharRodadaTest`: `calculaOsValoresComBigDecimalEDivideOFreteProporcional`, `naoPerdeCentavosNosArredondamentos`, `devolveOsPedidosEmOrdemDeComprador`. `CaracterizacaoReceberListaTest`: `legadoGuardaOMapaDoChamadorSemCopia` | `a9fc4c6`, `156bb56` | `35605bc`, `e02db5f` | — |
| RN-10 | | | | |
| RN-11 | | | | |
| RN-12 | | | | |

Ao final desta entrega, a suíte completa roda `OK (96 tests)` com `./build.sh && ./test.sh`.

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada | `ListaCompras.validar( )` | Impede que mapa ou itens inválidos sigam para o restante do sistema | Testes de `ListaComprasTest`, `SkuValidoTest` e `QuantidadeValidaTest` | |
| Fail fast / pré-condição | `validarEstrutura()` e `validarItens()` em [ListaCompras](src/main/java/supercompras/ListaCompras.java) | Rejeita imediatamente mapa inválido | Testes de `ListaComprasTest` | |
| Fail fast / pré-condição | `Fracionador.validar(...)`, `Fracionador.calcular(...)` e `DivisaoProporcional.repartir(...)` | Rejeita lote/preço/lista nulos, preço ausente, frete negativo, quantidade negativa e total positivo sem peso antes de montar pedidos | `rejeitaPrecoAusenteParaSkuDoLote`, `rejeitaFreteNegativo`, `rejeitaProtocoloEmBranco`, `todosOsPesosZeroComTotalPositivoFalha`, `rejeitaValorNulo` | Até RN-04/RN-08/RN-10, a falha aparece como `IllegalArgumentException` no meio do `fecharRodada` em vez de desqualificar o mercado ou manter as listas pendentes |
| Asserção | | | | |
| Exceção com contexto | | | | |
| Cópia defensiva / imutabilidade | `Fracionador.fracionar(...)`: `new TreeMap<>(...)` em itens e valores; `Resultado` usa `List.copyOf` | Impede que alterações no mapa do chamador mudem o `Pedido` devolvido pelo cálculo puro | `copiaOsItensDoComprador` | O caminho de produção (`SistemaCompras.fracionarESalvar`) ainda passa o mapa original; a cópia defensiva completa é da RN-12 |
| `try-with-resources` | | | | |
| Consulta parametrizada | | | | |
| Log seguro | | | | |
| Tipos fortes | Tipo Comprador, criado em [Comprador.java](src/main/java/supercompras/Comprador.java), tipo Sku em [Sku.Java](src/main/java/supercompras/Sku.java) e tipo Quantidade em [Quantidade.java](src/main/java/supercompras/Quantidade.java) | Torna estados inválidos dos atributos irrepresentáveis | Testes da classe `IdentificadorCompradorTest` | Uma nova classe para representar o tipo |

## 5. Onde NÃO aplicamos defesa (e por quê)

_Defesa em excesso também é defeito. Cite pelo menos três lugares onde o grupo decidiu **não** validar ou **não** capturar algo, com a justificativa._

A RN-07/RN-09 optou por não duplicar defesas que pertencem a outras regras:

1. **Protocolo e mercado não são validados no cálculo.** `Fracionador.calcular(...)` não olha para protocolo nem para o nome do mercado; isso é responsabilidade da RN-08. Validar aqui faria a RN-07 rejeitar entradas que a RN-08 ainda precisa tratar com *fail-over*.
2. **Rodada sem compradores não lança exceção.** `Fracionador.calcular(...)` devolve `totalLote = 0.00` quando `listas` está vazia, preservando o comportamento legado. A RN-10 é quem deve transformar isso em `IllegalStateException`.
3. **O mapa de itens não é copiado no caminho de produção.** `SistemaCompras.fracionarESalvar(...)` passa `listas.get(c)` direto para `Pedido.setItens(...)`; a cópia defensiva e a imutabilidade são da RN-12.
4. **Quantidade `0` é tolerada.** O `Fracionador` rejeita apenas quantidade negativa. A barricada da RN-02 em `receberLista` é o lugar correto para rejeitar `0`; enquanto ela não integra, o cálculo aceita e produz valor `0.00` (teste `quantidadeZeroProduzValorZero`).
5. **Preço ausente falha rápido, mas não desqualifica o mercado.** A RN-04/RN-05 deve remover da cotação o mercado que não tem todos os preços. O `Fracionador` só garante que o cálculo não siga com `null`.

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

1. **Quantidade `0`: tolerar no `Fracionador` ou mudar o teste da RN-02?** A alternativa mais simples era tornar o `Fracionador` estrito e alterar `legadoAceitaIdentificadorESkuInvalidos` para usar quantidade `1`. Optamos por tolerar `0` temporariamente (Opção A) para não mexer no teste de caracterização da outra dupla e deixar a barricada da RN-02 como dona da regra. Critério: menor acoplamento entre as entregas; a dívida fica documentada e some quando a RN-02 integrar.
2. **`Fracionador.calcular(...)` devolve `Fracionamento` ou `List<Pedido>`?** Devolver pedidos prontos seria mais direto, mas obrigaria o `SistemaCompras` a salvar em bloco ou a reconstruir a ordem. Optamos por devolver os valores e deixar o `SistemaCompras` montar e salvar **um pedido por vez**, preservando `legadoChamaOsMercadosEORepositorioNestaOrdem` e `legadoSalvaCadaPedidoAntesDeMontarProximo`. Critério: manter a ordem observável dos eventos e não invadir a RN-10.
3. **Soma de pesos zero: devolver zeros ou falhar?** Para o frete, pesos todos zero com total zero devolvem zeros; com total positivo, falham. A alternativa de sempre falhar quebraria o caso legado de quantidade `0`; a de sempre devolver zeros esconderia um erro de rateio. Critério: distinguir “não há o que repartir” de “há total sem critério de rateio”.

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa._

- **RN-02:** quantidade `0` ainda é aceita no `Fracionador`; a barricada em `receberLista` ainda não integra a rejeição.
- **RN-04/RN-05:** mercado sem preço para algum SKU do lote ainda pode vencer a cotação e só falha no fracionamento, com `IllegalArgumentException`, em vez de ser desqualificado antes.
- **RN-08:** protocolo nulo ou em branco continua aceito; o `Fracionador` não valida protocolo e a compra ainda não faz *fail-over*.
- **RN-10:** rodada sem listas devolve `totalLote = 0.00` em vez de `IllegalStateException`; e uma falha de repositório interrompe o laço, sem salvar os pedidos restantes.
- **RN-12:** `Pedido` continua mutável e o caminho de produção não copia o mapa de itens; `legadoExpoeAsColecoesInternasSemProtecao` ainda passa de propósito.
- **Frete negativo sem compradores:** `Fracionador.calcular(...)` devolve `0.00` antes de validar o frete quando `listas` está vazia; a validação de frete da RN-04/RN-08 deve cobrir esse caso.
- **Preços com mais de duas casas:** a linha do lote é arredondada com `HALF_EVEN` antes da repartição; o sistema não guarda a precisão original do preço.

## 8. Quem fez o quê

| Integrante | Principais contribuições (commits, testes, partes do código) |
|---|---|
| João (@JoaoComTil) | `.gitignore` e permissão dos scripts (`38122bb`); dublês `MercadoFalso` e `RepositorioEmMemoria` (`1d692d6`); testes de caracterização (`9f146fa`, `623d14e`); separação do `fecharRodada` em cinco extrações (`35b71c9`, `52cc45d`, `97ce31d`, `f4b7846`, `47b0999`); `docs/extracoes-de-metodo.md` (`1e18af8`) |
| [Matheus Henrick](https://github.com/MatheusHenrickSantos) | Implementação da RN-01 por tipos fortes: criação do record `Comprador` e validação do identificador em `Comprador.java` (`466b43a`, `c7e0277`); testes de aceitação e rejeição em `IdentificadorCompradorTest` (`4650613`, `3ce7bfa`, `55d969d`, `6f1408b`, `1d97e0f`, `09e20b9`, `d053187`) |
| [Matheus Henrick](https://github.com/MatheusHenrickSantos) | Implementação de parte da RN-02: criação dos tipos fortes `Sku` e `Quantidade` (`273bf90`, `4dfb600`); validação dos formatos e intervalos (`2ca115e`, `691f94d`); criação de `ListaCompras` e validação de mapa nulo, vazio, tamanho máximo e itens (`aec7cbd`, `81007be`, `3fd78e3`, `4d85b2d`, `aabd18f`, `902f1fe`, `d867461`, `83cb414`); testes em `SkuValidoTest`, `QuantidadeValidaTest` e `ListaComprasTest` |
| [Daniel Barros](https://github.com/daniel-de-sousa) | RN-07: `DivisaoProporcional` com o método do maior resto (`79a7b17`, `c3202cf`); `Fracionador` com valores por SKU e subtotais (`a9fc4c6`, `35605bc`); frete proporcional e montagem de pedidos (`adceadc`, `846c435`); integração ao `fecharRodada` (`156bb56`, `e02db5f`); testes `DivisaoProporcionalTest` e `FracionadorTest` |
| [Daniel Barros](https://github.com/daniel-de-sousa) | RN-09: `Dinheiro` com `BigDecimal` e escala exata 2 (`a9fc4c6`, `35605bc`); `getId`, ordenação dos pedidos e `totalLote` (`e02db5f`); atualização dos testes de caracterização para escala 2 e ordem por comprador (`156bb56`); testes `DinheiroTest` |
