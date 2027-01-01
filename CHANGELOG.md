# Notas de versão

## A lancar

### IbsCbsUtil: transicao de 2027

- **`calculaVnfTot`**: IBS, CBS, IS e a monofasia so entram no `vNFTot` a partir de **01/03/2027**, pela
  data do `dhEmi`. Antes somavam desde 01/01/2027. A cobranca foi adiada (Ato Conjunto RFB/CGIBS 30/2026)
  e a NT 2025.002-RTC v1.62 diz que ate 28/02/2027 IBS e CBS nao compoem o valor a pagar; somados, o
  `vNFTot` passa do pagamento e a regra YA03-10 rejeita a NFC-e com 865.
- **Aliquotas padrao pela data de emissao**: ate 2026, CBS 0,9, IBS UF 0,1 e IBS Mun 0; de 2027 em diante,
  CBS 10,4, IBS UF 0,05 e IBS Mun 0,05 (Ato Conjunto RFB/CGIBS 29/2026). Antes saiam sempre as de 2026.
  **Quem nao informa as aliquotas passa a destacar as de 2027**; a informada pelos setters continua
  prevalecendo. As de 2028 dependem de ato proprio. Vale para cada aliquota em separado: quem informava so a
  UF e a CBS passa a destacar IBS Mun 0,05, antes 0. Para manter as de 2026 ate 28/02/2027, informe as tres,
  com `setpAliqIbsMun(BigDecimal.ZERO)`.
- `setAnoEmissao(2027)` nao diz o mes e conta como depois de 01/03/2027: para nota de janeiro ou fevereiro,
  use `setDhEmi` ou os construtores que recebem o `dhEmi` ou a `infNFe`.
- A monofasia nao muda: a CBS continua ad rem desde 01/01/2027, que a SEFAZ aceita.

### IbsCbsUtil: compra governamental

- **O tributo vai para o ente que compra** (`setTpEnteGov`), nas notas de 01/03/2027 a 2028 (LC 214/2025,
  art. 473; NT 2025.002-RTC, UB18-20, UB37-20 e UB56-20 Excecao 6):
  - Uniao (1): IBS zerado e `pCBS` com a soma das tres aliquotas, 10,5 em 2027;
  - Estado (2) e Distrito Federal (3): `pIBSUF` com a soma do IBS, 0,1, e `pIBSMun` zerado;
  - Municipio (4): `pIBSMun` com a soma do IBS, 0,1, e `pIBSUF` zerado.

  **Informe as aliquotas normais, sem somar antes.** Consorcio publico (5) e Comite Gestor (6) so tem o redutor.
- **`setPRedutorCompraGov` passa a ter efeito**: o redutor (39,7 em 2027) entra no `pAliqEfet` e no
  `gTribCompraGov`, e o `gRed` sai em toda compra governamental, como a NT exige. Antes o valor era
  ignorado; **quem ja reduzia a aliquota por fora deve passar a informar a aliquota cheia**. Redutor fora do
  formato, como `39,7` com virgula, lanca `NfeException`.
- Basta o `setTpEnteGov` para tratar a operacao como compra governamental; o `IndCompraGov` da tabela, que a
  SEFAZ nao publica, continua valendo.

### IbsCbsUtil: devolucao, complementar e retornos

- **Novo `setDhEmiReferenciada(infNFe, dhEmiReferenciada)`**: a tributacao repete a da nota de origem, e nao a
  do dia. Vale para `finNFe` 2 e 4, `tpNFCredito` 01, 03, 04 e 06 e `tpNFDebito` 04 e 09, que a NT 2025.002-RTC
  dispensa da aliquota vigente; nas demais finalidades a data e ignorada. Seguem a nota de origem as aliquotas
  padrao, a destinacao da compra governamental e a modalidade da CBS monofasica (esta so nos casos de UB95a-20
  e UB100-10). **Sem essa chamada, devolver em 2027 uma venda de 2026 destaca CBS de 10,4 em vez de 0,9.**
- O `calculaVnfTot` continua pela data da propria nota, como na VB01-10.

### IbsCbsUtil: total do item (vItem)

- **Novo `calculaVItem(det, ibsCbs)`**: o valor total do item pelas regras VB01-10 e, no faturamento direto de
  veiculo novo, VB01-20. Chame depois de preencher todos os impostos do item e grave com `det.setVItem`. IBS,
  CBS, IS e a monofasia so entram de 01/03/2027 em diante, como no `calculaVnfTot`.
- O `vItem` passa a ser obrigatorio (1137), e o `vNFTot` a ser a soma dos `vItem` (1094), em 29/03/2027 na
  homologacao e em 26/04/2027 na producao.
- Item com `indTot` 0 entra sem o `vProd`, que tambem nao compoe o total da nota. A NT nao trata esse caso.
- `XmlImpostoUtil` ganha `getVICMSST`, `getVFCPST`, `getVICMSMonoReten`, `getVICMSDesonDeduzido`, `getVIPI`,
  `getVPISSTSomado` e `getVCOFINSSTSomado`.

### IbsCbsUtil: totais e precisao

- O total do credito presumido (`gIBS/vCredPres` e `gCBS/vCredPres`) passa a ser a soma dos itens. Saia sempre
  0.00, o que a SEFAZ rejeita com 1086 e 1087.
- O total do estorno de credito soma os valores ja arredondados dos itens (rejeicoes 1176 e 1177).
- O `gTribRegular` aplica a reducao do cClassTrib regular; antes informava a aliquota cheia.
- Aliquota com 4 casas decimais deixa de ser arredondada para 3 no calculo do imposto, inclusive na monofasia
  ad valorem e no credito presumido.

## 4.3.4

Versao **4.3.4**. Quebra a compilacao em um ponto que vem do Schema: ver a QUEBRA DE COMPILACAO
da primeira secao.

### Schemas: PL 010i v1.03

- Schemas atualizados para o **PL 010i v1.03**: `leiauteNFe_v4.00`, `DFeTiposBasicos_v1.00` e
  `e110001_v1.00`. Os demais arquivos do pacote vieram iguais aos do v1.02. `schemas.zip` regerado.
- `cIdentProd` (LC03, no `identProd` do item) passa a aceitar ate 500 ocorrencias.
- O total `vBCIBSCBS` (W35) passa a facultativo no Schema, como a NT 2025.002-RTC v1.60 ja dizia. O
  `IbsCbsUtil` continua informando o campo, com 0.00 quando nao ha base.
- O cancelamento de evento (110001) volta a aceitar o **110300** (Vinculacao do Pagamento).
- **NT 2025.002-RTC v1.61**: so altera e remove regras de validacao, nao pede leiaute.
- **QUEBRA DE COMPILACAO** (vinda do Schema): `TNFe.InfNFe.Det.Prod.IdentProd.getCIdentProd()` passa a
  devolver `List<String>` e o `setCIdentProd` deixa de existir (use `getCIdentProd().add(...)`).

### DANFE NF-e: unidade tributavel

- Quando a unidade tributavel (`uTrib`) e diferente da comercial (`uCom`), ou o `vUnTrib` do
  `vUnCom`, o item imprime tambem `qTrib`, `[uTrib TRIB.]` e `vUnTrib`, abaixo dos valores
  comerciais nas colunas QTD/UN e VLR UNIT. E o caso da exportacao, conferida na fronteira pela
  unidade tributavel. Com as duas iguais o item sai como antes. So no DANFE A4.
- `uTrib`, `qTrib` e `vUnTrib` ficam disponiveis nos itens do `DanfeV2DTO`, e
  `fmt.unidadeTributavelDiferente(item)` para quem usa template proprio.
- Valor unitario com mais de 10 caracteres passa a sair de fato em fonte menor: a regra de CSS
  existia, mas perdia para a da celula.

### Assinatura: certificado trocado entre empresas

- Em assinaturas simultaneas com certificados diferentes, o XML de uma empresa podia sair assinado
  com a chave ou o certificado de outra (rejeicoes 213 e 297). O `Assinar` guardava os dois em campos
  estaticos; agora sao locais a cada chamada. A API publica e o XML nao mudam (issue 380, PR 381).
- A conexao com a SEFAZ e outro ponto: quem emite para mais de uma empresa no mesmo processo precisa
  do modo multithreading do `Certificado`, porque sem ele o certificado do SSL vale para o processo.

### NF-e com DANFE Simplificado Tipo 2: QR Code

- `NFCeUtil.montaInfNFeSupl(config, nfe)` (novo) monta o `infNFeSupl` da NFC-e e da NF-e com `tpImp=6`
  a partir do proprio XML: QR Code v3 on-line ou, com `tpEmis=9`, o off-line assinado (PR 379).
- `WebServiceUtil.getUrl` com `DocumentoEnum.NFE` passa a devolver `URL_QRCODE` e `URL_CONSULTANFCE`,
  com as URLs da NFC-e da UF (NT 2026.002, ZX02-20). Antes lancava `NfeException`.
- No QR Code off-line, destinatario estrangeiro sai com tipo 3 e identificacao vazia (NT 2026.003).

Versao **4.3.3**. Quebra a compilacao em dois pontos que vem do Schema: ver a QUEBRA DE COMPILACAO
da primeira secao.

### Schemas: PL 010i v1.02

- Schemas atualizados para o **PL 010i v1.02**: `leiauteNFe_v4.00`, `DFeTiposBasicos_v1.00`,
  `tiposBasico_v1.03` e os eventos `e110001`, `e112110`, `e112120`, `e112130`, `e112140`,
  `e112150`, `e211110`, `e211124`, `e211128`, `e211130`, `e211140`, `e211150`, `e212110`,
  `e212120`, `e412120` e `e412130`, mais os novos `e211122`, `e211134`, `e412150` e `e412154`.
  `nfe_v4.00`, `tiposBasico_v4.00` e `xmldsig-core-schema_v1.01` vieram iguais. O `e112120` deixa
  de ter o espaco no nome (`e112120_v1.00 .xsd` virou `e112120_v1.00.xsd`). `schemas.zip` regerado.
- **NT 2025.002-RTC v1.60** (schema com implantacao ate 07/12/2026, segundo a NT): entram no leiaute
  `emit/gIdentificacaoAdicional` (C23), `dest/gIdentificacaoAdicional` (E21), `gContranotaPR`
  com `cIndOpCN` (C26), `cCIBObra` (E20), `nDPI` (I07), `identProd` (LC01, no grupo do
  veiculo), as opcoes 2 e 3 do `indBemMovelUsado` (I17c), `tpNFDebito` 09 (retorno por recusa
  parcial), `DFeReferenciado` com ate 99 ocorrencias e `indRefPerda` (VC04), e o grupo
  `gPagAntecipado`/`gRefNFe` no item (VD01/VD02). Nos tipos basicos: `gRedBC` (UB16a),
  `indTransicao408` (UB56a), `competApur` no `gTransfCred` (UB106a, obrigatorio), `xDecPag`
  (UB122a) e o tipo `TEstornoCred_NFe` com `dPerda` (UB118a). Classes novas `TEstornoCredNFe` e
  `TIdentificacaoAdicional`.
- A NT diz que o `gPagAntecipado` do cabecalho (BC) foi movido para o item (VD) e que o total
  `vBCIBSCBS` (W35) passa a facultativo, mas o PL 010i mantem o grupo no `ide` e o `vBCIBSCBS`
  obrigatorio. A biblioteca segue o Schema. As regras de validacao novas (2027) nao pedem leiaute.
- **NT 2026.011 (Eventos RTC)**, que tira os eventos da NT 2025.002: entram os da primeira fase,
  **211122** (Apropriacao de credito de CBS de bens recebidos em devolucao de vendas anteriores
  a 2027), **211134** (Aceite de credito na apuracao por emissao de nota de debito), **412150** e
  **412154** (Apresentacao e Conclusao do Desembaraco Fiscal em area incentivada, do Fisco), com
  as classes `DetEvento211122`, `DetEvento211134`, `DetEvento412150` e `DetEvento412154` e as
  constantes em `EventosEnum`. Os demais eventos da NT (112124, 112160, 211114, 211118, 211144,
  211154, 211158, 211170, 211180 e 211190, producao prevista para 05/04/2027) nao tem Schema
  no PL 010i e ficam sem implementacao.
- **211122 vai para o Ambiente Nacional**, nao para a SVRS: `Nfe.eventoGenerico` passa a enviar
  esse evento, e o cancelamento 110001 dele, ao Ambiente Nacional (`ServicosEnum.EVENTO_GENERICO_AN`),
  e `EventoGenericoUtil.montaEvento` preenche o `cOrgao` com 91. Lote que mistura os dois
  ambientes e recusado com `NfeException`: a NT orienta enviar um evento por vez.
- O cancelamento de evento (110001) so aceita os codigos da NT 2026.011: 112120, 112124, 112130,
  112140, 112160, 211122, 211124, 211130, 211158, 211170, 211190, 412150 e 412154. Sairam, entre
  outros, 110300, 112110, 112150, 211110, 211128, 211140, 211150, 212110, 212120 e 412140.
  `e112110` passa a aceitar `tpAutor` 2 (destinatario); `e211110` usa os tipos `TcCredPres` e
  `TDec_1302`. `EventosEnum.DESTINACAO_CONSUMO_PESSOAL` (211120, eliminado na NT 2025.002 v1.40)
  fica `@Deprecated`.
- `IbsCbsUtil`: o `gTransfCred` sai com o `competApur` informado em `setCompetApur` (obrigatorio no
  PL 010i) e o `gEstornoCred` da NF-e e montado como `TEstornoCredNFe`.
- O `regenerate-jaxb.ps1` passa a gerar os quatro eventos novos.
- **QUEBRA DE COMPILACAO** (vinda do Schema): `TNFe.InfNFe.Det.getDFeReferenciado()` passa a
  devolver `List<DFeReferenciado>` e o `setDFeReferenciado` deixa de existir (use
  `getDFeReferenciado().add(...)`); `TTribNFe.getGEstornoCred()`/`setGEstornoCred` passam de
  `TEstornoCred` para `TEstornoCredNFe` (mesmos campos, mais o `dPerda`). O `TEstornoCred` segue
  nos outros documentos.

### DANFE NF-e: NT 2026.010 v1.10

- **VALOR TOTAL DA NOTA** passa a ser o `vNFTot` (W60) quando ele vem no XML, como manda o item
  4.11; sem ele, continua o `vNF`. `DanfeV2DTO` ganha `getVNFTot()` e `getValorTotalNota()`.
- O modelo de referencia da v1.10 nao muda o quadro do DANFE A4 da biblioteca. A regra
  transitoria dos itens 4.8 a 4.10 (valor unitario, total do item, frete, seguro, desconto e
  outras despesas "comerciais", com IBS/CBS/IS, podendo divergir do XML) nao tem campo no XML: o
  template padrao imprime `vUnCom`, `vProd`, `vFrete`, `vSeg`, `vDesc` e `vOutro`. Quem precisar
  imprimir outro valor usa template proprio; a NT sugere explicar a diferenca no `infAdFisco`.

### DANFE em bobina (NFC-e e Simplificado Tipo 2): margem lateral

- **A impressora termica cortava a primeira letra de cada linha.** A bobina de 80 mm so e
  impressa nos 72 mm do meio (a de 58 mm, nos 48 mm), e o template deixava 3 mm de margem. A
  margem lateral passa a 5 mm, o que deixa 1 mm de folga de cada lado em 80 mm e cobre tambem o
  driver que declara o papel com a largura da faixa impressa. Fica configuravel em
  `ImpressaoDanfeV2DTO.setMargemLateralMm` (minimo 2 mm, da NT 2026.003). Abaixo de 72 mm a
  chave de acesso passa a 4,7 pt para continuar numa linha, tambem no papel de 56 mm (o minimo).

### Outros

- **DANFE v2: margem de cima da 2a folha em diante.** O cabecalho repetido nas folhas seguintes
  (cerca de 44 mm) saia encostado na borda do papel, porque a margem de cima dessas folhas tinha
  43 mm; impressoras com area nao imprimivel cortavam o topo. A margem passa a 51 mm, deixando os
  mesmos 7 mm das outras margens. A 1a folha nao muda; nas seguintes cabem um pouco menos de itens.
- **Consulta cadastro: `ServicosEnum.CONSULTA_CADASTRO` apontava para um schema que nao existe.**
  O `ConsCad_v4.00.xsd` nunca existiu (a consulta cadastro e a versao 2.00): `Validar` com esse
  servico dava "Schema Nfe nao Localizado". Passa a `consCad_v2.00.xsd`. Teste novo confere que todo
  XSD do `ServicosEnum` existe na pasta `schemas`, com o nome exato.

Versao **4.3.2**. Quebra a compatibilidade da impressao: ver a primeira secao e o `MIGRATION.md`.

### Impressao: Jasper removido, Thymeleaf passa a ser a impressao oficial

- **Quebra de compatibilidade.** Saem `ImpressaoNfeUtil`, `ImpressaoDTO`, `JasperNFeEnum`, os
  `.jrxml`/`.jasper` (DANFE da NF-e e sua fatura, DANFE NFC-e e CC-e) e as dependencias
  `jasperreports`, `jasperreports-fonts` e `barbecue`. De `ConstantesImpressaoNfeUtil` ficam so
  `PATH_LOGO_NFE` e `PATH_LOGO_NFCE`. Troca de cada chamada no `MIGRATION.md`; quem tem `.jasper`
  proprio pode ficar na 4.3.1 ate refazer o leiaute.
- **DANFE NFC-e** em Thymeleaf: `ImpressaoDanfeV2Util.impressaoPadraoNFCe(xml)`, em bobina, pelo
  mesmo template do DANFE Simplificado Tipo 2 (`danfe-bobina.html`, `TEMPLATE_BOBINA`), que reproduz
  o leiaute da NFC-e. Mudam o titulo da divisao I e o rotulo "NFC-e". A URL de consulta vem do
  `infNFeSupl/urlChave`; a v1 a recebia por parametro.
- **CC-e** em Thymeleaf: `ImpressaoDanfeV2Util.impressaoPadraoCCe(xml)`, em A4 (`cce.html`,
  `TEMPLATE_CCE`), com o leitor novo `LeitorEventoV2` / `EventoV2DTO`. Imprime tambem o destinatario,
  a data de registro e a situacao do evento, e a chave inteira (o Jasper cortava o ultimo bloco).
  Outros eventos saem com template proprio.
- O `gerarHtml` escolhe o template pelo XML: NF-e no A4 (bobina com `tpImp=6`), NFC-e na bobina,
  evento 110110 na CC-e.
- Codigo de barras da chave pelo zxing (`Code128Writer`, conjunto C, 277 modulos), no lugar do
  barbecue.
- QR Code com a zona de silencio dentro da imagem, sem sobra de arredondamento: 4 modulos no minimo
  (ISO/IEC 18004) e, no QR v3 off-line (com a assinatura), o bastante para a margem somar 10% do lado.
  Na bobina a imagem passa a 30 mm, ocupando o mesmo espaco dos 27 mm com 1,5 mm de margem de antes:
  o codigo fica com 24,7 mm ou mais e a margem atende a NT 2026.003, item 3.4 (25 mm, sendo 22 de
  conteudo; acima disso, margem de 10%). No A4 a imagem segue com 27 mm (17 mm em paisagem) e o codigo
  do QR online encolhe uns 10% para dar lugar a margem. `ImagemDanfeV2Util.qrCode` devolve uma imagem
  com pelo menos o `tamanho` pedido (multiplo exato dos modulos), nao mais exatamente ele, e lanca
  `DanfeException` para tamanho negativo.
- CNPJ alfanumerico na impressao v2: o CNPJ sai com a mascara de CNPJ (`12.ABC.345/0001-95`), e nao
  mais com a de CPF, e a chave de acesso mantem as letras (antes elas eram descartadas e a chave saia
  com menos de 44 caracteres). O `idEstrangeiro` do destinatario sai como veio tambem no DANFE A4, como
  na bobina: antes, um de 11 digitos saia com mascara de CPF e um de 14 com a de CNPJ.
- As dependencias de impressao (`thymeleaf`, `openhtmltopdf-pdfbox`, `zxing core` e `javase`)
  deixam de ser `provided` e vem por transitividade: quem usa o `java-nfe` nao declara mais nada
  para imprimir. O `jcommander`, que o `zxing javase` traria so para a linha de comando, fica
  excluido. Quem nao imprime pode excluir as quatro no proprio `pom.xml`. Com elas vem o
  `slf4j-api` 2.0.7 do Thymeleaf: projeto com binding SLF4J 1.7 deve fixar a 1.7 (manual, 2.2).
- **Template proprio:** o caminho em `setTemplate` precisa terminar em `.html`, `.htm` ou `.xhtml`.
  Os nomes sem extensao so sao procurados no jar, para que uma pasta ou arquivo `cce` ou `danfe`
  no diretorio de trabalho nao tome o lugar do template padrao.

### DANFE Simplificado Tipo 2 (NT 2026.003)

- A NF-e com `tpImp=6` (Ajuste SINIEF 13/26, NF-e no lugar da NFC-e) passa a sair no
  **DANFE Simplificado Tipo 2**, um cupom em bobina, pelo mesmo `ImpressaoDanfeV2Util`:
  `impressaoPadraoNFe` escolhe o template de bobina (`danfe-bobina.html`) pelo `tpImp`.
  Antes, a nota com `tpImp=6` saia no DANFE A4; para manter o A4, informe
  `setTemplate(ImpressaoDanfeV2Util.TEMPLATE_PADRAO)`.
- Divisoes I a IX da NT: cabecalho, itens, totais (acrescimos e desconto so com valor),
  "(+) CBS / IBS / IS", forma de pagamento e troco, consulta pela chave, QR Code ao lado
  (papel de 72 mm ou mais) ou centralizado, consumidor, identificacao e protocolo, mensagem
  fiscal e Lei 12.741/2012. Em contingencia sem protocolo, "EMITIDA EM CONTINGENCIA /
  Pendente de autorizacao" nos dois lugares exigidos e "Via do Consumidor" ou, com o novo
  `setViaEstabelecimento(true)`, "Via do Estabelecimento".
- O PDF sai numa folha so, da largura do papel (`setLarguraPapelMm`, padrao 80, minimo 56) e
  da altura do conteudo: `htmlParaPdf` mede o documento e diagrama de novo quando o template
  traz o `<style id="pagina-bobina">`.
- `DanfeV2DTO` ganha `pagamentos` (`pag/detPag`), `pag` (`vTroco`), `ide.indPres`,
  `prot.cMsg`/`xMsg` e os metodos de decisao do leiaute novo; `FormatadorDanfeV2` ganha
  `formaPagamento`, `consumidor`, `enderecoCompleto` e `naoZero`.
- Exemplo `EnvioNfeDanfeSimplificadoTipo2Teste`, que mede na SEFAZ a NF-e com `tpImp=6`. Em
  GO homologacao (23/11/2026) ela e autorizada, inclusive em contingencia off-line
  (`tpEmis=9`), e as regras da NT 2026.002 estao ligadas (394, 716, 711), mas o destinatario
  continua obrigatorio (719).

### Correcoes do DANFE v2

- **Modalidade do frete:** o quadro de transporte passa a sair sempre que o XML traz
  `transp/modFrete`, que e obrigatorio. Antes, nota sem transportadora, veiculo e volumes
  saia sem "FRETE POR CONTA". Quem usa `isExibirTransporte` em template proprio passa a
  receber `true` nessas notas.
- **Valor unitario:** `vUnCom` passa a sair com todas as casas do XML (2 a 10, limite do
  Schema), pelo novo `fmt.valorUnitario`. Antes, parava em 4 casas e arredondava:
  `5.893217` saia `5,8932`. `fmt.quantidade` continua com 2 a 4 casas.
- **Tipo de regime de apuracao do IBS e da CBS:** o campo passa a vir de
  `emit/tpRegimeIBSCBS` (NT 2026.005), pelo novo `fmt.tipoRegimeApuracao`, que imprime
  o codigo com uma descricao curta do Schema (1 a 4). Antes, so saia preenchido pelo
  `PARAM_TIPO_REGIME_APURACAO`. Sem a tag e sem o parametro, continua vazio. O parametro,
  quando informado com valor nao nulo, tem prioridade sobre o XML, inclusive `""`.
- **Canhoto em paisagem com mais de uma folha:** o canhoto girado da faixa direita sumia da 1a
  folha e ia, cortado pela margem, para o topo da 2a. A faixa passa de 196 para 195 mm, para nao
  encostar no fim da area util da folha, e o canhoto gira em torno do centro. Em retrato e em
  paisagem de uma folha so nada muda.

### Schemas: PL 010h v1.03

- Schemas atualizados para o **PL 010h v1.03**: `leiauteNFe_v4.00` e `DFeTiposBasicos_v1.00`,
  mais o `e412140_v1.00` novo. `schemas.zip` regerado. Os demais arquivos do pacote
  (`nfe_v4.00`, `tiposBasico_v4.00`, `xmldsig-core-schema_v1.01`, `e110001_v1.00`,
  `e110300_v1.00` e `tiposBasico_v1.03`) nao mudaram em relacao ao PL 010g.
- **NT 2026.005 (Simples Nacional)**, que na v4.3.0 ficou sem implementacao por falta de
  Schema: agora existe por inteiro. No leiaute entraram o `tpRegimeIBSCBS` (C21a) e o
  `cAtivSN` (I17d); nos tipos basicos, o grupo `gTribSN` com o tipo `TTribSN`
  (`gIBSSN`, `gCBSSN`, `pIBSSN`, `pCBSSN`, `vIBSSN`, `vCBSSN`), presente no `TTribNFe`,
  no `TTribNFCe` e nos totais do `TIBSCBSMonoTot`; e o evento **412140** (Tributacao do
  Simples Nacional), com as classes `DetEvento412140`, `TTotalSN` e `TTribItemSN`.
  Implantacao em producao adiada de 16/11/2026 para 14/12/2026 pelo Comite Gestor do IBS.
- O `xs:selector` das constraints de unicidade do grupo YC (Vinculacao de Pagamento,
  NT 2026.006) passou de `gPgto` para `./*`. Sem prefixo de namespace o seletor nao casava
  em documento com namespace, entao a unicidade de `nPag` e `idTransacao` nao era checada.
  Correcao do Schema, sem efeito no modelo.
- O `regenerate-jaxb.ps1` passa a gerar o `e412140`.

### Correcoes

- O **Jackson** passa a ser declarado no `pom.xml` (`jackson-databind` 2.14.1, que traz o
  `jackson-core` e o `jackson-annotations`). O `ConsultaTributacao` e o `IbsCbsUtil` usam
  `ObjectMapper` e `TypeReference` para ler o `ibscbs.json`, entao o Jackson sempre foi
  dependencia de runtime da biblioteca; ate a v4.3.0 ele nao era declarado e so entrava de
  carona no `jasperreports`, que e `provided`. Quem usa a lib sem o Jasper recebia
  `NoClassDefFoundError: com/fasterxml/jackson/core/type/TypeReference` ao construir o
  `IbsCbsUtil`, e por ser `Error` e nao `Exception` escapava de `catch (Exception)` e
  derrubava a emissao.
- **Retorno da SEFAZ com `<` e `>` no texto:** o `criaNfeProc` desfazia o escape de `&lt;` e
  `&gt;` no XML inteiro, e um `xMotivo` como "idDest <> 1" gerava `nfeProc` invalido. O escape
  agora so e desfeito dentro de secoes CDATA (o `qrCode` da NFC-e).

### Exemplos

- `EnvioNfceIbsCbsProducaoTeste` novo: emite a mesma NFC-e de combustivel em homologacao e
  em producao, com `-Dambiente`, `-Dgrupo` (`mono`, `semgrupo`, `nenhum`), `-Dserie`,
  `-Dnumero` e `-Dqrcode`. Serve para medir, numa UF, se a producao ja aceita o layout
  monofasico reformulado. Com o QR-Code v3 ele dispensa o CSC, e por isso **autoriza
  documento fiscal de verdade**: cancele em seguida com o `CancelarTeste`.
- `CancelarTeste` ganhou `-Dambiente` e `-Dmotivo`, para cancelar em producao sem editar o
  fonte.

### Atencao: implantacao do monofasico nao e simultanea entre UFs

A reformulacao do layout monofasico (NT 2025.002-RTC v1.50) tem producao em 03/11/2026,
mas cada UF sobe no seu tempo. Medido em Goias com o `EnvioNfceIbsCbsProducaoTeste`,
NFC-e modelo 65, mesmo XML, so mudando a data:

| grupo IBSCBS no item | 14/11/2026 | 16/11/2026 |
|---|---|---|
| com `gIBSCBSMono` (`gIBSMonoAdValorem` / `gCBSMonoAdValorem`) | **225** | 100 autorizado |
| so `CST` + `cClassTrib` | 100 autorizado | 100 autorizado |

Ate 14/11 a producao de GO ainda rodava o layout antigo e devolvia **225 - Falha no Schema
XML do lote de NFe**, derrubando o lote inteiro antes de avaliar a nota; homologacao, no
mesmo dia e com os mesmos bytes, aceitava. Em 16/11 GO subiu o layout novo. As duas formas
autorizam hoje, ou seja, o grupo passou a ser aceito mas ainda nao e exigido, coerente com
a UB12-10 seguir como implementacao futura.

Se a sua UF ainda devolver 225 na monofasia, e isso: a UF nao subiu o Schema. Nao ha o que
corrigir na biblioteca.
