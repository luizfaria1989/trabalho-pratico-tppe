# Relatório do grupo: Compras Coletivas de Supermercado

**Grupo:** _(nome do grupo)_
**Integrantes (8):** _(nome, matrícula, @usuário no Git)_

> Este relatório é o seu roteiro para a defesa oral. Preencha com **fatos verificáveis** (hashes de commit, nomes de testes). Ele não substitui o domínio individual do código.

## 1. Visão geral da arquitetura

_Em até 10 linhas: antes (o legado) e depois (suas classes e responsabilidades). Um diagrama simples é bem-vindo._

**Antes (legado):** quase todo o sistema estava no `SistemaCompras.fecharRodada()`, um método de ~90 linhas que agrupava as listas, cotava, escolhia o vencedor, comprava, pedia o frete, dividia a conta e salvava os pedidos. `Pedido` e `ResultadoRodada` eram só dados, com setters e campos públicos, e o `PedidoRepositorioJdbc` montava SQL por concatenação. Diagrama inicial: `docs/class-v0.svg`.

**Estado atual (separação do `fecharRodada`):** o método virou uma sequência de chamadas a `agruparLote`, `cotarMercados`, `comprarNoVencedor`, `pedirFrete` e `fracionarESalvar`, sem mudar o comportamento. Detalhes em `docs/extracoes-de-metodo.md`.

**Depois:** _(a preencher ao final do trabalho)_

## 2. Code smells e refatorações

| # | Smell encontrado (nome do catálogo) | Onde estava | Refatoração aplicada (nome) | Teste que protegeu | Commit |
|---|---|---|---|---|---|
| 1 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: agrupamento das listas | Extrair Método → `agruparLote()` | `legadoSomaAsQuantidadesDeTodasAsListasNoLote`, `legadoEntregaOMesmoLoteMutavelParaCotacaoECompra` | `35b71c9` |
| 2 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: cotação e escolha do vencedor | Extrair Método → `cotarMercados()`, devolvendo o record privado `Cotacao` | `legadoEscolheOMenorTotalDosItensIgnorandoOFrete`, `legadoEmEmpateVenceOPrimeiroDaLista`, `legadoCotaCadaMercadoUmaUnicaVez`, `legadoChamaNomeDoMercadoQueFalhaNaCotacao`, `legadoMercadoQueAlteraOsPrecosNaCompraMudaOValorDoPedido` | `52cc45d` |
| 3 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: compra no vencedor | Extrair Método → `comprarNoVencedor()` | `legadoNaoFazFailOverEAceitaCompraQueFalhouComProtocoloNulo`, `legadoChamaOsMercadosEORepositorioNestaOrdem` | `97ce31d` |
| 4 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: pedido do frete | Extrair Método → `pedirFrete()` | `legadoFalhaNoFreteAconteceDepoisDaCompra`, `legadoChamaOsMercadosEORepositorioNestaOrdem` | `f4b7846` |
| 5 | Método longo (*Long Method*) | `SistemaCompras.fecharRodada()`: divisão e salvamento dos pedidos | Extrair Método → `fracionarESalvar()` | `legadoCalculaOsValoresEmDoubleEDivideOFreteEmPartesIguais`, `legadoSalvaCadaPedidoAntesDeMontarOProximo`, `legadoCompraDeNovoSeOSalvamentoFalhou` | `47b0999` |
| 6 | Obsessão por primitivos (*Primitive Obsession*) | `SistemaCompras.receberLista()`: parâmetro do método |  Substituir Tipo Código por Classes → `Comprador()`, `Sku()`, `Quantidade()` | `compradorAceitaIdentificadorValido`, `compradorRejeitaIdentificadorComInicialMaiúscula`, `compradorRejeitaIdentificadorComMenosDeTresCaracteres`, `compradorRejeitaIdentificadorComMaisDeTrintaCaracteres`, `compradorRejeitaIdentificadorComEspacos`, `compradorRejeitaIdentificadorComMaiúsculasNoMeio`, `compradorRejeitaIdentificadorNulo`, `skuAceitaValorValido`, `quantidadeAceitaValorUm`, `quantidadeAceitaValor999` | `4650613`, `466b43a`, `3ce7bfa`, `c7e0277`, `55d969d`, `6f1408b`, `1d97e0f`, `09e20b9`, `d053187`, ` 5cf365b`, `5cf365b`,  `e9c61ae` |

Rede de segurança das refatorações acima: dublês em `1d692d6`, testes de caracterização em `9f146fa` (`CaracterizacaoReceberListaTest`) e `623d14e` (`CaracterizacaoFecharRodadaTest`). Os demais *smells* do legado foram mantidos de propósito nessas extrações e estão listados, por método, em `docs/extracoes-de-metodo.md`.

## 3. TDD: regra por regra

| Regra | Teste(s) que a especificam | Commit vermelho (`test:`) | Commit verde (`feat:`/`fix:`) | Refatoração posterior |
|---|---|---|---|---|
| RN-01 | Todos os métodos da `IdentificadorCompradorTest` | `4650613`, `3ce7bfa` | `466b43a`, `c7e0277` | — |
| RN-02 | `skuAceitaValorValido`, `skuRejeitaValorComMenosDeTresLetras`; `quantidadeAceitaValorValido`, `quantidadeRejeitaValorNegativo`; `listaRejeitaMapaNulo`, `listaRejeitaMapaVazio`, `listaRejeitaMapaComMaisDeVinteItens`, `listaRejeitaChaveNula`, `listaRejeitaValorNulo`, `listaRejeitaSkuInvalido` e `listaRejeitaQuantidadeInvalida` em `ListaComprasTest` | `5cf365b`, `04f29d6`, `dd0a424`, `9cc9032`, `ad48451`, `d651c0e`, `09fbb26`, `93e7ca7`, `0090634`, `8a4ec44`, `f36215d` | `273bf90`, `2ca115e`, `4dfb600`, `691f94d`, `aec7cbd`, `81007be`, `3fd78e3`, `4d85b2d`, `aabd18f`, `902f1fe`, `d867461` | `83cb414`, `b956ac7` |
| RN-03 | | | | |
| RN-04 | | | | |
| RN-05 | | | | |
| RN-06 | | | | |
| RN-07 | | | | |
| RN-08 | | | | |
| RN-09 | | | | |
| RN-10 | | | | |
| RN-11 | | | | |
| RN-12 | | | | |

## 4. Defesas: técnica, lugar, ataque e teste

| Técnica defensiva | Onde foi aplicada | Problema que evita | Teste que ataca a defesa | Custo / efeito colateral |
|---|---|---|---|---|
| Barricada | `ListaCompras.validar( )` | Impede que mapa ou itens inválidos sigam para o restante do sistema | Testes de `ListaComprasTest`, `SkuValidoTest` e `QuantidadeValidaTest` | |
| Fail fast / pré-condição | `validarEstrutura()` e `validarItens()` em [ListaCompras](src/main/java/supercompras/ListaCompras.java) | Rejeita imediatamente mapa inválido | Testes de `ListaComprasTest` | |
| Asserção | | | | |
| Exceção com contexto | | | | |
| Cópia defensiva / imutabilidade | | | | |
| `try-with-resources` | | | | |
| Consulta parametrizada | | | | |
| Log seguro | | | | |
| Tipos fortes | Tipo Comprador, criado em [Comprador.java](src/main/java/supercompras/Comprador.java), tipo Sku em [Sku.Java](src/main/java/supercompras/Sku.java) e tipo Quantidade em [Quantidade.java](src/main/java/supercompras/Quantidade.java) | Torna estados inválidos dos atributos irrepresentáveis | Testes da classe `IdentificadorCompradorTest` | Uma nova classe para representar o tipo |

## 5. Onde NÃO aplicamos defesa (e por quê)

_Defesa em excesso também é defeito. Cite pelo menos três lugares onde o grupo decidiu **não** validar ou **não** capturar algo, com a justificativa._

## 6. Decisões difíceis e divergências do grupo

_Pelo menos duas decisões em que houve discordância, as alternativas e o critério usado._

## 7. Limitações conhecidas

_O que o sistema ainda não protege. Honestidade vale ponto na defesa._

## 8. Quem fez o quê

| Integrante | Principais contribuições (commits, testes, partes do código) |
|---|---|
| João (@JoaoComTil) | `.gitignore` e permissão dos scripts (`38122bb`); dublês `MercadoFalso` e `RepositorioEmMemoria` (`1d692d6`); testes de caracterização (`9f146fa`, `623d14e`); separação do `fecharRodada` em cinco extrações (`35b71c9`, `52cc45d`, `97ce31d`, `f4b7846`, `47b0999`); `docs/extracoes-de-metodo.md` (`1e18af8`) |
| [Matheus Henrick](https://github.com/MatheusHenrickSantos) | Implementação da RN-01 por tipos fortes: criação do record `Comprador` e validação do identificador em `Comprador.java` (`466b43a`, `c7e0277`); testes de aceitação e rejeição em `IdentificadorCompradorTest` (`4650613`, `3ce7bfa`, `55d969d`, `6f1408b`, `1d97e0f`, `09e20b9`, `d053187`) |
| [Matheus Henrick](https://github.com/MatheusHenrickSantos) | Implementação de parte da RN-02: criação dos tipos fortes `Sku` e `Quantidade` (`273bf90`, `4dfb600`); validação dos formatos e intervalos (`2ca115e`, `691f94d`); criação de `ListaCompras` e validação de mapa nulo, vazio, tamanho máximo e itens (`aec7cbd`, `81007be`, `3fd78e3`, `4d85b2d`, `aabd18f`, `902f1fe`, `d867461`, `83cb414`); testes em `SkuValidoTest`, `QuantidadeValidaTest` e `ListaComprasTest` |

