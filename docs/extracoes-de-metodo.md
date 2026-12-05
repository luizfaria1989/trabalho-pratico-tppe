# Separação do `fecharRodada()` em métodos

Este documento registra **todas** as extrações de método feitas no
`SistemaCompras.fecharRodada()` do legado: o que foi extraído, por que o
comportamento é o mesmo, quais *smells* ficaram de propósito e qual teste
protege cada passo.

## Objetivo e regras seguidas

No legado, o `fecharRodada()` tinha ~90 linhas fazendo seis etapas seguidas:
agrupar, cotar, comprar, pedir frete, dividir e salvar. Com quatro duplas
mexendo nele ao mesmo tempo, todo mundo editaria as mesmas linhas e as mesmas
variáveis locais. Por isso a separação foi feita **uma vez só, antes de
dividir o trabalho**, com estas regras:

1. **Testes de caracterização antes de mexer no código.** Eles registram o que
   o legado faz hoje, bugs incluídos.
2. **Uma extração por commit `refactor:`**, com os testes verdes depois de cada
   uma.
3. **Só mover código, nunca consertar.** Nenhum *smell* e nenhum bug de regra
   de negócio foi corrigido aqui. As correções são das duplas donas de cada
   regra, com TDD (`test:` antes de `feat:`/`fix:`).
4. **Commits `refactor:` não alteram testes.**

## Rede de segurança

| Commit | O que entrou |
|---|---|
| `1d692d6` | Dublês `MercadoFalso` e `RepositorioEmMemoria` (em `src/test/java/supercompras`) |
| `9f146fa` | `CaracterizacaoReceberListaTest` (5 testes) |
| `623d14e` | `CaracterizacaoFecharRodadaTest` (27 testes) |

O teste mais importante para a separação é o
`legadoChamaOsMercadosEORepositorioNestaOrdem`. Os dublês anotam cada chamada
numa lista compartilhada, e o teste fixa a ordem exata:

```
cotar:M, comprar:M, nome:M, frete:M, nome:M, salvar:ana, nome:M, salvar:bia
```

Qualquer extração que mude a ordem das chamadas (por exemplo, pedir o frete
antes da compra) quebra esse teste.

### A rede foi testada

Depois das extrações, cada um dos erros abaixo foi introduzido de propósito no
código, um de cada vez, e a suíte foi rodada. **Os 11 foram pegos**:

| Erro introduzido | Testes que falharam |
|---|---:|
| Pedir o frete antes da compra | 3 |
| Montar todos os pedidos e só depois salvar | 2 |
| `catch (Exception)` no lugar de `catch (Throwable)` na cotação | 1 |
| `<=` no lugar de `<` na escolha do vencedor (empate) | 1 |
| Entregar uma cópia do lote para `comprar` | 1 |
| Entregar uma cópia dos preços para `comprar` | 2 |
| `listas.clear()` antes de dividir | 18 |
| Guardar `nome()` numa variável em vez de chamar a cada pedido | 3 |
| Deixar de engolir a falha do frete | 2 |
| Cotar o mesmo mercado duas vezes | 4 |
| Apagar o `contador++` (código morto, mas observável) | 1 |

Também foi conferido que **nenhuma linha do legado foi apagada ou alterada**:
ordenando as linhas do arquivo antes e depois (ignorando a indentação), todas
as linhas originais continuam presentes, inclusive os comentários, que ficaram
no `fecharRodada()` acima de cada chamada. O que mudou foi só a posição do
código e as linhas novas (assinaturas, chamadas, `return` e o record).

## Como ficou

```java
public ResultadoRodada fecharRodada() {
    contador++;
    // junta todas as listas
    Map<String, Integer> lote = agruparLote();
    // pede cotacao pra todo mundo
    Cotacao cotacao = cotarMercados(lote);
    Mercado vencedor = cotacao.vencedor();
    Map<String, BigDecimal> melhorPrecos = cotacao.melhorPrecos();
    // compra
    String protocolo = comprarNoVencedor(vencedor, lote, melhorPrecos);
    ResultadoRodada r = new ResultadoRodada();
    r.mercadoVencedor = vencedor.nome();
    r.protocolo = protocolo;
    BigDecimal freteLote = pedirFrete(vencedor, lote);
    // divide entre os compradores
    double totalLote = fracionarESalvar(r, vencedor, protocolo, melhorPrecos, freteLote);
    r.totalLote = BigDecimal.valueOf(Math.round(totalLote * 100) / 100.0);
    listas.clear();
    return r;
}
```

Ficaram de propósito no `fecharRodada()`: o `contador++` (estado estático e
código morto, fixado por `legadoContadorEstaticoAumentaUmaVezPorRodada`), a montagem do `ResultadoRodada` pelos campos públicos, o
arredondamento do `totalLote` em `double` e o `listas.clear()`. Eles são
encerramento da rodada e formato do resultado, e serão corrigidos pela dupla
**Rodada e banco** (RN-10) e pela dupla **Divisão** (RN-09).

## Resumo das extrações

| # | Método extraído | Refatoração (catálogo) | Dupla dona | Commit |
|---|---|---|---|---|
| 1 | `agruparLote()` | Extrair Método (*Extract Function*) | Cotação e compra (RN-03) | `35b71c9` |
| 2 | `cotarMercados(lote)` + record `Cotacao` | Extrair Método (*Extract Function*) | Cotação e compra (RN-04 a RN-06) | `52cc45d` |
| 3 | `comprarNoVencedor(vencedor, lote, melhorPrecos)` | Extrair Método (*Extract Function*) | Cotação e compra (RN-08) | `97ce31d` |
| 4 | `pedirFrete(vencedor, lote)` | Extrair Método (*Extract Function*) | Cotação e compra (RN-04, RN-05) | `f4b7846` |
| 5 | `fracionarESalvar(r, vencedor, protocolo, melhorPrecos, freteLote)` | Extrair Método (*Extract Function*) | Divisão (RN-07, RN-09) e Rodada e banco (RN-10) | `47b0999` |

> **Nota (dezembro/2026).** Estas cinco extrações descrevem o estado do código
> logo após a refatoração estrutural, e duas delas não existem mais:
>
> - **`comprarNoVencedor` (#3)** foi substituído por `comprarComFailOver` no TDD
>   da RN-08 (`385e5ce`), que percorre todas as cotações da mais barata para a
>   mais cara em vez de comprar só na primeira.
> - **`pedirFrete` (#4)** foi absorvido por `cotarMercados` no TDD da RN-05
>   (`bef6a2a`): o frete passou a ser pedido durante a cotação, para entrar no
>   total que escolhe o mercado, e guardado no `record Cotacao`.
>
> A rede de proteção citada na linha #2 também mudou: os testes
> `legadoEscolheOMenorTotalDosItensIgnorandoOFrete` e
> `legadoEmEmpateVenceOPrimeiroDaLista` foram removidos nos commits que
> corrigiram os defeitos que eles documentavam, e hoje o papel deles é cumprido
> por `oFreteEntraNaEscolhaDoMercado` e `emEmpateVenceOMercadoDeMenorNome`, em
> `CotacaoECompraTest`. O mesmo vale para a linha #3, cuja proteção
> `legadoNaoFazFailOverEAceitaCompraQueFalhouComProtocoloNulo` deu lugar a
> `quandoACompraFalhaTentaOProximoMercado` e
> `protocoloEmBrancoContaComoCompraRecusada`.
>
> Depois disso, `cotarMercados` passou por mais duas extrações, documentadas no
> `RELATORIO.md`: `totalDosItens` (`b1d1ab3`) e `cotarMercado` devolvendo
> `Optional<Cotacao>` (`dfdc109`).

---

## 1. `agruparLote()` (`35b71c9`)

**O que é:** o laço que soma, por SKU, as quantidades de todas as listas
pendentes num `TreeMap`.

**Assinatura:** `private Map<String, Integer> agruparLote()`

- **Entrada:** nenhuma. Lê o campo `listas`, como o código original.
- **Saída:** o lote.

**Por que o comportamento é o mesmo:** o corpo foi movido sem alteração. O
método cria o mesmo `TreeMap` e o devolve; o `fecharRodada()` passa essa
mesma instância para a cotação e para a compra, como antes.

**Smells mantidos de propósito:**
- O lote continua **mutável** e vai direto para o mercado (a RN-03 exige mapa
  imutável).
- `containsKey` + `get` + `put` em vez de `Map.merge`.
- Nomes de uma letra (`c`, `l`).

**Testes que protegem:** `legadoSomaAsQuantidadesDeTodasAsListasNoLote`,
`legadoEntregaOMesmoLoteMutavelParaCotacaoECompra`,
`legadoGuardaOMapaDoChamadorSemCopia`.

## 2. `cotarMercados(lote)` e o record `Cotacao` (`52cc45d`)

**O que é:** o laço que pede a cotação a cada mercado, calcula o total de cada
um e escolhe o de menor total.

**Assinatura:** `private Cotacao cotarMercados(Map<String, Integer> lote)`

- **Entrada:** o lote. Lê o campo `mercados`.
- **Saída:** um `Cotacao(vencedor, melhorPrecos)`.

**Por que um record novo:** o trecho produz **dois** valores que o resto do
método usa (o mercado vencedor e o mapa de preços dele), e um método Java
devolve um só. As alternativas eram piores:

| Alternativa | Problema |
|---|---|
| Guardar o vencedor e os preços em campos da classe | Cria um smell novo (*Temporary Field*) e estado compartilhado entre rodadas |
| Um método para o vencedor e outro para os preços | Chamaria `cotarPrecosUnitarios` duas vezes por mercado: muda o comportamento (o teste `legadoCotaCadaMercadoUmaUnicaVez` pega) |
| Devolver só o vencedor e pedir os preços de novo | Mesmo problema: uma chamada a mais ao mercado, que pode responder outra coisa |

O `Cotacao` é um `private record` dentro do `SistemaCompras`: não aparece
fora da classe e não mexe no contrato. Os dois campos continuam podendo ser
`null` (nenhum mercado válido), exatamente como as variáveis locais do legado.

**Por que o comportamento é o mesmo:** o laço foi movido sem alteração; o
`melhorTotal` virou variável local do método novo, já que só ele usa.

**Smells mantidos de propósito:**
- `double` para dinheiro e o **número mágico** `999999999` como "infinito".
- `total += 0` para SKU ausente: o mercado **sem** o produto fica mais barato.
- **Comentário que mente:** `// frete a gente soma depois` (o frete nunca entra
  na escolha).
- `catch (Throwable)`, que engole até `Error`, e `m.nome()` chamado dentro do
  `catch`.
- `System.out` como log.
- `null` como sinal de "nenhum vencedor".
- Empate decidido pela ordem da lista (`<`), e não pelo menor `nome()`.

**Testes que protegem:** `legadoEscolheOMenorTotalDosItensIgnorandoOFrete`,
`legadoEmEmpateVenceOPrimeiroDaLista`,
`legadoSkuAusenteValeZeroEOMercadoSemOItemVenceEDepoisQuebra`,
`legadoDesqualificaMercadoQueLancaExcecaoNaCotacao`,
`legadoEngoleErrorDaCotacao`, `legadoDesqualificaMercadoComCotacaoNula`,
`legadoSemNenhumaCotacaoValidaLancaNullPointerException`,
`legadoCotaCadaMercadoUmaUnicaVez`,
`legadoChamaNomeDoMercadoQueFalhaNaCotacao`,
`legadoMercadoQueAlteraOsPrecosNaCompraMudaOValorDoPedido`.

## 3. `comprarNoVencedor(vencedor, lote, melhorPrecos)` (`97ce31d`)

**O que é:** a chamada a `comprar` no mercado vencedor.

**Assinatura:** `private String comprarNoVencedor(Mercado vencedor, Map<String, Integer> lote, Map<String, BigDecimal> melhorPrecos)`

- **Saída:** o protocolo, ou `null` se a compra falhou.

**Por que o comportamento é o mesmo:** o `try`/`catch` foi movido sem
alteração. Um detalhe sutil foi preservado: se não há vencedor, o
`vencedor.comprar(...)` lança `NullPointerException`, que é **engolida** por
este `catch (Exception)`; o erro só estoura logo depois, em `vencedor.nome()`,
no `fecharRodada()`. Isso continua igual.

**Smells mantidos de propósito:**
- Exceção engolida com `printStackTrace()`.
- `null` como sinal de "compra falhou", e a rodada segue com protocolo `null`.
- Sem *fail-over* para o próximo mercado (RN-08).
- O lote e os preços vão mutáveis e sem cópia para o mercado.

**Testes que protegem:**
`legadoNaoFazFailOverEAceitaCompraQueFalhouComProtocoloNulo`,
`legadoAceitaProtocoloEmBranco`,
`legadoCompraComOMesmoMapaDePrecosDevolvidoPeloMercado`,
`legadoMercadoQueAlteraOsPrecosNaCompraMudaOValorDoPedido`,
`legadoSemNenhumaCotacaoValidaLancaNullPointerException`,
`legadoChamaOsMercadosEORepositorioNestaOrdem`.

## 4. `pedirFrete(vencedor, lote)` (`f4b7846`)

**O que é:** a chamada a `frete` no mercado vencedor.

**Assinatura:** `private BigDecimal pedirFrete(Mercado vencedor, Map<String, Integer> lote)`

- **Saída:** o frete, ou `null` se a chamada falhou.

**Por que o comportamento é o mesmo:** o `try`/`catch` foi movido sem
alteração, e a chamada continua **no mesmo ponto** do `fecharRodada()`: depois
da compra e depois de `vencedor.nome()`. Trocar essa ordem seria tentador
("o frete devia vir antes da compra"), mas isso é correção de regra (RN-04),
não refatoração.

**Smells mantidos de propósito:**
- `catch (Exception e) {}` vazio: a falha é engolida e vira `null`, que depois
  estoura como `NullPointerException` na divisão.
- O frete é pedido **depois** da compra, então não participa da escolha.

**Testes que protegem:** `legadoChamaOsMercadosEORepositorioNestaOrdem`,
`legadoFalhaNoFreteAconteceDepoisDaCompra`,
`legadoEngoleFalhaNoFreteEDepoisQuebraComNullPointerException`.

## 5. `fracionarESalvar(r, vencedor, protocolo, melhorPrecos, freteLote)` (`47b0999`)

**O que é:** o laço que, para cada comprador, monta o `Pedido`, calcula os
valores, adiciona ao resultado e salva no repositório.

**Assinatura:** `private double fracionarESalvar(ResultadoRodada r, Mercado vencedor, String protocolo, Map<String, BigDecimal> melhorPrecos, BigDecimal freteLote)`

- **Saída:** o `totalLote` em `double`, que o `fecharRodada()` continua
  arredondando do mesmo jeito.

**Por que montar e salvar continuam juntos:** no legado, cada pedido é
**salvo antes de o próximo ser montado**. Separar em `fracionar()` e
`salvarPedidos()` mudaria o que acontece quando o repositório falha: o pedido
seguinte seria montado (e `nome()` chamado mais uma vez) antes da exceção. O
teste `legadoSalvaCadaPedidoAntesDeMontarOProximo` existe exatamente para
pegar isso. A separação fica para as duplas Divisão e Rodada e banco, quando
elas corrigirem a RN-07 e a RN-10 com TDD.

**Smells mantidos de propósito:**
- `double` para dinheiro e `Math.round(x * 100) / 100.0` duplicado.
- Frete dividido em partes iguais (`freteLote / listas.size()`), e não
  proporcional ao subtotal.
- Setters no `Pedido` e `setItens(l)` com o mapa do comprador sem cópia.
- `r.pedidos` (campo público) alterado de fora do `ResultadoRodada`.
- `vencedor.nome()` chamado de novo a cada pedido.
- Pedidos na ordem de chegada, não ordenados por comprador.

**Smells que a extração deixa visíveis** (para o relatório):
- **Lista longa de parâmetros** (*Long Parameter List*): cinco parâmetros.
  É o sinal de que esse trecho depende de quase tudo e de que um objeto
  (por exemplo, a compra confirmada) está faltando.
- O **"E" no nome** denuncia duas responsabilidades (dividir e persistir).
- Continua sendo o **método mais longo** da classe.

**Testes que protegem:**
`legadoCalculaOsValoresEmDoubleEDivideOFreteEmPartesIguais`,
`legadoPerdeCentavosNosArredondamentos`,
`legadoDevolveOsPedidosNaOrdemDeChegada`,
`legadoExpoeAsColecoesInternasSemProtecao`,
`legadoSalvaCadaPedidoAntesDeMontarOProximo`,
`legadoCompraDeNovoSeOSalvamentoFalhou`,
`legadoSkuAusenteValeZeroEOMercadoSemOItemVenceEDepoisQuebra`.

---

## O que **não** foi feito aqui (fica para as duplas)

- `receberLista()` não foi tocado: ele já era um método separado (dupla
  **Entrada**, RN-01 e RN-02).
- `PedidoRepositorioJdbc` não foi tocado (dupla **Rodada e banco**, RN-11 e
  RN-12).
- `Pedido` e `ResultadoRodada` continuam com setters e campos públicos.
- O `fracionarESalvar` é de **duas** duplas: a Divisão (montar os pedidos) e
  a Rodada e banco (salvar). Elas precisam combinar quem separa a montagem do
  salvamento primeiro, com teste antes, para não mexerem no mesmo método ao
  mesmo tempo.
- Nenhum bug foi corrigido. Quando uma dupla corrigir uma regra, o teste de
  caracterização correspondente muda num commit `test:` ou `fix:`, **nunca**
  num `refactor:`.

## Como conferir

```
./test.sh                    # 33 testes, todos verdes
git log --oneline            # um commit refactor: por extração
git show 35b71c9             # cada extração isolada
```