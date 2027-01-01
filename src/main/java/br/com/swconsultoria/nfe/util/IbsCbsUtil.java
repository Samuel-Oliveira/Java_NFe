package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.ConsultaTributacao;
import br.com.swconsultoria.nfe.dom.enuns.DocumentoEnum;
import br.com.swconsultoria.nfe.dto.ClassificacaoTributariaDTO;
import br.com.swconsultoria.nfe.dto.CstDTO;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas.*;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.NonNull;

import javax.xml.bind.JAXBElement;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;

public class IbsCbsUtil {

    private static final String TOTAL_BC_IBS_CBS = "TOTAL_BC_IBS_CBS";
    private static final String TOTAL_IBS_UF = "TOTAL_IBS_UF";
    private static final String TOTAL_IBS_MUN = "TOTAL_IBS_MUN";
    private static final String TOTAL_CBS = "TOTAL_CBS";
    private static final String TOTAL_IS = "TOTAL_IS";
    private static final String TOTAL_DIFERIMENTO_IBS_UF = "TOTAL_DIFERIMENTO_IBS_UF";
    private static final String TOTAL_DIFERIMENTO_IBS_MUN = "TOTAL_DIFERIMENTO_IBS_MUN";
    private static final String TOTAL_DIFERIMENTO_CBS = "TOTAL_DIFERIMENTO_CBS";
    private static final String TOTAL_IBS_MONO = "TOTAL_IBS_MONO";
    private static final String TOTAL_CBS_MONO = "TOTAL_CBS_MONO";
    private static final String TOTAL_IBS_MONO_RETEN = "TOTAL_IBS_MONO_RETEN";
    private static final String TOTAL_CBS_MONO_RETEN = "TOTAL_CBS_MONO_RETEN";
    private static final String TOTAL_IBS_MONO_RET = "TOTAL_IBS_MONO_RET";
    private static final String TOTAL_CBS_MONO_RET = "TOTAL_CBS_MONO_RET";
    private static final String TOTAL_IBS_EST_CRED = "TOTAL_IBS_EST_CRED";
    private static final String TOTAL_CBS_EST_CRED = "TOTAL_CBS_EST_CRED";
    private static final String TOTAL_IBS_CRED_PRES = "TOTAL_IBS_CRED_PRES";
    private static final String TOTAL_CBS_CRED_PRES = "TOTAL_CBS_CRED_PRES";

    private final List<CstDTO> listaCstIbsCbs;
    private final DocumentoEnum documento;
    private final Map<String, BigDecimal> mapTotais = new HashMap<>();

    private ClassificacaoTributariaDTO classTribIbsCbs;
    private CstDTO cstIbsCbs;
    private ClassificacaoTributariaDTO classTribIbsCbsTribRegular;
    private CstDTO cstIbsCbsTribRegular;

    /** Alíquotas do teste de 2026 (LC 214/2025, art. 343). */
    private static final BigDecimal ALIQ_IBS_UF_2026 = new BigDecimal("0.1");
    private static final BigDecimal ALIQ_IBS_MUN_2026 = BigDecimal.ZERO;
    private static final BigDecimal ALIQ_CBS_2026 = new BigDecimal("0.9");

    /** Alíquotas de 2027 (Ato Conjunto RFB/CGIBS 29/2026, arts. 3º e 4º). */
    private static final BigDecimal ALIQ_IBS_UF_2027 = new BigDecimal("0.05");
    private static final BigDecimal ALIQ_IBS_MUN_2027 = new BigDecimal("0.05");
    private static final BigDecimal ALIQ_CBS_2027 = new BigDecimal("10.4");

    /** Último ano das alíquotas de teste. */
    private static final int ULTIMO_ANO_ALIQUOTAS_DE_TESTE = 2026;

    /**
     * Alíquotas do regime regular. Enquanto o integrador não informar a sua, cada uma
     * segue o ano da emissão: ver {@link #aplicaAliquotasDoAno()}.
     */
    private BigDecimal pAliqIbsUf;
    private BigDecimal pAliqIbsMun;
    private BigDecimal pAliqCbs;
    private boolean pAliqIbsUfInformada = false;
    private boolean pAliqIbsMunInformada = false;
    private boolean pAliqCbsInformada = false;
    private BigDecimal pAliqDiferimento = BigDecimal.ZERO;
    private BigDecimal baseCalculo = BigDecimal.ZERO;

    /**
     * Código de crédito presumido da tabela SEFAZ (TcCredPres).
     * Deve ser preenchido pelo integrador conforme tabela publicada pela SEFAZ
     * antes de chamar montaImpostosDet com um cClassTrib que ative IndCredPresOper.
     */
    private String cCredPres = null;

    /**
     * Percentual de crédito presumido para o grupo IBS (TCredPres.pCredPres).
     * Exigido quando IndCredPresOper=true.
     */
    private String pCredPresIBS = "0.0000";

    /**
     * Percentual de crédito presumido para o grupo CBS (TCredPres.pCredPres).
     * Exigido quando IndCredPresOper=true.
     */
    private String pCredPresCBS = "0.0000";

    /**
     * Competência de apuração para gAjusteCompet (formato gYearMonth, ex: "2025-01").
     * Deve ser preenchida pelo integrador antes de usar cClassTrib com IndAjusteCompet=true.
     */
    private javax.xml.datatype.XMLGregorianCalendar competApur = null;

    /**
     * Tipo de crédito presumido IBS-ZFM (TTpCredPresIBSZFM).
     * Deve ser preenchido pelo integrador conforme tabela SEFAZ antes de usar IndCredPresIBSZFM=true.
     */
    private String tpCredPresIBSZFM = null;

    /** tpEnteGov (BB02) dos entes que ficam com todo o tributo da propria compra. */
    private static final String ENTE_UNIAO = "1";
    private static final String ENTE_ESTADO = "2";
    private static final String ENTE_DISTRITO_FEDERAL = "3";
    private static final String ENTE_MUNICIPIO = "4";

    /**
     * Ultimo ano das regras de transicao da compra governamental (NT 2025.002-RTC, UB18-20,
     * UB37-20 e UB56-20 Excecao 6, todas para ano menor que 2029).
     */
    private static final int ULTIMO_ANO_DESTINACAO_TRANSICAO = 2028;

    /**
     * Tipo de ente governamental (TEnteGov), o mesmo de ide/gCompraGov/tpEnteGov.
     * Informado, a operação é tratada como compra governamental.
     */
    private String tpEnteGov = null;

    /**
     * Percentual redutor da compra governamental, o mesmo de ide/gCompraGov/pRedutor.
     * Reduz a alíquota efetiva (gRed/pAliqEfet) e a do gTribCompraGov.
     */
    private String pRedutorCompraGov = "0.0000";

    /**
     * Tipo de operação governamental (TOperCompraGov) para gTribCompraGov.
     * Exigido quando IndCompraGov=true.
     */
    private String tpOperGov = null;

    /**
     * Data da emissão. O ano determina a modalidade dos grupos de monofasia e as
     * alíquotas padrão; a data, se os tributos entram no vNFTot
     * (ver {@link #calculaVnfTot(String)}).
     *
     * A NT 2025.002-RTC define a transição em função do ano, e não do produto ou do
     * cClassTrib (regras UB85a-10/20 para o IBS e UB95a-10/20 para a CBS):
     *
     * <pre>
     * Ano    IBS         CBS
     * 2026   AdValorem   AdValorem
     * 2027   AdValorem   AdRem
     * 2028   AdValorem   AdRem
     * 2029   AdRem       AdRem
     * </pre>
     *
     * Informar a modalidade errada é rejeitado: cStat 1219 (ad rem do IBS indevido),
     * 1220 (ad rem do IBS faltando), 1245, 1246 e 1259 para os equivalentes da CBS.
     *
     * O valor precisa coincidir com o ano do dhEmi da nota, porque é por ele que a
     * SEFAZ valida. Verificado em homologação da SEFAZ-GO: uma nota com dhEmi em 2026
     * e grupos montados para 2027 é rejeitada com cStat 1259, e para 2029 com 1219.
     * Prefira {@link #setDhEmi(String)} ou os construtores que recebem o dhEmi: assim
     * a data sai do próprio campo que vai no XML e não tem como divergir dele. O padrão
     * é a data corrente, correta só enquanto a nota é montada no mesmo dia em que é
     * emitida — uma nota de 31/12 montada em 01/01 sai com o ano errado.
     */
    private LocalDate dataEmissao = LocalDate.now();

    /**
     * Data de emissão da nota referenciada, quando a finalidade manda repetir a tributação
     * dela. Nula nas demais. Ver {@link #setDhEmiReferenciada(TNFe.InfNFe, String)}.
     */
    private LocalDate dataReferenciada = null;

    /** A CBS monofásica também segue a nota referenciada (exceções de UB95a-20 e UB100-10). */
    private boolean cbsMonoSegueReferenciada = false;

    /** Ultimo ano em que o IBS monofasico e ad valorem (NT 2025.002-RTC, UB85a-10/20). */
    private static final int ULTIMO_ANO_IBS_AD_VALOREM = 2028;

    /** Ultimo ano em que a CBS monofasica e ad valorem (NT 2025.002-RTC, UB95a-10/20). */
    private static final int ULTIMO_ANO_CBS_AD_VALOREM = 2026;

    /**
     * Inicio da cobranca: antes desta data IBS, CBS, IS e os totais monofasicos nao
     * entram no total da nota. A VB01-10 (Excecao 1) da NT 2025.002-RTC cita so 2025 e
     * 2026, mas a v1.62 registra o adiamento para 01/03/2027 (Ato Conjunto RFB/CGIBS
     * 30/2026) e diz que ate 28/02/2027 IBS e CBS nao compoem o valor a pagar.
     */
    private static final LocalDate INICIO_COBRANCA = LocalDate.of(2027, 3, 1);

    /**
     * Percentual obrigatório de biocombustível na mistura (pBioObrig), da tabela
     * Índice de Mistura de Biocombustível, consultada pelo cProdANP do item.
     * Necessário para calcular o qBCBioComb do gpBioDiferenca (regras UB89a-10 e
     * UB94a-10). Sem ele o grupo sai com a quantidade informada em
     * {@link #setQBCBioComb(BigDecimal)}, ou zero.
     */
    private BigDecimal pBioObrig = null;

    /**
     * Alíquota ad rem do IBS, em valor por unidade de medida (tabela de alíquotas
     * específicas de combustíveis). Usada em gMonoPadrao: vIBSMono = qBCMono x adRemIBS.
     */
    private BigDecimal adRemIBS = BigDecimal.ZERO;

    /**
     * Alíquota ad rem da CBS, em valor por unidade de medida.
     * Usada em gMonoPadrao: vCBSMono = qBCMono x adRemCBS.
     */
    private BigDecimal adRemCBS = BigDecimal.ZERO;

    /** Alíquota ad rem do IBS sujeito à retenção. Se não informada, usa {@link #adRemIBS}. */
    private BigDecimal adRemIBSReten = null;

    /** Alíquota ad rem da CBS sujeita à retenção. Se não informada, usa {@link #adRemCBS}. */
    private BigDecimal adRemCBSReten = null;

    /** Alíquota ad valorem do IBS Estadual, em percentual. vIBSMonoUF = vBCMono x pAliqMonoUF / 100. */
    private BigDecimal pAliqMonoUF = BigDecimal.ZERO;

    /** Alíquota ad valorem do IBS Municipal, em percentual. vIBSMonoMun = vBCMono x pAliqMonoMun / 100. */
    private BigDecimal pAliqMonoMun = BigDecimal.ZERO;

    /** Alíquota ad valorem da CBS, em percentual. vCBSMono = vBCMono x pAliqMonoCBS / 100. */
    private BigDecimal pAliqMonoCBS = BigDecimal.ZERO;

    /** Alíquota ad valorem do IBS sujeito à retenção, em percentual. Se não informada, usa pAliqMonoUF + pAliqMonoMun. */
    private BigDecimal pAliqMonoRetenIBS = null;

    /** Alíquota ad valorem da CBS sujeita à retenção, em percentual. Se não informada, usa {@link #pAliqMonoCBS}. */
    private BigDecimal pAliqMonoRetenCBS = null;

    /**
     * Valor do IBS retido anteriormente (gMonoRet). O XSD não tem alíquota nesse grupo,
     * apenas o valor, que vem da operação anterior da cadeia.
     */
    private BigDecimal vIBSMonoRet = BigDecimal.ZERO;

    /** Valor da CBS retida anteriormente (gMonoRet). */
    private BigDecimal vCBSMonoRet = BigDecimal.ZERO;

    /**
     * Quantidade tributada sujeita à retenção (qBCMonoReten).
     * Se não informada, usa a quantidade tributável do item (qTrib), que é a base
     * quantitativa da monofasia.
     */
    private BigDecimal qBCMonoReten = null;

    /**
     * Quantidade de biocombustível (EAC) a recolher ou a ressarcir, para o grupo
     * gpBioDiferenca. Usada quando o cClassTrib tem
     * IndPercentualDiferencaBioCombustivel=true e o pBioObrig não foi informado;
     * com o pBioObrig, a quantidade é calculada pela fórmula da NT.
     */
    private BigDecimal qBCBioComb = BigDecimal.ZERO;

    /**
     * Valor do IBS referente à diferença de percentual de biocombustível.
     * Se não informado, é calculado como qBCBioComb x adRemIBSBioComb na modalidade
     * ad rem (UB89b-10). Note que a alíquota é a do biocombustível, informada em
     * {@link #setAdRemIBSBioComb(BigDecimal)}, e não a do produto.
     */
    private BigDecimal vIBSDiferenca = null;

    /** Equivalente da CBS, calculado com adRemCBSBioComb (UB99b-10). */
    private BigDecimal vCBSDiferenca = null;

    /**
     * Alíquota ad rem do IBS sobre o biocombustível (adRemIBSBioComb), coluna própria
     * da Tabela de Combustíveis Sujeitos à Tributação Monofásica. Não confundir com
     * {@link #adRemIBS}, que é a alíquota do produto. Usada na regra UB89b-10.
     */
    private BigDecimal adRemIBSBioComb = null;

    /** Equivalente da CBS (adRemCBSBioComb), regra UB99b-10. */
    private BigDecimal adRemCBSBioComb = null;

    /**
     * Ano de emissão informado direto. Use quando não tiver o dhEmi em mãos; havendo
     * o dhEmi, {@link #setDhEmi(String)} é mais seguro, porque não deixa o ano
     * divergir do documento.
     *
     * Só o ano não diz se a nota é anterior a 01/03/2027, quando começa a cobrança:
     * com {@code setAnoEmissao(2027)} o {@link #calculaVnfTot(String)} soma os tributos.
     * Para nota de janeiro ou fevereiro de 2027, use {@link #setDhEmi(String)}.
     */
    public void setAnoEmissao(int anoEmissao) {
        // fim do ano: sem o mes, 2027 conta como depois do inicio da cobranca
        setDataEmissao(LocalDate.of(anoEmissao, 12, 31));
    }

    private void setDataEmissao(LocalDate dataEmissao) {
        this.dataEmissao = dataEmissao;
        aplicaAliquotasDoAno();
    }

    /**
     * Alíquotas padrão do ano da emissão, só para as que o integrador não informou: até
     * 2026 as de teste (CBS 0,9, IBS UF 0,1 e IBS Mun 0); de 2027 em diante as de 2027
     * (CBS 10,4, IBS UF 0,05 e IBS Mun 0,05). De 1º/01 a 28/02/2027 a SEFAZ aceita os
     * dois conjuntos, e a orientação da RFB e do CGIBS é destacar as de 2027.
     *
     * As de 2028 em diante ainda dependem de ato próprio: informe pelos setters quando
     * forem publicadas.
     */
    private void aplicaAliquotasDoAno() {
        boolean deTeste = dataDasAliquotas().getYear() <= ULTIMO_ANO_ALIQUOTAS_DE_TESTE;
        if (!pAliqIbsUfInformada) {
            pAliqIbsUf = deTeste ? ALIQ_IBS_UF_2026 : ALIQ_IBS_UF_2027;
        }
        if (!pAliqIbsMunInformada) {
            pAliqIbsMun = deTeste ? ALIQ_IBS_MUN_2026 : ALIQ_IBS_MUN_2027;
        }
        if (!pAliqCbsInformada) {
            pAliqCbs = deTeste ? ALIQ_CBS_2026 : ALIQ_CBS_2027;
        }
    }

    /**
     * Deriva a data de emissão do dhEmi da própria nota, que é o campo pelo qual a
     * SEFAZ valida a modalidade da monofasia, as alíquotas e o conteúdo do vNFTot.
     *
     * Tendo a infNFe em mãos, prefira {@link #setDhEmi(TNFe.InfNFe)}, que lê o campo
     * aqui dentro e não deixa passar uma data que não seja a do documento.
     *
     * @param dhEmi data e hora de emissão no formato TDateTimeUTC do Schema
     *              (AAAA-MM-DDThh:mm:ssTZD), como está em ide/dhEmi.
     *              Ex.: {@code 2026-01-12T11:27:13-03:00}
     * @throws NfeException se o valor for nulo, vazio ou não estiver nesse formato.
     *                      Não cai silenciosamente no relógio da máquina, porque o
     *                      ano decide valor emitido em documento fiscal
     */
    public void setDhEmi(String dhEmi) throws NfeException {
        setDataEmissao(extraiDataEmissao(dhEmi));
    }

    /**
     * Como {@link #setDhEmi(String)}, lendo o dhEmi da própria nota. É a forma mais
     * segura: o campo é lido aqui dentro, então não há como passar uma data que não
     * seja a do documento.
     *
     * Nota: {@code setDhEmi(null)} não compila, por ambiguidade com a sobrecarga de
     * String. Isso é proposital — a chamada sempre estaria errada, e errar em tempo
     * de compilação é melhor que em tempo de execução. Para o caso raro de precisar
     * passar um nulo, qualifique com cast.
     *
     * @param infNFe a infNFe com o ide já preenchido
     * @throws NfeException se infNFe, ide ou dhEmi estiverem nulos, ou se o dhEmi não
     *                      estiver no formato TDateTimeUTC do Schema
     */
    public void setDhEmi(TNFe.InfNFe infNFe) throws NfeException {
        setDataEmissao(extraiDataEmissao(dhEmiDe(infNFe)));
    }

    /**
     * Para devolução, nota complementar e os retornos: a tributação repete a da nota
     * referenciada, e não a vigente no dia. Chame com a infNFe já com o ide preenchido,
     * antes do {@link #montaImpostosDet(String, TNFe.InfNFe.Det)}. Se cada item referencia
     * uma nota (DFeReferenciado), chame de novo antes de cada item.
     *
     * A finalidade é lida do ide. A data da nota referenciada passa a valer nestas, que a
     * NT 2025.002-RTC dispensa da alíquota vigente (UB18-10, UB18-20, UB37-10, UB37-20 e
     * UB56-20, Exceção 2):
     *
     * <pre>
     * finNFe 2  complementar
     * finNFe 4  devolução de mercadoria
     * finNFe 5  nota de crédito, tpNFCredito 01, 03, 04 e 06
     * finNFe 6  nota de débito, tpNFDebito 04 e 09
     * </pre>
     *
     * Nas demais a data é ignorada, porque a NT exige a alíquota vigente na emissão.
     *
     * Seguem a nota referenciada as alíquotas padrão, a destinação da compra governamental
     * e a modalidade da CBS monofásica, que a NT só dispensa em finNFe 2 e 4, tpNFCredito 03
     * e 06 e tpNFDebito 09 (UB95a-20 e UB100-10). O {@link #calculaVnfTot(String)} continua
     * pela emissão desta nota, que é o que a VB01-10 usa.
     *
     * Se a nota referenciada saiu com alíquota diferente da padrão do ano dela, como as de
     * 2026 usadas em janeiro ou fevereiro de 2027, informe-a pelos setters, que prevalecem.
     *
     * A referência permanece até a próxima chamada deste método: {@link #setDhEmi(String)} e
     * {@link #setAnoEmissao(int)} não a limpam. Use uma instância por nota, porque os totais
     * também se acumulam nela.
     *
     * @param infNFe            a nota em montagem, de onde saem o dhEmi e a finalidade
     * @param dhEmiReferenciada ide/dhEmi da nota referenciada, no formato TDateTimeUTC
     * @throws NfeException se a infNFe não tiver o ide e o dhEmi, ou se a finalidade usar a
     *                      nota referenciada e a data dela for nula ou estiver fora do formato
     */
    public void setDhEmiReferenciada(TNFe.InfNFe infNFe, String dhEmiReferenciada) throws NfeException {
        LocalDate emissao = extraiDataEmissao(dhEmiDe(infNFe));
        TNFe.InfNFe.Ide ide = infNFe.getIde();
        boolean segue = repeteTributacaoDaReferenciada(ide);
        if (segue && (dhEmiReferenciada == null || dhEmiReferenciada.trim().isEmpty())) {
            throw new NfeException("dhEmi da nota referenciada nao informado: "
                    + "a finalidade desta nota repete a tributacao da nota de origem");
        }
        dataReferenciada = segue ? extraiDataEmissao(dhEmiReferenciada) : null;
        cbsMonoSegueReferenciada = segue && repeteCbsMonoDaReferenciada(ide);
        setDataEmissao(emissao);
    }

    private static boolean repeteTributacaoDaReferenciada(TNFe.InfNFe.Ide ide) {
        return repeteCbsMonoDaReferenciada(ide)
                || notaDeCredito(ide, "01") || notaDeCredito(ide, "04") || notaDeDebito(ide, "04");
    }

    private static boolean repeteCbsMonoDaReferenciada(TNFe.InfNFe.Ide ide) {
        return "2".equals(ide.getFinNFe()) || "4".equals(ide.getFinNFe())
                || notaDeCredito(ide, "03") || notaDeCredito(ide, "06") || notaDeDebito(ide, "09");
    }

    private static boolean notaDeCredito(TNFe.InfNFe.Ide ide, String tipo) {
        return "5".equals(ide.getFinNFe()) && tipo.equals(ide.getTpNFCredito());
    }

    private static boolean notaDeDebito(TNFe.InfNFe.Ide ide, String tipo) {
        return "6".equals(ide.getFinNFe()) && tipo.equals(ide.getTpNFDebito());
    }

    /** A data que define a tributação: a da nota referenciada, se houver, ou a da emissão. */
    private LocalDate dataDasAliquotas() {
        return dataReferenciada != null ? dataReferenciada : dataEmissao;
    }

    /**
     * Mensagem própria para cada nível, porque "dhEmi nao informado" num caso de ide
     * nulo manda o integrador procurar no lugar errado.
     */
    private static String dhEmiDe(TNFe.InfNFe infNFe) throws NfeException {
        if (infNFe == null) {
            throw new NfeException("infNFe nao informada: nao ha de onde tirar o dhEmi");
        }
        if (infNFe.getIde() == null) {
            throw new NfeException("ide da infNFe nao preenchido: preencha o ide, "
                    + "com o dhEmi, antes de montar os impostos de IBS/CBS");
        }
        return infNFe.getIde().getDhEmi();
    }

    /**
     * Formato do TDateTimeUTC: ano 20XX, segundos obrigatórios, sem fração de segundo
     * e com deslocamento de fuso explícito de -11:00 a +12:00. Escrito à mão, e não
     * copiado do xs:pattern de tiposBasico_v4.00.xsd, porque aquele traz duas vírgulas
     * dentro de classes de caractere (uma em [-,+] e outra em 0[1,3-9]) que fazem
     * passar coisas como {@code 2026-01-12T11:27:13,03:00}.
     *
     * A validade do calendário em si (31/02, hora 25) fica para o parse.
     */
    private static final Pattern FORMATO_DH_EMI = Pattern.compile(
            "20[0-9]{2}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}([+-](0[0-9]|1[01]):00|[+]12:00)");

    /**
     * O Schema exige o deslocamento de fuso no dhEmi (TDateTimeUTC), por isso a data é
     * a do próprio campo: o valor é lido como {@link OffsetDateTime}, e não convertido
     * para o fuso local, que mudaria o dia de uma emissão perto da virada.
     *
     * Espaço em branco nas pontas é tolerado, embora o Schema não o aceite, porque não
     * muda a data e o campo costuma vir de leitura de arquivo.
     */
    private static LocalDate extraiDataEmissao(String dhEmi) throws NfeException {
        if (dhEmi == null || dhEmi.trim().isEmpty()) {
            throw new NfeException("dhEmi nao informado: passe o valor de ide/dhEmi "
                    + "ou use setAnoEmissao para informar o ano direto");
        }
        String valor = dhEmi.trim();
        if (!FORMATO_DH_EMI.matcher(valor).matches()) {
            throw new NfeException(mensagemFormato(dhEmi));
        }
        try {
            return OffsetDateTime.parse(valor).toLocalDate();
        } catch (DateTimeParseException e) {
            throw new NfeException(mensagemFormato(dhEmi), e);
        }
    }

    private static String mensagemFormato(String dhEmi) {
        return "dhEmi '" + dhEmi + "' fora do formato TDateTimeUTC do Schema "
                + "(AAAA-MM-DDThh:mm:ssTZD, ex.: 2026-01-12T11:27:13-03:00)";
    }

    public void setPBioObrig(BigDecimal pBioObrig) {
        this.pBioObrig = pBioObrig;
    }

    /** No ano informado o IBS monofasico e ad valorem (ate 2028) ou ad rem (de 2029). */
    private boolean ibsAdValorem() {
        return dataEmissao.getYear() <= ULTIMO_ANO_IBS_AD_VALOREM;
    }

    /**
     * No ano informado a CBS monofasica e ad valorem (ate 2026) ou ad rem (de 2027). So ela
     * pode seguir a nota referenciada: as regras do IBS (UB85a-10/20) nao tem essa excecao.
     */
    private boolean cbsAdValorem() {
        LocalDate data = cbsMonoSegueReferenciada ? dataDasAliquotas() : dataEmissao;
        return data.getYear() <= ULTIMO_ANO_CBS_AD_VALOREM;
    }

    public void setAdRemIBS(BigDecimal adRemIBS) {
        this.adRemIBS = adRemIBS;
    }

    public void setAdRemCBS(BigDecimal adRemCBS) {
        this.adRemCBS = adRemCBS;
    }

    public void setAdRemIBSReten(BigDecimal adRemIBSReten) {
        this.adRemIBSReten = adRemIBSReten;
    }

    public void setAdRemCBSReten(BigDecimal adRemCBSReten) {
        this.adRemCBSReten = adRemCBSReten;
    }

    public void setPAliqMonoUF(BigDecimal pAliqMonoUF) {
        this.pAliqMonoUF = pAliqMonoUF;
    }

    public void setPAliqMonoMun(BigDecimal pAliqMonoMun) {
        this.pAliqMonoMun = pAliqMonoMun;
    }

    public void setPAliqMonoCBS(BigDecimal pAliqMonoCBS) {
        this.pAliqMonoCBS = pAliqMonoCBS;
    }

    public void setPAliqMonoRetenIBS(BigDecimal pAliqMonoRetenIBS) {
        this.pAliqMonoRetenIBS = pAliqMonoRetenIBS;
    }

    public void setPAliqMonoRetenCBS(BigDecimal pAliqMonoRetenCBS) {
        this.pAliqMonoRetenCBS = pAliqMonoRetenCBS;
    }

    public void setVIBSMonoRet(BigDecimal vIBSMonoRet) {
        this.vIBSMonoRet = vIBSMonoRet;
    }

    public void setVCBSMonoRet(BigDecimal vCBSMonoRet) {
        this.vCBSMonoRet = vCBSMonoRet;
    }

    public void setQBCMonoReten(BigDecimal qBCMonoReten) {
        this.qBCMonoReten = qBCMonoReten;
    }

    public void setQBCBioComb(BigDecimal qBCBioComb) {
        this.qBCBioComb = qBCBioComb;
    }

    public void setVIBSDiferenca(BigDecimal vIBSDiferenca) {
        this.vIBSDiferenca = vIBSDiferenca;
    }

    public void setVCBSDiferenca(BigDecimal vCBSDiferenca) {
        this.vCBSDiferenca = vCBSDiferenca;
    }

    public void setAdRemIBSBioComb(BigDecimal adRemIBSBioComb) {
        this.adRemIBSBioComb = adRemIBSBioComb;
    }

    public void setAdRemCBSBioComb(BigDecimal adRemCBSBioComb) {
        this.adRemCBSBioComb = adRemCBSBioComb;
    }

    /** Alíquota do IBS Estadual, em percentual. Prevalece sobre a padrão do ano da emissão. */
    public void setpAliqIbsUf(BigDecimal pAliqIbsUf) {
        this.pAliqIbsUf = pAliqIbsUf;
        this.pAliqIbsUfInformada = true;
    }

    /** Alíquota do IBS Municipal, em percentual. Prevalece sobre a padrão do ano da emissão. */
    public void setpAliqIbsMun(BigDecimal pAliqIbsMun) {
        this.pAliqIbsMun = pAliqIbsMun;
        this.pAliqIbsMunInformada = true;
    }

    /** Alíquota da CBS, em percentual. Prevalece sobre a padrão do ano da emissão. */
    public void setpAliqCbs(BigDecimal pAliqCbs) {
        this.pAliqCbs = pAliqCbs;
        this.pAliqCbsInformada = true;
    }

    public void setpAliqDiferimento(BigDecimal pAliqDiferimento) {
        this.pAliqDiferimento = pAliqDiferimento;
    }

    /**
     * Código de crédito presumido (TcCredPres) da tabela SEFAZ.
     */
    public void setCCredPres(String cCredPres) {
        this.cCredPres = cCredPres;
    }

    /**
     * Percentual de crédito presumido para IBS (TDec_0302_04RTC).
     */
    public void setPCredPresIBS(String pCredPresIBS) {
        this.pCredPresIBS = pCredPresIBS;
    }

    /**
     * Percentual de crédito presumido para CBS (TDec_0302_04RTC).
     */
    public void setPCredPresCBS(String pCredPresCBS) {
        this.pCredPresCBS = pCredPresCBS;
    }

    /**
     * Competência de apuração (gYearMonth) para gAjusteCompet, gCredPresIBSZFM e gTransfCred. No gTransfCred ela
     * passou a ser obrigatória no PL 010i (NT 2025.002 v1.60, UB106a).
     */
    public void setCompetApur(javax.xml.datatype.XMLGregorianCalendar competApur) {
        this.competApur = competApur;
    }

    /**
     * Tipo de crédito presumido IBS-ZFM (TTpCredPresIBSZFM), tabela SEFAZ.
     */
    public void setTpCredPresIBSZFM(String tpCredPresIBSZFM) {
        this.tpCredPresIBSZFM = tpCredPresIBSZFM;
    }

    /**
     * Tipo de ente governamental (TEnteGov), o mesmo de ide/gCompraGov/tpEnteGov: 1-União,
     * 2-Estado, 3-Distrito Federal, 4-Município. Informado, a operação é tratada como compra
     * governamental, mesmo sem o IndCompraGov, que a SEFAZ não publica na tabela.
     *
     * Nas notas emitidas de 01/03/2027 a 2028 o tributo vai para o ente que compra (LC
     * 214/2025, art. 473; NT 2025.002-RTC, UB18-20, UB37-20 e UB56-20 Exceção 6):
     *
     * <pre>
     * Ente                  pIBSUF      pIBSMun     pCBS
     * 1-União               0           0           CBS + UF + Mun
     * 2-Estado e 3-DF       UF + Mun    0           CBS
     * 4-Município           0           UF + Mun    CBS
     * </pre>
     *
     * Informe as alíquotas normais: a soma é feita aqui. Consórcio público (5) e Comitê
     * Gestor do IBS (6) não têm destinação, só o redutor.
     */
    public void setTpEnteGov(String tpEnteGov) {
        this.tpEnteGov = tpEnteGov;
    }

    /**
     * Percentual redutor da compra governamental, o mesmo de ide/gCompraGov/pRedutor. Em
     * 2027 é 39,7 (Ato Conjunto RFB/CGIBS 29/2026, art. 6º). Informe a alíquota sem o
     * redutor, que é aplicado aqui. Sem esta chamada o redutor é zero; fora do formato
     * (vírgula decimal, por exemplo), o {@link #montaImpostosDet(String, TNFe.InfNFe.Det)}
     * lança NfeException.
     */
    public void setPRedutorCompraGov(String pRedutorCompraGov) {
        this.pRedutorCompraGov = pRedutorCompraGov;
    }

    /**
     * Tipo de operação governamental (TOperCompraGov) para gTribCompraGov, tabela SEFAZ.
     */
    public void setTpOperGov(String tpOperGov) {
        this.tpOperGov = tpOperGov;
    }

    public IbsCbsUtil(@NonNull List<CstDTO> listaCstIbsCbs, @NonNull DocumentoEnum documento) {
        this.listaCstIbsCbs = listaCstIbsCbs;
        this.documento = documento;
        inicializarTotais();
    }

    public IbsCbsUtil(@NonNull String json, @NonNull DocumentoEnum documento) throws NfeException {
        this.listaCstIbsCbs = ConsultaTributacao.convertJsonToObject(json, new TypeReference<List<CstDTO>>() {});
        this.documento = documento;
        inicializarTotais();
    }

    /**
     * Como {@link #IbsCbsUtil(List, DocumentoEnum)}, derivando o ano de emissão do
     * dhEmi da nota. Ver {@link #setDhEmi(String)}.
     */
    public IbsCbsUtil(@NonNull List<CstDTO> listaCstIbsCbs, @NonNull DocumentoEnum documento,
                      String dhEmi) throws NfeException {
        this(listaCstIbsCbs, documento);
        setDhEmi(dhEmi);
    }

    /**
     * Como {@link #IbsCbsUtil(String, DocumentoEnum)}, derivando o ano de emissão do
     * dhEmi da nota. Ver {@link #setDhEmi(String)}.
     */
    public IbsCbsUtil(@NonNull String json, @NonNull DocumentoEnum documento,
                      String dhEmi) throws NfeException {
        this(json, documento);
        setDhEmi(dhEmi);
    }

    /**
     * Como {@link #IbsCbsUtil(List, DocumentoEnum)}, derivando o ano de emissão do
     * dhEmi da nota. Ver {@link #setDhEmi(TNFe.InfNFe)}.
     */
    public IbsCbsUtil(@NonNull List<CstDTO> listaCstIbsCbs, @NonNull DocumentoEnum documento,
                      TNFe.InfNFe infNFe) throws NfeException {
        this(listaCstIbsCbs, documento);
        setDhEmi(infNFe);
    }

    /**
     * Como {@link #IbsCbsUtil(String, DocumentoEnum)}, derivando o ano de emissão do
     * dhEmi da nota. Ver {@link #setDhEmi(TNFe.InfNFe)}.
     */
    public IbsCbsUtil(@NonNull String json, @NonNull DocumentoEnum documento,
                      TNFe.InfNFe infNFe) throws NfeException {
        this(json, documento);
        setDhEmi(infNFe);
    }

    private void inicializarTotais() {
        aplicaAliquotasDoAno();
        mapTotais.put(TOTAL_BC_IBS_CBS, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IBS_UF, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IBS_MUN, BigDecimal.ZERO);
        mapTotais.put(TOTAL_CBS, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IS, BigDecimal.ZERO);
        mapTotais.put(TOTAL_DIFERIMENTO_IBS_UF, BigDecimal.ZERO);
        mapTotais.put(TOTAL_DIFERIMENTO_IBS_MUN, BigDecimal.ZERO);
        mapTotais.put(TOTAL_DIFERIMENTO_CBS, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IBS_MONO, BigDecimal.ZERO);
        mapTotais.put(TOTAL_CBS_MONO, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IBS_MONO_RETEN, BigDecimal.ZERO);
        mapTotais.put(TOTAL_CBS_MONO_RETEN, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IBS_MONO_RET, BigDecimal.ZERO);
        mapTotais.put(TOTAL_CBS_MONO_RET, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IBS_EST_CRED, BigDecimal.ZERO);
        mapTotais.put(TOTAL_CBS_EST_CRED, BigDecimal.ZERO);
        mapTotais.put(TOTAL_IBS_CRED_PRES, BigDecimal.ZERO);
        mapTotais.put(TOTAL_CBS_CRED_PRES, BigDecimal.ZERO);
    }

    public TTribNFe montaImpostosDet(String cclassTrib, TNFe.InfNFe.Det det) throws NfeException {
        return montaImpostosDet(cclassTrib, det, null);
    }

    public TTribNFe montaImpostosDet(String cclassTrib, TNFe.InfNFe.Det det, String cclassTribRegular) throws NfeException {
        filtraCClasstrib(cclassTrib, cclassTribRegular);
        validaClassTrib(cclassTrib);
        validaRedutorCompraGov();
        calcularBaseCalculoIBSCBS(det);

        TTribNFe ibsCbs = new TTribNFe();
        ibsCbs.setCST(cstIbsCbs.getCst());
        ibsCbs.setCClassTrib(classTribIbsCbs.getCClassTrib());

        // choice: gIBSCBS | gIBSCBSMono | gTransfCred | gAjusteCompet
        if (Boolean.TRUE.equals(cstIbsCbs.getIndTransfCred())) {
            ibsCbs.setGTransfCred(montaTransfCred(det));
        } else if (Boolean.TRUE.equals(cstIbsCbs.getIndAjusteCompet())) {
            ibsCbs.setGAjusteCompet(montaAjusteCompet(det));
        } else if (Boolean.TRUE.equals(cstIbsCbs.getIndIBSCBSMono())) {
            ibsCbs.setGIBSCBSMono(montaGrupoMono(det));
        } else if (deveMontarGrupoIBSCBS()) {
            ibsCbs.setGIBSCBS(montarGrupoIBSCBS());
        }

        // gEstornoCred — independente do choice acima
        if (Boolean.TRUE.equals(classTribIbsCbs.getIndEstornoCred())) {
            ibsCbs.setGEstornoCred(montaEstornoCred(det));
        }

        // choice: gCredPresOper | gCredPresIBSZFM
        if (Boolean.TRUE.equals(classTribIbsCbs.getIndCredPresOper())) {
            ibsCbs.setGCredPresOper(montaCredPresOper(det));
        } else if (Boolean.TRUE.equals(cstIbsCbs.getIndCredPresIBSZFM())) {
            ibsCbs.setGCredPresIBSZFM(montaCredPresIBSZFM(det));
        }

        return ibsCbs;
    }

    /**
     * Monta o grupo de monofasia (TMonofasia).
     *
     * IBS e CBS tem grupos proprios, cada um em uma de duas modalidades mutuamente
     * exclusivas: ad rem (valor por unidade) ou ad valorem (percentual sobre a base).
     * Ver {@link #setAnoEmissao(int)}.
     *
     * As aliquotas monofasicas sao proprias por produto e nao sao as do regime regular,
     * por isso tem setters dedicados: {@link #setAdRemIBS(BigDecimal)} e
     * {@link #setAdRemCBS(BigDecimal)} para ad rem; {@link #setPAliqMonoUF(BigDecimal)},
     * {@link #setPAliqMonoMun(BigDecimal)} e {@link #setPAliqMonoCBS(BigDecimal)} para
     * ad valorem. Sem elas o grupo sai zerado, que e o comportamento seguro.
     *
     * A modalidade de cada eixo vem do ano da emissao, nao de escolha do emitente:
     * em 2027 e 2028 o IBS e ad valorem enquanto a CBS ja e ad rem. Ver
     * {@link #setAnoEmissao(int)}.
     *
     * O grupo gMonoDif (diferimento de monofasia) foi removido do XSD, portanto
     * {@code classTribIbsCbs.getMonofasiaDiferimento()} nao tem mais grupo correspondente.
     */
    private TMonofasia montaGrupoMono(TNFe.InfNFe.Det det) {
        TMonofasia gMono = new TMonofasia();
        // A NT usa a quantidade tributavel como base da monofasia: UB86a pede "a BC em
        // quantidade conforme unidade de medida estabelecida na legislacao", que e a de
        // uTrib, e as formulas de UB88a, UB93a e UB89a sao todas sobre qTrib. Usar qCom
        // erraria o imposto pelo fator de conversao sempre que uCom != uTrib, e sem
        // rejeicao, porque UB86c-10 so confere a consistencia interna do grupo.
        BigDecimal qTrib = ObjetoUtil.getBigDecimalOrZero(det.getProd().getQTrib());
        BigDecimal qReten = qBCMonoReten != null ? qBCMonoReten : qTrib;
        BigDecimal qBio = quantidadeBioDiferenca(det);

        BigDecimal totIBS;
        BigDecimal totCBS;

        if (ibsAdValorem()) {
            gMono.setGIBSMonoAdValorem(montaIbsMonoAdValorem(baseCalculo, qBio));
            totIBS = totalIbsMonoAdValorem(baseCalculo);
        } else {
            gMono.setGIBSMonoAdRem(montaIbsMonoAdRem(qTrib, qReten, qBio));
            totIBS = totalIbsMonoAdRem(qTrib, qReten);
        }

        if (cbsAdValorem()) {
            gMono.setGCBSMonoAdValorem(montaCbsMonoAdValorem(baseCalculo, qBio));
            totCBS = totalCbsMonoAdValorem(baseCalculo);
        } else {
            gMono.setGCBSMonoAdRem(montaCbsMonoAdRem(qTrib, qReten, qBio));
            totCBS = totalCbsMonoAdRem(qTrib, qReten);
        }

        gMono.setVTotIBSMonoItem(ObjetoUtil.getValor2Casas(totIBS));
        gMono.setVTotCBSMonoItem(ObjetoUtil.getValor2Casas(totCBS));

        return gMono;
    }

    /**
     * Quantidade de biocombustivel a recolher ou ressarcir (qBCBioComb), conforme as
     * regras UB89a-10 e UB94a-10 da NT 2025.002-RTC:
     *
     * <pre>
     * cClassTrib 620004: qTrib x (pBio - pBioObrig) / (1 - pBioObrig)   a recolher
     * cClassTrib 620005: qTrib x (pBioObrig - pBio) / (1 - pBioObrig)   a ressarcir
     * </pre>
     *
     * Os percentuais vem em base 100 no XML e sao normalizados aqui. Sem o pBioObrig
     * (tabela Indice de Mistura de Biocombustivel, consultada pelo cProdANP) ou sem o
     * pBio no item, devolve o valor informado em {@link #setQBCBioComb(BigDecimal)}.
     */
    private BigDecimal quantidadeBioDiferenca(TNFe.InfNFe.Det det) {
        if (pBioObrig == null || det.getProd().getComb() == null
                || det.getProd().getComb().getPBio() == null) {
            return ObjetoUtil.getOrZero(qBCBioComb);
        }

        BigDecimal pBio = new BigDecimal(det.getProd().getComb().getPBio()).movePointLeft(2);
        BigDecimal obrig = pBioObrig.movePointLeft(2);
        BigDecimal divisor = BigDecimal.ONE.subtract(obrig);
        if (divisor.signum() == 0) {
            return ObjetoUtil.getOrZero(qBCBioComb);
        }

        String cClassTrib = classTribIbsCbs.getCClassTrib();
        BigDecimal diferenca = "620005".equals(cClassTrib)
                ? obrig.subtract(pBio)
                : pBio.subtract(obrig);

        BigDecimal qTrib = ObjetoUtil.getBigDecimalOrZero(det.getProd().getQTrib());
        return qTrib.multiply(diferenca).divide(divisor, 4, RoundingMode.HALF_UP);
    }

    /** Valor ad rem: quantidade multiplicada pela aliquota por unidade de medida. */
    private BigDecimal valorAdRem(BigDecimal quantidade, BigDecimal aliquota) {
        return quantidade.multiply(ObjetoUtil.getOrZero(aliquota)).setScale(2, RoundingMode.HALF_UP);
    }

    /** Valor ad valorem: base multiplicada pela aliquota percentual. */
    private BigDecimal valorAdValorem(BigDecimal base, BigDecimal aliquotaPercentual) {
        return base.multiply(ObjetoUtil.getOrZero(aliquotaPercentual).movePointLeft(2))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal aliqRetenIBSAdRem() {
        return adRemIBSReten != null ? adRemIBSReten : adRemIBS;
    }

    private BigDecimal aliqRetenCBSAdRem() {
        return adRemCBSReten != null ? adRemCBSReten : adRemCBS;
    }

    private BigDecimal aliqRetenIBSAdValorem() {
        return pAliqMonoRetenIBS != null
                ? pAliqMonoRetenIBS
                : ObjetoUtil.getOrZero(pAliqMonoUF).add(ObjetoUtil.getOrZero(pAliqMonoMun));
    }

    private BigDecimal aliqRetenCBSAdValorem() {
        return pAliqMonoRetenCBS != null ? pAliqMonoRetenCBS : pAliqMonoCBS;
    }

    private boolean monoPadrao() {
        return Boolean.TRUE.equals(classTribIbsCbs.getMonofasiaPadrao());
    }

    private boolean monoRetidaAnt() {
        return Boolean.TRUE.equals(classTribIbsCbs.getMonofasiaRetidaAnt());
    }

    private boolean monoSujeitaRetencao() {
        return Boolean.TRUE.equals(classTribIbsCbs.getMonofasiaSujeitaRetencao());
    }

    /**
     * Mistura de EAC com gasolina A fora do percentual obrigatório, que aciona o
     * gpBioDiferenca. Vem do cClassTrib, igual às demais flags de monofasia.
     */
    private boolean monoDiferencaBio() {
        return Boolean.TRUE.equals(classTribIbsCbs.getIndPercentualDiferencaBioCombustivel());
    }

    /**
     * Valor da diferença de biocombustível do IBS.
     *
     * Em ad rem a NT dá a fórmula (UB89b-10):
     * {@code vIBSDiferenca = qBCBioComb x adRemIBSBioComb}. A alíquota é a do
     * biocombustível, uma coluna própria da Tabela de Combustíveis Sujeitos à
     * Tributação Monofásica — distinta de {@code adRemIBS} (alíquota do produto) e de
     * {@code adRemIBSCombPetro}. Usar a do produto erraria o valor por ordens de
     * grandeza e seria rejeitado com cStat 1227.
     *
     * Em ad valorem (UB94b-10) a fórmula depende também da Tabela de Valores de
     * Referência. Nenhuma das duas tabelas foi publicada, então sem
     * {@link #setAdRemIBSBioComb(BigDecimal)} o valor não é calculado.
     */
    private BigDecimal valorDiferencaBioIBS(BigDecimal qBio, boolean adValorem) {
        if (vIBSDiferenca != null) {
            return vIBSDiferenca;
        }
        if (adValorem || adRemIBSBioComb == null) {
            return BigDecimal.ZERO;
        }
        return valorAdRem(qBio, adRemIBSBioComb);
    }

    /** Equivalente da CBS: regras UB99b-10 (ad rem) e UB104b-10 (ad valorem). */
    private BigDecimal valorDiferencaBioCBS(BigDecimal qBio, boolean adValorem) {
        if (vCBSDiferenca != null) {
            return vCBSDiferenca;
        }
        if (adValorem || adRemCBSBioComb == null) {
            return BigDecimal.ZERO;
        }
        return valorAdRem(qBio, adRemCBSBioComb);
    }

    private TMonofasia.GIBSMonoAdRem montaIbsMonoAdRem(BigDecimal qTrib, BigDecimal qReten, BigDecimal qBio) {
        TMonofasia.GIBSMonoAdRem grupo = new TMonofasia.GIBSMonoAdRem();

        if (monoPadrao()) {
            TMonofasia.GIBSMonoAdRem.GMonoPadrao padrao = new TMonofasia.GIBSMonoAdRem.GMonoPadrao();
            padrao.setQBCMono(ObjetoUtil.getValor4Casas(qTrib));
            padrao.setAdRemIBS(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(adRemIBS)));
            padrao.setVIBSMono(ObjetoUtil.getValor2Casas(valorAdRem(qTrib, adRemIBS)));
            grupo.setGMonoPadrao(padrao);
        }

        if (monoRetidaAnt()) {
            TMonofasia.GIBSMonoAdRem.GMonoRet ret = new TMonofasia.GIBSMonoAdRem.GMonoRet();
            ret.setVIBSMonoRet(ObjetoUtil.getValor2Casas(ObjetoUtil.getOrZero(vIBSMonoRet)));
            grupo.setGMonoRet(ret);
        }

        if (monoSujeitaRetencao()) {
            TMonofasia.GIBSMonoAdRem.GMonoReten reten = new TMonofasia.GIBSMonoAdRem.GMonoReten();
            reten.setQBCMonoReten(ObjetoUtil.getValor4Casas(qReten));
            reten.setAdRemIBSReten(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(aliqRetenIBSAdRem())));
            reten.setVIBSMonoReten(ObjetoUtil.getValor2Casas(valorAdRem(qReten, aliqRetenIBSAdRem())));
            grupo.setGMonoReten(reten);
        }

        if (monoDiferencaBio()) {
            TMonofasia.GIBSMonoAdRem.GpBioDiferenca bio = new TMonofasia.GIBSMonoAdRem.GpBioDiferenca();
            bio.setQBCBioComb(ObjetoUtil.getValor4Casas(qBio));
            bio.setVIBSDiferenca(ObjetoUtil.getValor2Casas(valorDiferencaBioIBS(qBio, false)));
            grupo.setGpBioDiferenca(bio);
        }

        return temAlgumSubgrupo() ? grupo : null;
    }

    private TMonofasia.GCBSMonoAdRem montaCbsMonoAdRem(BigDecimal qTrib, BigDecimal qReten, BigDecimal qBio) {
        TMonofasia.GCBSMonoAdRem grupo = new TMonofasia.GCBSMonoAdRem();

        if (monoPadrao()) {
            TMonofasia.GCBSMonoAdRem.GMonoPadrao padrao = new TMonofasia.GCBSMonoAdRem.GMonoPadrao();
            padrao.setQBCMono(ObjetoUtil.getValor4Casas(qTrib));
            padrao.setAdRemCBS(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(adRemCBS)));
            padrao.setVCBSMono(ObjetoUtil.getValor2Casas(valorAdRem(qTrib, adRemCBS)));
            grupo.setGMonoPadrao(padrao);
        }

        if (monoRetidaAnt()) {
            TMonofasia.GCBSMonoAdRem.GMonoRet ret = new TMonofasia.GCBSMonoAdRem.GMonoRet();
            ret.setVCBSMonoRet(ObjetoUtil.getValor2Casas(ObjetoUtil.getOrZero(vCBSMonoRet)));
            grupo.setGMonoRet(ret);
        }

        if (monoSujeitaRetencao()) {
            TMonofasia.GCBSMonoAdRem.GMonoReten reten = new TMonofasia.GCBSMonoAdRem.GMonoReten();
            reten.setQBCMonoReten(ObjetoUtil.getValor4Casas(qReten));
            reten.setAdRemCBSReten(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(aliqRetenCBSAdRem())));
            reten.setVCBSMonoReten(ObjetoUtil.getValor2Casas(valorAdRem(qReten, aliqRetenCBSAdRem())));
            grupo.setGMonoReten(reten);
        }

        if (monoDiferencaBio()) {
            TMonofasia.GCBSMonoAdRem.GpBioDiferenca bio = new TMonofasia.GCBSMonoAdRem.GpBioDiferenca();
            bio.setQBCBioComb(ObjetoUtil.getValor4Casas(qBio));
            bio.setVCBSDiferenca(ObjetoUtil.getValor2Casas(valorDiferencaBioCBS(qBio, false)));
            grupo.setGpBioDiferenca(bio);
        }

        return temAlgumSubgrupo() ? grupo : null;
    }

    private TMonofasia.GIBSMonoAdValorem montaIbsMonoAdValorem(BigDecimal baseReten, BigDecimal qBio) {
        TMonofasia.GIBSMonoAdValorem grupo = new TMonofasia.GIBSMonoAdValorem();

        if (monoPadrao()) {
            TMonofasia.GIBSMonoAdValorem.GMonoPadrao padrao = new TMonofasia.GIBSMonoAdValorem.GMonoPadrao();
            BigDecimal vUf = valorAdValorem(baseCalculo, pAliqMonoUF);
            BigDecimal vMun = valorAdValorem(baseCalculo, pAliqMonoMun);
            padrao.setVBCMono(ObjetoUtil.getValor2Casas(baseCalculo));
            padrao.setPAliqMonoUF(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(pAliqMonoUF)));
            padrao.setVIBSMonoUF(ObjetoUtil.getValor2Casas(vUf));
            padrao.setPAliqMonoMun(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(pAliqMonoMun)));
            padrao.setVIBSMonoMun(ObjetoUtil.getValor2Casas(vMun));
            padrao.setVIBSMono(ObjetoUtil.getValor2Casas(vUf.add(vMun)));
            grupo.setGMonoPadrao(padrao);
        }

        if (monoRetidaAnt()) {
            TMonofasia.GIBSMonoAdValorem.GMonoRet ret = new TMonofasia.GIBSMonoAdValorem.GMonoRet();
            ret.setVIBSMonoRet(ObjetoUtil.getValor2Casas(ObjetoUtil.getOrZero(vIBSMonoRet)));
            grupo.setGMonoRet(ret);
        }

        if (monoSujeitaRetencao()) {
            TMonofasia.GIBSMonoAdValorem.GMonoReten reten = new TMonofasia.GIBSMonoAdValorem.GMonoReten();
            reten.setVBCMonoReten(ObjetoUtil.getValor2Casas(baseReten));
            reten.setPAliqMonoReten(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(aliqRetenIBSAdValorem())));
            reten.setVIBSMonoReten(ObjetoUtil.getValor2Casas(valorAdValorem(baseReten, aliqRetenIBSAdValorem())));
            grupo.setGMonoReten(reten);
        }

        if (monoDiferencaBio()) {
            TMonofasia.GIBSMonoAdValorem.GpBioDiferenca bio = new TMonofasia.GIBSMonoAdValorem.GpBioDiferenca();
            bio.setQBCBioComb(ObjetoUtil.getValor4Casas(qBio));
            bio.setVIBSDiferenca(ObjetoUtil.getValor2Casas(valorDiferencaBioIBS(qBio, true)));
            grupo.setGpBioDiferenca(bio);
        }

        return temAlgumSubgrupo() ? grupo : null;
    }

    private TMonofasia.GCBSMonoAdValorem montaCbsMonoAdValorem(BigDecimal baseReten, BigDecimal qBio) {
        TMonofasia.GCBSMonoAdValorem grupo = new TMonofasia.GCBSMonoAdValorem();

        if (monoPadrao()) {
            TMonofasia.GCBSMonoAdValorem.GMonoPadrao padrao = new TMonofasia.GCBSMonoAdValorem.GMonoPadrao();
            padrao.setVBCMono(ObjetoUtil.getValor2Casas(baseCalculo));
            padrao.setPAliqMonoCBS(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(pAliqMonoCBS)));
            padrao.setVCBSMono(ObjetoUtil.getValor2Casas(valorAdValorem(baseCalculo, pAliqMonoCBS)));
            grupo.setGMonoPadrao(padrao);
        }

        if (monoRetidaAnt()) {
            TMonofasia.GCBSMonoAdValorem.GMonoRet ret = new TMonofasia.GCBSMonoAdValorem.GMonoRet();
            ret.setVCBSMonoRet(ObjetoUtil.getValor2Casas(ObjetoUtil.getOrZero(vCBSMonoRet)));
            grupo.setGMonoRet(ret);
        }

        if (monoSujeitaRetencao()) {
            TMonofasia.GCBSMonoAdValorem.GMonoReten reten = new TMonofasia.GCBSMonoAdValorem.GMonoReten();
            reten.setVBCMonoReten(ObjetoUtil.getValor2Casas(baseReten));
            reten.setPAliqMonoReten(ObjetoUtil.getValor4Casas(ObjetoUtil.getOrZero(aliqRetenCBSAdValorem())));
            reten.setVCBSMonoReten(ObjetoUtil.getValor2Casas(valorAdValorem(baseReten, aliqRetenCBSAdValorem())));
            grupo.setGMonoReten(reten);
        }

        if (monoDiferencaBio()) {
            TMonofasia.GCBSMonoAdValorem.GpBioDiferenca bio = new TMonofasia.GCBSMonoAdValorem.GpBioDiferenca();
            bio.setQBCBioComb(ObjetoUtil.getValor4Casas(qBio));
            bio.setVCBSDiferenca(ObjetoUtil.getValor2Casas(valorDiferencaBioCBS(qBio, true)));
            grupo.setGpBioDiferenca(bio);
        }

        return temAlgumSubgrupo() ? grupo : null;
    }

    /** Evita emitir wrapper de modalidade vazio quando nenhuma flag do cClassTrib esta ativa. */
    private boolean temAlgumSubgrupo() {
        return monoPadrao() || monoRetidaAnt() || monoSujeitaRetencao() || monoDiferencaBio();
    }

    /**
     * Acumula os tres componentes nos totais da nota e devolve o total do item.
     * Os seis totais alimentam o gMono de {@link #preencheTotaisIbsCsb()}.
     */
    private BigDecimal acumulaMono(String chavePadrao, BigDecimal vPadrao,
                                   String chaveReten, BigDecimal vReten,
                                   String chaveRet, BigDecimal vRet) {
        // Os seis totais da nota sao tags separadas no gMono, entao os tres componentes
        // sao acumulados. Ja o total do item soma apenas padrao e retencao: a NT
        // (UB105a-10 e UB105b-10) define vTotIBSMonoItem = vIBSMono + vIBSMonoReten,
        // sem o retido anteriormente. Incluir o vRet seria rejeitado com cStat 1070/1071.
        mapTotais.merge(chavePadrao, vPadrao, BigDecimal::add);
        mapTotais.merge(chaveReten, vReten, BigDecimal::add);
        mapTotais.merge(chaveRet, vRet, BigDecimal::add);
        return vPadrao.add(vReten);
    }

    private BigDecimal totalIbsMonoAdRem(BigDecimal qTrib, BigDecimal qReten) {
        return acumulaMono(
                TOTAL_IBS_MONO, monoPadrao() ? valorAdRem(qTrib, adRemIBS) : BigDecimal.ZERO,
                TOTAL_IBS_MONO_RETEN, monoSujeitaRetencao()
                        ? valorAdRem(qReten, aliqRetenIBSAdRem()) : BigDecimal.ZERO,
                TOTAL_IBS_MONO_RET, monoRetidaAnt()
                        ? ObjetoUtil.getOrZero(vIBSMonoRet) : BigDecimal.ZERO);
    }

    private BigDecimal totalCbsMonoAdRem(BigDecimal qTrib, BigDecimal qReten) {
        return acumulaMono(
                TOTAL_CBS_MONO, monoPadrao() ? valorAdRem(qTrib, adRemCBS) : BigDecimal.ZERO,
                TOTAL_CBS_MONO_RETEN, monoSujeitaRetencao()
                        ? valorAdRem(qReten, aliqRetenCBSAdRem()) : BigDecimal.ZERO,
                TOTAL_CBS_MONO_RET, monoRetidaAnt()
                        ? ObjetoUtil.getOrZero(vCBSMonoRet) : BigDecimal.ZERO);
    }

    private BigDecimal totalIbsMonoAdValorem(BigDecimal baseReten) {
        BigDecimal padrao = monoPadrao()
                ? valorAdValorem(baseCalculo, pAliqMonoUF).add(valorAdValorem(baseCalculo, pAliqMonoMun))
                : BigDecimal.ZERO;
        return acumulaMono(
                TOTAL_IBS_MONO, padrao,
                TOTAL_IBS_MONO_RETEN, monoSujeitaRetencao()
                        ? valorAdValorem(baseReten, aliqRetenIBSAdValorem()) : BigDecimal.ZERO,
                TOTAL_IBS_MONO_RET, monoRetidaAnt()
                        ? ObjetoUtil.getOrZero(vIBSMonoRet) : BigDecimal.ZERO);
    }

    private BigDecimal totalCbsMonoAdValorem(BigDecimal baseReten) {
        return acumulaMono(
                TOTAL_CBS_MONO, monoPadrao()
                        ? valorAdValorem(baseCalculo, pAliqMonoCBS) : BigDecimal.ZERO,
                TOTAL_CBS_MONO_RETEN, monoSujeitaRetencao()
                        ? valorAdValorem(baseReten, aliqRetenCBSAdValorem()) : BigDecimal.ZERO,
                TOTAL_CBS_MONO_RET, monoRetidaAnt()
                        ? ObjetoUtil.getOrZero(vCBSMonoRet) : BigDecimal.ZERO);
    }

    private boolean deveMontarGrupoIBSCBS() {
        return Boolean.TRUE.equals(cstIbsCbs.getIndIBSCBS())
               || Boolean.TRUE.equals(cstIbsCbs.getIndRedAliq())
               || Boolean.TRUE.equals(cstIbsCbs.getIndDif());
    }

    private TCIBSNFe montarGrupoIBSCBS() {
        TCIBSNFe gIBSCBS = new TCIBSNFe();
        gIBSCBS.setVBC(ObjetoUtil.getValor2Casas(baseCalculo));

        TCIBSNFe.GIBSUF gIBSUF = criarGIBSUF();
        TCIBSNFe.GIBSMun gIBSMun = criarGIBSMun();
        TCIBSNFe.GCBS gCBS = criarGCBS();

        gIBSCBS.setGIBSUF(gIBSUF);
        gIBSCBS.setGIBSMun(gIBSMun);
        gIBSCBS.setGCBS(gCBS);
        gIBSCBS.setVIBS(ObjetoUtil.getValor2Casas(
                new BigDecimal(gIBSUF.getVIBSUF()).add(new BigDecimal(gIBSMun.getVIBSMun()))));

        if (Boolean.TRUE.equals(classTribIbsCbs.getIndTribRegular())) {
            gIBSCBS.setGTribRegular(criarGTribRegular());
        }

        if (compraGov()) {
            gIBSCBS.setGTribCompraGov(criarGTribCompraGov(gIBSUF, gIBSMun, gCBS));
        }

        atualizarTotais(gIBSUF, gIBSMun, gCBS);
        return gIBSCBS;
    }

    private void atualizarTotais(TCIBSNFe.GIBSUF gIBSUF, TCIBSNFe.GIBSMun gIBSMun, TCIBSNFe.GCBS gCBS) {
        mapTotais.merge(TOTAL_BC_IBS_CBS, baseCalculo, BigDecimal::add);
        mapTotais.merge(TOTAL_IBS_UF, new BigDecimal(gIBSUF.getVIBSUF()), BigDecimal::add);
        mapTotais.merge(TOTAL_IBS_MUN, new BigDecimal(gIBSMun.getVIBSMun()), BigDecimal::add);
        mapTotais.merge(TOTAL_CBS, new BigDecimal(gCBS.getVCBS()), BigDecimal::add);
        if (gIBSUF.getGDif() != null) {
            mapTotais.merge(TOTAL_DIFERIMENTO_IBS_UF, new BigDecimal(gIBSUF.getGDif().getVDif()), BigDecimal::add);
        }
        if (gIBSMun.getGDif() != null) {
            mapTotais.merge(TOTAL_DIFERIMENTO_IBS_MUN, new BigDecimal(gIBSMun.getGDif().getVDif()), BigDecimal::add);
        }
        if (gCBS.getGDif() != null) {
            mapTotais.merge(TOTAL_DIFERIMENTO_CBS, new BigDecimal(gCBS.getGDif().getVDif()), BigDecimal::add);
        }
    }

    private void filtraCClasstrib(String cclassTrib, String cclassTribRegular) {
        Optional<AbstractMap.SimpleEntry<CstDTO, ClassificacaoTributariaDTO>> achado =
                buscarCstEClassificacao(cclassTrib);
        cstIbsCbs = achado.map(AbstractMap.SimpleEntry::getKey).orElse(null);
        classTribIbsCbs = achado.map(AbstractMap.SimpleEntry::getValue).orElse(null);

        cstIbsCbsTribRegular = null;
        classTribIbsCbsTribRegular = null;
        if (cclassTribRegular != null && !cclassTribRegular.isEmpty()) {
            Optional<AbstractMap.SimpleEntry<CstDTO, ClassificacaoTributariaDTO>> achadoRegular =
                    buscarCstEClassificacao(cclassTribRegular);
            cstIbsCbsTribRegular = achadoRegular.map(AbstractMap.SimpleEntry::getKey).orElse(null);
            classTribIbsCbsTribRegular = achadoRegular.map(AbstractMap.SimpleEntry::getValue).orElse(null);
        }
    }

    private Optional<AbstractMap.SimpleEntry<CstDTO, ClassificacaoTributariaDTO>> buscarCstEClassificacao(String cclassTrib) {
        return listaCstIbsCbs.stream()
                .flatMap(cst -> cst.getClassificacoesTributarias().stream()
                        .map(classTrib -> new AbstractMap.SimpleEntry<>(cst, classTrib)))
                .filter(entry -> entry.getValue().getCClassTrib().equals(cclassTrib))
                .findFirst();
    }

    private void validaClassTrib(String cclassTrib) throws NfeException {
        if (classTribIbsCbs == null) {
            throw new NfeException("CClassTrib inválido ou não encontrado: " + cclassTrib);
        }

        if (documento.equals(DocumentoEnum.NFE) && Boolean.FALSE.equals(classTribIbsCbs.getIndNFe())) {
            throw new NfeException("CClassTrib não pode ser utilizado para NFe: " + cclassTrib);
        }

        if (documento.equals(DocumentoEnum.NFCE) && Boolean.FALSE.equals(classTribIbsCbs.getIndNFCe())) {
            throw new NfeException("CClassTrib não pode ser utilizado para NFCe: " + cclassTrib);
        }

        if (Boolean.TRUE.equals(classTribIbsCbs.getIndTribRegular()) && classTribIbsCbsTribRegular == null) {
            throw new NfeException("Obrigatório informar Tributação Regular para CClassTrib: " + cclassTrib);
        }
    }

    /** O redutor decide o imposto: fora do formato, para aqui em vez de virar zero. */
    private void validaRedutorCompraGov() throws NfeException {
        if (!compraGov() || pRedutorCompraGov == null) {
            return;
        }
        try {
            new BigDecimal(pRedutorCompraGov.trim());
        } catch (NumberFormatException e) {
            throw new NfeException("pRedutor da compra governamental invalido: '" + pRedutorCompraGov
                    + "'. Use ponto decimal, ex.: 39.7000", e);
        }
    }

    private boolean compraGov() {
        return Boolean.TRUE.equals(classTribIbsCbs.getIndCompraGov())
                || (tpEnteGov != null && !tpEnteGov.trim().isEmpty());
    }

    /**
     * A nota destina o tributo ao ente comprador (LC 214/2025, art. 473). Ver a tabela em
     * {@link #setTpEnteGov(String)}.
     *
     * As regras do IBS (UB18-20 e UB37-20) citam o ano de 2027 inteiro, mas so entram em
     * producao em 26/04/2027, e a da CBS (UB56-20 Excecao 6) vale de 01/03/2027. Aqui as tres
     * seguem o inicio da cobranca: antes dele a aliquota de cada ente, separada, e aceita.
     */
    private boolean comDestinacaoAoEnte() {
        return compraGov()
                && (compraDe(ENTE_UNIAO) || compraDe(ENTE_ESTADO) || compraDe(ENTE_DISTRITO_FEDERAL)
                        || compraDe(ENTE_MUNICIPIO))
                && !dataDasAliquotas().isBefore(INICIO_COBRANCA)
                && dataDasAliquotas().getYear() <= ULTIMO_ANO_DESTINACAO_TRANSICAO;
    }

    private boolean compraDe(String ente) {
        return tpEnteGov != null && ente.equals(tpEnteGov.trim());
    }

    private BigDecimal somaDasAliquotasDoIbs() {
        return ObjetoUtil.getOrZero(pAliqIbsUf).add(ObjetoUtil.getOrZero(pAliqIbsMun));
    }

    private BigDecimal aliqIbsUfDaOperacao() {
        if (!comDestinacaoAoEnte()) {
            return pAliqIbsUf;
        }
        return compraDe(ENTE_ESTADO) || compraDe(ENTE_DISTRITO_FEDERAL)
                ? somaDasAliquotasDoIbs() : BigDecimal.ZERO;
    }

    private BigDecimal aliqIbsMunDaOperacao() {
        if (!comDestinacaoAoEnte()) {
            return pAliqIbsMun;
        }
        return compraDe(ENTE_MUNICIPIO) ? somaDasAliquotasDoIbs() : BigDecimal.ZERO;
    }

    private BigDecimal aliqCbsDaOperacao() {
        return comDestinacaoAoEnte() && compraDe(ENTE_UNIAO)
                ? ObjetoUtil.getOrZero(pAliqCbs).add(somaDasAliquotasDoIbs())
                : pAliqCbs;
    }

    private TCIBSNFe.GIBSUF criarGIBSUF() {
        return criarGrupoImposto(
                aliqIbsUfDaOperacao(),
                pAliqDiferimento,
                classTribIbsCbs.getPRedIBS(),
                TCIBSNFe.GIBSUF::new,
                TCIBSNFe.GIBSUF::setPIBSUF,
                TCIBSNFe.GIBSUF::setGDif,
                TCIBSNFe.GIBSUF::setGRed,
                TCIBSNFe.GIBSUF::setVIBSUF
        );
    }

    private TCIBSNFe.GIBSMun criarGIBSMun() {
        return criarGrupoImposto(
                aliqIbsMunDaOperacao(),
                pAliqDiferimento,
                classTribIbsCbs.getPRedIBS(),
                TCIBSNFe.GIBSMun::new,
                TCIBSNFe.GIBSMun::setPIBSMun,
                TCIBSNFe.GIBSMun::setGDif,
                TCIBSNFe.GIBSMun::setGRed,
                TCIBSNFe.GIBSMun::setVIBSMun
        );
    }

    private TCIBSNFe.GCBS criarGCBS() {
        return criarGrupoImposto(
                aliqCbsDaOperacao(),
                pAliqDiferimento,
                classTribIbsCbs.getPRedCBS(),
                TCIBSNFe.GCBS::new,
                TCIBSNFe.GCBS::setPCBS,
                TCIBSNFe.GCBS::setGDif,
                TCIBSNFe.GCBS::setGRed,
                TCIBSNFe.GCBS::setVCBS
        );
    }

    @FunctionalInterface
    private interface GrupoImpostoFactory<T> {
        T create();
    }

    @FunctionalInterface
    private interface AliquotaSetter<T> {
        void set(T grupo, String valor);
    }

    @FunctionalInterface
    private interface RedutorSetter<T> {
        void set(T grupo, TRed redutor);
    }

    @FunctionalInterface
    private interface DifererimentoSetter<T> {
        void set(T grupo, TDif diferimento);
    }

    @FunctionalInterface
    private interface ValorSetter<T> {
        void set(T grupo, String valor);
    }

    private <T> T criarGrupoImposto(
            BigDecimal aliqPadrao,
            BigDecimal percentualDiferimento,
            BigDecimal percentualReducao,
            GrupoImpostoFactory<T> factory,
            AliquotaSetter<T> aliqSetter,
            DifererimentoSetter<T> difSetter,
            RedutorSetter<T> redSetter,
            ValorSetter<T> valorSetter) {

        T grupo = factory.create();
        BigDecimal aliq = Boolean.TRUE.equals(classTribIbsCbs.getIndTribRegular())
                ? BigDecimal.ZERO
                : ObjetoUtil.getOrZero(aliqPadrao);

        aliqSetter.set(grupo, ObjetoUtil.getValor4Casas(aliq));

        BigDecimal aliqEfet = aliq;

        // na compra governamental o gRed e obrigatorio mesmo que o CST nao tenha reducao,
        // e ai o pRedAliq vai zerado (UB26-20 e UB27-10, e as equivalentes do municipio e da CBS)
        if (Boolean.TRUE.equals(cstIbsCbs.getIndRedAliq()) || compraGov()) {
            TRed gRed = criarRedutor(percentualReducaoDoCst(percentualReducao), aliq);
            redSetter.set(grupo, gRed);
            aliqEfet = new BigDecimal(gRed.getPAliqEfet());
        }

        BigDecimal valor = calcularValorImposto(aliqEfet);

        if (Boolean.TRUE.equals(cstIbsCbs.getIndDif())) {
            BigDecimal percentDif = ObjetoUtil.getOrZero(percentualDiferimento);
            TDif gDif = criarDiferimento(percentDif, aliqEfet);
            difSetter.set(grupo, gDif);
            valor = valor.subtract(new BigDecimal(gDif.getVDif()));
        }

        valorSetter.set(grupo, ObjetoUtil.getValor2Casas(valor));

        return grupo;
    }

    private BigDecimal calcularValorImposto(BigDecimal aliquota) {
        // sem arredondar: a aliquota efetiva tem 4 casas e, dividida por 100, precisa de 6
        return baseCalculo.multiply(aliquota.movePointLeft(2));
    }

    private TTribRegular criarGTribRegular() {
        TTribRegular gTribRegular = new TTribRegular();
        gTribRegular.setCSTReg(cstIbsCbsTribRegular.getCst());
        gTribRegular.setCClassTribReg(classTribIbsCbsTribRegular.getCClassTrib());

        // como seria a tributacao sem a suspensao: com a reducao do cClassTrib regular
        boolean comReducao = Boolean.TRUE.equals(cstIbsCbsTribRegular.getIndRedAliq());
        BigDecimal redIbs = comReducao
                ? ObjetoUtil.getOrZero(classTribIbsCbsTribRegular.getPRedIBS()) : BigDecimal.ZERO;
        BigDecimal redCbs = comReducao
                ? ObjetoUtil.getOrZero(classTribIbsCbsTribRegular.getPRedCBS()) : BigDecimal.ZERO;

        configurarTributoRegular(gTribRegular, redIbs, pAliqIbsUf,
                TTribRegular::setPAliqEfetRegIBSUF, TTribRegular::setVTribRegIBSUF);
        configurarTributoRegular(gTribRegular, redIbs, pAliqIbsMun,
                TTribRegular::setPAliqEfetRegIBSMun, TTribRegular::setVTribRegIBSMun);
        configurarTributoRegular(gTribRegular, redCbs, pAliqCbs,
                TTribRegular::setPAliqEfetRegCBS, TTribRegular::setVTribRegCBS);

        return gTribRegular;
    }

    private void configurarTributoRegular(
            TTribRegular gTribRegular,
            BigDecimal percentualReducao,
            BigDecimal aliquota,
            java.util.function.BiConsumer<TTribRegular, String> aliqSetter,
            java.util.function.BiConsumer<TTribRegular, String> valorSetter) {

        BigDecimal pAliqEfet = aliquotaEfetiva(percentualReducao, ObjetoUtil.getOrZero(aliquota));
        aliqSetter.accept(gTribRegular, ObjetoUtil.getValor4Casas(pAliqEfet));

        BigDecimal valor = calcularValorImposto(pAliqEfet);
        valorSetter.accept(gTribRegular, ObjetoUtil.getValor2Casas(valor));
    }

    /** O pRedAliq do cClassTrib, ou zero quando o CST nao tem reducao de aliquota. */
    private BigDecimal percentualReducaoDoCst(BigDecimal percentualReducao) {
        return Boolean.TRUE.equals(cstIbsCbs.getIndRedAliq())
                ? ObjetoUtil.getOrZero(percentualReducao) : BigDecimal.ZERO;
    }

    private TRed criarRedutor(BigDecimal percentualReducao, BigDecimal aliqOriginal) {
        TRed gRed = new TRed();
        gRed.setPRedAliq(ObjetoUtil.getValor4Casas(percentualReducao));
        gRed.setPAliqEfet(ObjetoUtil.getValor4Casas(aliquotaEfetiva(percentualReducao, aliqOriginal)));
        return gRed;
    }

    /**
     * pAliqEfet = aliquota x (1 - pRedAliq / 100) x (1 - pRedutor / 100), o ultimo fator so na
     * compra governamental (UB28-10, UB47-10 e UB66-10). A NT manda arredondar na 4a casa.
     */
    private BigDecimal aliquotaEfetiva(BigDecimal percentualReducao, BigDecimal aliqOriginal) {
        BigDecimal efetiva = aliqOriginal.multiply(BigDecimal.ONE.subtract(percentualReducao.movePointLeft(2)));
        if (compraGov() && pRedutorCompraGov != null) {
            efetiva = efetiva.multiply(BigDecimal.ONE.subtract(
                    new BigDecimal(pRedutorCompraGov.trim()).movePointLeft(2)));
        }
        return efetiva.setScale(4, RoundingMode.HALF_UP);
    }

    private TDif criarDiferimento(BigDecimal percentualDiferimento, BigDecimal aliqEfet) {
        TDif gDif = new TDif();
        gDif.setPDif(ObjetoUtil.getValor4Casas(percentualDiferimento));
        BigDecimal valorDif = calcularValorImposto(percentualDiferimento).multiply(aliqEfet.movePointLeft(2));
        gDif.setVDif(ObjetoUtil.getValor2Casas(valorDif));
        return gDif;
    }

    @SuppressWarnings("unchecked")
    private void calcularBaseCalculoIBSCBS(TNFe.InfNFe.Det det) {
        BigDecimal vProd = ObjetoUtil.getBigDecimalOrZero(det.getProd().getVProd());
        BigDecimal vFrete = ObjetoUtil.getBigDecimalOrZero(det.getProd().getVFrete());
        BigDecimal vSeg = ObjetoUtil.getBigDecimalOrZero(det.getProd().getVSeg());
        BigDecimal vOutro = ObjetoUtil.getBigDecimalOrZero(det.getProd().getVOutro());
        BigDecimal vDesc = ObjetoUtil.getBigDecimalOrZero(det.getProd().getVDesc());

        List<JAXBElement<?>> impostos = det.getImposto().getContent();

        baseCalculo = vProd
                .add(vFrete)
                .add(vSeg)
                .add(vOutro)
                .subtract(vDesc)
                .add(XmlImpostoUtil.getVII(impostos))
                .add(XmlImpostoUtil.getVIS(impostos))
                .subtract(XmlImpostoUtil.getVPIS(impostos))
                .subtract(XmlImpostoUtil.getVCOFINS(impostos))
                .subtract(XmlImpostoUtil.getVICMS(impostos))
                .subtract(XmlImpostoUtil.getVICMSUFDest(impostos))
                .subtract(XmlImpostoUtil.getVFCP(impostos))
                .subtract(XmlImpostoUtil.getVFCPUFDest(impostos))
                .subtract(XmlImpostoUtil.getVICMSMono(impostos))
                .subtract(XmlImpostoUtil.getVISSQN(impostos));

        mapTotais.merge(TOTAL_IS, XmlImpostoUtil.getVIS(impostos), BigDecimal::add);
    }

    /**
     * Valor total da nota com IBS/CBS/IS (vNFTot).
     *
     * A regra W60-10 define o vNFTot como a soma dos vItem, e o vItem (VB01-10) soma
     * ao valor do produto o vIBS, o vCBS, o vIS e os totais monofásicos do item. Mas a
     * Exceção 1 do VB01-10 manda <b>não somar nenhum deles em 2025 e 2026</b>, e a v1.62
     * da NT diz que <b>até 28/02/2027</b> IBS e CBS não compõem o valor a pagar, porque
     * a cobrança só começa em 01/03/2027. Até lá o vNFTot coincide com o vNF: somado, ele
     * ficaria maior que o pagamento, o que a YA03-10 rejeita na NFC-e (cStat 865).
     *
     * A partir de 01/03/2027 os tributos entram. Da monofasia entram as parcelas padrão e de
     * retenção, as mesmas que compõem o vTotIBSMonoItem (UB105a-10); o retido
     * anteriormente fica de fora, porque já foi cobrado na etapa anterior da cadeia.
     *
     * O vIS vem do grupo IS do próprio item, lido junto com a base de cálculo do
     * IBS/CBS. O ICMSTot não tem campo de Imposto Seletivo, que tem grupo de total
     * próprio (ISTot, W33-10), então o vNF recebido nunca o inclui.
     *
     * A data decide, e precisa ser a do dhEmi da nota: informe por {@link #setDhEmi(String)}.
     * Com {@link #setAnoEmissao(int)}, 2027 inteiro conta como depois do início da cobrança.
     *
     * Com o vItem em todos os itens, o mais seguro é somá-los, que é o que a W60-10 confere.
     * Este método só coincide com a soma se todo item com IS passou pelo montaImpostosDet,
     * se o IBS/CBS devolvido não foi alterado depois e se não há internação da ZFM (nDPI),
     * em que o vII sai do vNF mas não do vItem.
     */
    public BigDecimal calculaVnfTot(String vnf) {
        BigDecimal total = new BigDecimal(vnf);

        if (dataEmissao.isBefore(INICIO_COBRANCA)) {
            return total;
        }

        return total
                .add(mapTotais.getOrDefault(TOTAL_IBS_UF, BigDecimal.ZERO))
                .add(mapTotais.getOrDefault(TOTAL_IBS_MUN, BigDecimal.ZERO))
                .add(mapTotais.getOrDefault(TOTAL_CBS, BigDecimal.ZERO))
                .add(mapTotais.getOrDefault(TOTAL_IS, BigDecimal.ZERO))
                .add(mapTotais.getOrDefault(TOTAL_IBS_MONO, BigDecimal.ZERO))
                .add(mapTotais.getOrDefault(TOTAL_CBS_MONO, BigDecimal.ZERO))
                .add(mapTotais.getOrDefault(TOTAL_IBS_MONO_RETEN, BigDecimal.ZERO))
                .add(mapTotais.getOrDefault(TOTAL_CBS_MONO_RETEN, BigDecimal.ZERO));
    }

    /**
     * Valor total do item (vItem), a participação dele no total da nota, pela VB01-10 e, no
     * faturamento direto de veículo novo (veicProd/tpOp=2), pela VB01-20 da NT 2025.002-RTC:
     *
     * <pre>
     * vProd - vDesc - vICMSDeson (indDeduzDeson=1) + vICMSST + vFCPST + vICMSMonoReten
     *   + vFrete + vSeg + vOutro + vII + vIPI + vIPIDevol
     *   + PIS ST e COFINS ST (indSomaPISST e indSomaCOFINSST = 1)
     *   + vIBS + vCBS + vIS + vTotIBSMonoItem + vTotCBSMonoItem   (de 01/03/2027 em diante)
     * </pre>
     *
     * No faturamento direto ficam de fora o ICMS-ST, o FCP-ST, o ICMS monofásico retido, o
     * IPI devolvido e os totais monofásicos. Os tributos da última linha seguem o mesmo
     * início da cobrança do {@link #calculaVnfTot(String)}.
     *
     * Chame depois de preencher todos os impostos do item, e não só o IBS/CBS: o que for
     * incluído depois não entra. O valor é devolvido, não gravado no det.
     *
     * A partir de 29/03/2027 em homologação e de 26/04/2027 em produção, o vItem é
     * obrigatório em item com gIBSCBS (VB01-05, cStat 1137) e o vNFTot precisa ser a soma
     * dos vItem (W60-10, cStat 1094).
     *
     * Item com indTot=0 entra sem o vProd, que também não compõe o vProd e o vNF da nota
     * (W07-10). A VB01-10 não trata desse caso; a leitura aqui é a da descrição do campo,
     * em que a soma dos itens corresponde ao total da nota.
     *
     * @param det    o item, com o prod e os impostos preenchidos
     * @param ibsCbs o grupo devolvido por {@link #montaImpostosDet(String, TNFe.InfNFe.Det)}
     *               para este item, ou nulo se ele não tem IBS/CBS
     */
    public BigDecimal calculaVItem(TNFe.InfNFe.Det det, TTribNFe ibsCbs) {
        TNFe.InfNFe.Det.Prod prod = det.getProd();
        List<JAXBElement<?>> impostos = det.getImposto().getContent();
        boolean faturamentoDireto = prod.getVeicProd() != null && "2".equals(prod.getVeicProd().getTpOp());

        BigDecimal total = ("0".equals(prod.getIndTot())
                ? BigDecimal.ZERO : ObjetoUtil.getBigDecimalOrZero(prod.getVProd()))
                .subtract(ObjetoUtil.getBigDecimalOrZero(prod.getVDesc()))
                .subtract(XmlImpostoUtil.getVICMSDesonDeduzido(impostos))
                .add(ObjetoUtil.getBigDecimalOrZero(prod.getVFrete()))
                .add(ObjetoUtil.getBigDecimalOrZero(prod.getVSeg()))
                .add(ObjetoUtil.getBigDecimalOrZero(prod.getVOutro()))
                .add(XmlImpostoUtil.getVII(impostos))
                .add(XmlImpostoUtil.getVIPI(impostos))
                .add(XmlImpostoUtil.getVPISSTSomado(impostos))
                .add(XmlImpostoUtil.getVCOFINSSTSomado(impostos));

        if (!faturamentoDireto) {
            total = total
                    .add(XmlImpostoUtil.getVICMSST(impostos))
                    .add(XmlImpostoUtil.getVFCPST(impostos))
                    .add(XmlImpostoUtil.getVICMSMonoReten(impostos));
            if (det.getImpostoDevol() != null && det.getImpostoDevol().getIPI() != null) {
                total = total.add(ObjetoUtil.getBigDecimalOrZero(det.getImpostoDevol().getIPI().getVIPIDevol()));
            }
        }

        if (dataEmissao.isBefore(INICIO_COBRANCA)) {
            return total;
        }

        total = total.add(XmlImpostoUtil.getVIS(impostos));
        if (ibsCbs != null && ibsCbs.getGIBSCBS() != null) {
            total = total
                    .add(ObjetoUtil.getBigDecimalOrZero(ibsCbs.getGIBSCBS().getVIBS()))
                    .add(ObjetoUtil.getBigDecimalOrZero(ibsCbs.getGIBSCBS().getGCBS().getVCBS()));
        }
        if (!faturamentoDireto && ibsCbs != null && ibsCbs.getGIBSCBSMono() != null) {
            total = total
                    .add(ObjetoUtil.getBigDecimalOrZero(ibsCbs.getGIBSCBSMono().getVTotIBSMonoItem()))
                    .add(ObjetoUtil.getBigDecimalOrZero(ibsCbs.getGIBSCBSMono().getVTotCBSMonoItem()));
        }
        return total;
    }

    public TIBSCBSMonoTot preencheTotaisIbsCsb() {
        TIBSCBSMonoTot totalIbsCbs = new TIBSCBSMonoTot();
        totalIbsCbs.setVBCIBSCBS(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_BC_IBS_CBS, BigDecimal.ZERO)));
        totalIbsCbs.setGIBS(criarTotaisIBS());
        totalIbsCbs.setGCBS(criarTotaisCBS());

        BigDecimal ibsMono = mapTotais.getOrDefault(TOTAL_IBS_MONO, BigDecimal.ZERO);
        BigDecimal cbsMono = mapTotais.getOrDefault(TOTAL_CBS_MONO, BigDecimal.ZERO);
        BigDecimal ibsMonoReten = mapTotais.getOrDefault(TOTAL_IBS_MONO_RETEN, BigDecimal.ZERO);
        BigDecimal cbsMonoReten = mapTotais.getOrDefault(TOTAL_CBS_MONO_RETEN, BigDecimal.ZERO);
        BigDecimal ibsMonoRet = mapTotais.getOrDefault(TOTAL_IBS_MONO_RET, BigDecimal.ZERO);
        BigDecimal cbsMonoRet = mapTotais.getOrDefault(TOTAL_CBS_MONO_RET, BigDecimal.ZERO);

        boolean temMono = ibsMono.compareTo(BigDecimal.ZERO) != 0
                          || cbsMono.compareTo(BigDecimal.ZERO) != 0
                          || ibsMonoReten.compareTo(BigDecimal.ZERO) != 0
                          || cbsMonoReten.compareTo(BigDecimal.ZERO) != 0
                          || ibsMonoRet.compareTo(BigDecimal.ZERO) != 0
                          || cbsMonoRet.compareTo(BigDecimal.ZERO) != 0;

        if (temMono) {
            TIBSCBSMonoTot.GMono gMono = new TIBSCBSMonoTot.GMono();
            gMono.setVIBSMono(ObjetoUtil.getValor2Casas(ibsMono));
            gMono.setVCBSMono(ObjetoUtil.getValor2Casas(cbsMono));
            gMono.setVIBSMonoReten(ObjetoUtil.getValor2Casas(ibsMonoReten));
            gMono.setVCBSMonoReten(ObjetoUtil.getValor2Casas(cbsMonoReten));
            gMono.setVIBSMonoRet(ObjetoUtil.getValor2Casas(ibsMonoRet));
            gMono.setVCBSMonoRet(ObjetoUtil.getValor2Casas(cbsMonoRet));
            totalIbsCbs.setGMono(gMono);
        }

        BigDecimal ibsEstCred = mapTotais.getOrDefault(TOTAL_IBS_EST_CRED, BigDecimal.ZERO);
        BigDecimal cbsEstCred = mapTotais.getOrDefault(TOTAL_CBS_EST_CRED, BigDecimal.ZERO);

        if (ibsEstCred.compareTo(BigDecimal.ZERO) != 0 || cbsEstCred.compareTo(BigDecimal.ZERO) != 0) {
            TIBSCBSMonoTot.GEstornoCred gEstorno = new TIBSCBSMonoTot.GEstornoCred();
            gEstorno.setVIBSEstCred(ObjetoUtil.getValor2Casas(ibsEstCred));
            gEstorno.setVCBSEstCred(ObjetoUtil.getValor2Casas(cbsEstCred));
            totalIbsCbs.setGEstornoCred(gEstorno);
        }

        return totalIbsCbs;
    }

    private TIBSCBSMonoTot.GIBS criarTotaisIBS() {
        TIBSCBSMonoTot.GIBS gIbs = new TIBSCBSMonoTot.GIBS();
        gIbs.setGIBSUF(criarGIBSUFTotal());
        gIbs.setGIBSMun(criarGIBSMunTotal());

        BigDecimal totalIBS = mapTotais.getOrDefault(TOTAL_IBS_UF, BigDecimal.ZERO)
                .add(mapTotais.getOrDefault(TOTAL_IBS_MUN, BigDecimal.ZERO));
        gIbs.setVIBS(ObjetoUtil.getValor2Casas(totalIBS));
        gIbs.setVCredPres(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_IBS_CRED_PRES, BigDecimal.ZERO)));
        gIbs.setVCredPresCondSus("0.00");

        return gIbs;
    }

    private TIBSCBSMonoTot.GIBS.GIBSUF criarGIBSUFTotal() {
        TIBSCBSMonoTot.GIBS.GIBSUF gIbsUF = new TIBSCBSMonoTot.GIBS.GIBSUF();
        gIbsUF.setVDif(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_DIFERIMENTO_IBS_UF, BigDecimal.ZERO)));
        gIbsUF.setVDevTrib("0.00");
        gIbsUF.setVIBSUF(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_IBS_UF, BigDecimal.ZERO)));
        return gIbsUF;
    }

    private TIBSCBSMonoTot.GIBS.GIBSMun criarGIBSMunTotal() {
        TIBSCBSMonoTot.GIBS.GIBSMun gIbsMun = new TIBSCBSMonoTot.GIBS.GIBSMun();
        gIbsMun.setVDif(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_DIFERIMENTO_IBS_MUN, BigDecimal.ZERO)));
        gIbsMun.setVDevTrib("0.00");
        gIbsMun.setVIBSMun(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_IBS_MUN, BigDecimal.ZERO)));
        return gIbsMun;
    }

    private TIBSCBSMonoTot.GCBS criarTotaisCBS() {
        TIBSCBSMonoTot.GCBS gCbs = new TIBSCBSMonoTot.GCBS();
        gCbs.setVDif(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_DIFERIMENTO_CBS, BigDecimal.ZERO)));
        gCbs.setVDevTrib("0.00");
        gCbs.setVCBS(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_CBS, BigDecimal.ZERO)));
        gCbs.setVCredPres(ObjetoUtil.getValor2Casas(mapTotais.getOrDefault(TOTAL_CBS_CRED_PRES, BigDecimal.ZERO)));
        gCbs.setVCredPresCondSus("0.00");
        return gCbs;
    }

    private TTransfCred montaTransfCred(TNFe.InfNFe.Det det) {
        TTransfCred transfCred = new TTransfCred();
        transfCred.setCompetApur(competApur);
        BigDecimal ibsUf = calcularValorImposto(ObjetoUtil.getOrZero(pAliqIbsUf))
                .add(calcularValorImposto(ObjetoUtil.getOrZero(pAliqIbsMun)));
        BigDecimal cbs = calcularValorImposto(ObjetoUtil.getOrZero(pAliqCbs));
        transfCred.setVIBS(ObjetoUtil.getValor2Casas(ibsUf));
        transfCred.setVCBS(ObjetoUtil.getValor2Casas(cbs));
        return transfCred;
    }

    private TAjusteCompet montaAjusteCompet(TNFe.InfNFe.Det det) {
        TAjusteCompet ajusteCompet = new TAjusteCompet();
        ajusteCompet.setCompetApur(competApur);
        BigDecimal ibsTotal = calcularValorImposto(ObjetoUtil.getOrZero(pAliqIbsUf))
                .add(calcularValorImposto(ObjetoUtil.getOrZero(pAliqIbsMun)));
        BigDecimal cbs = calcularValorImposto(ObjetoUtil.getOrZero(pAliqCbs));
        ajusteCompet.setVIBS(ObjetoUtil.getValor2Casas(ibsTotal));
        ajusteCompet.setVCBS(ObjetoUtil.getValor2Casas(cbs));
        return ajusteCompet;
    }

    private TEstornoCredNFe montaEstornoCred(TNFe.InfNFe.Det det) {
        TEstornoCredNFe estornoCred = new TEstornoCredNFe();
        BigDecimal ibsTotal = calcularValorImposto(ObjetoUtil.getOrZero(pAliqIbsUf))
                .add(calcularValorImposto(ObjetoUtil.getOrZero(pAliqIbsMun)));
        BigDecimal cbs = calcularValorImposto(ObjetoUtil.getOrZero(pAliqCbs));
        estornoCred.setVIBSEstCred(ObjetoUtil.getValor2Casas(ibsTotal));
        estornoCred.setVCBSEstCred(ObjetoUtil.getValor2Casas(cbs));
        // o valor ja arredondado do item: o total e a soma deles (W59f-10 e W59g-10)
        mapTotais.merge(TOTAL_IBS_EST_CRED, new BigDecimal(estornoCred.getVIBSEstCred()), BigDecimal::add);
        mapTotais.merge(TOTAL_CBS_EST_CRED, new BigDecimal(estornoCred.getVCBSEstCred()), BigDecimal::add);
        return estornoCred;
    }

    private TCredPresOper montaCredPresOper(TNFe.InfNFe.Det det) {
        TCredPresOper credPresOper = new TCredPresOper();
        credPresOper.setVBCCredPres(ObjetoUtil.getValor2Casas(baseCalculo));
        credPresOper.setCCredPres(cCredPres);

        TCredPres ibsCredPres = new TCredPres();
        ibsCredPres.setPCredPres(pCredPresIBS);
        BigDecimal pCredPresIBSBD = ObjetoUtil.getBigDecimalOrZero(pCredPresIBS);
        BigDecimal vCredPresIBS = baseCalculo.multiply(pCredPresIBSBD.movePointLeft(2));
        ibsCredPres.setVCredPres(ObjetoUtil.getValor2Casas(vCredPresIBS));
        credPresOper.setGIBSCredPres(ibsCredPres);

        TCredPres cbsCredPres = new TCredPres();
        cbsCredPres.setPCredPres(pCredPresCBS);
        BigDecimal pCredPresCBSBD = ObjetoUtil.getBigDecimalOrZero(pCredPresCBS);
        BigDecimal vCredPresCBS = baseCalculo.multiply(pCredPresCBSBD.movePointLeft(2));
        cbsCredPres.setVCredPres(ObjetoUtil.getValor2Casas(vCredPresCBS));
        credPresOper.setGCBSCredPres(cbsCredPres);

        mapTotais.merge(TOTAL_IBS_CRED_PRES, new BigDecimal(ibsCredPres.getVCredPres()), BigDecimal::add);
        mapTotais.merge(TOTAL_CBS_CRED_PRES, new BigDecimal(cbsCredPres.getVCredPres()), BigDecimal::add);

        return credPresOper;
    }

    private TCredPresIBSZFM montaCredPresIBSZFM(TNFe.InfNFe.Det det) {
        TCredPresIBSZFM credPresIBSZFM = new TCredPresIBSZFM();
        credPresIBSZFM.setCompetApur(competApur);
        credPresIBSZFM.setTpCredPresIBSZFM(tpCredPresIBSZFM);
        credPresIBSZFM.setVCredPresIBSZFM(ObjetoUtil.getValor2Casas(baseCalculo));
        return credPresIBSZFM;
    }

    /**
     * O que seria devido a cada ente sem a destinacao do art. 473 da LC 214/2025, com as
     * aliquotas ja reduzidas (UB82b a UB82g).
     *
     * A soma dos tres valores precisa fechar com vIBSUF + vIBSMun + vCBS do item, com
     * tolerancia de 0,04 (UB82a-20). Sem a destinacao os valores sao os proprios do item. Com
     * ela, o item tem uma aliquota somada, e as parcelas arredondadas nao somam exatamente
     * ela: a diferenca fica com o tributo do ente comprador, senao passaria da tolerancia em
     * item de valor alto.
     *
     * Excecao: na compra da Uniao, com pRedIBS diferente do pRedCBS, a soma nao fecha, porque
     * o item tem uma reducao so. A NT nao trata o caso, que hoje nao ocorre em NF-e: o unico
     * cClassTrib assim (200025) nao e permitido no modelo.
     */
    private TTribCompraGov criarGTribCompraGov(TCIBSNFe.GIBSUF gIBSUF, TCIBSNFe.GIBSMun gIBSMun,
                                               TCIBSNFe.GCBS gCBS) {
        BigDecimal redIbs = percentualReducaoDoCst(classTribIbsCbs.getPRedIBS());
        BigDecimal redCbs = percentualReducaoDoCst(classTribIbsCbs.getPRedCBS());
        BigDecimal aliqUf = aliquotaSemDestinacao(redIbs, pAliqIbsUf);
        BigDecimal aliqMun = aliquotaSemDestinacao(redIbs, pAliqIbsMun);
        BigDecimal aliqCbs = aliquotaSemDestinacao(redCbs, pAliqCbs);

        BigDecimal vUf = new BigDecimal(gIBSUF.getVIBSUF());
        BigDecimal vMun = new BigDecimal(gIBSMun.getVIBSMun());
        BigDecimal vCbs = new BigDecimal(gCBS.getVCBS());
        if (comDestinacaoAoEnte()) {
            BigDecimal vIbsDoItem = vUf.add(vMun);
            if (compraDe(ENTE_UNIAO)) {
                BigDecimal vCbsDoItem = vCbs;
                vUf = valorSemDestinacao(aliqUf);
                vMun = valorSemDestinacao(aliqMun);
                vCbs = redIbs.compareTo(redCbs) == 0
                        ? vCbsDoItem.subtract(vUf).subtract(vMun)
                        : valorSemDestinacao(aliqCbs);
            } else if (compraDe(ENTE_MUNICIPIO)) {
                vUf = valorSemDestinacao(aliqUf);
                vMun = vIbsDoItem.subtract(vUf);
            } else {
                vMun = valorSemDestinacao(aliqMun);
                vUf = vIbsDoItem.subtract(vMun);
            }
        }

        TTribCompraGov tribCompraGov = new TTribCompraGov();
        tribCompraGov.setPAliqIBSUF(ObjetoUtil.getValor4Casas(aliqUf));
        tribCompraGov.setVTribIBSUF(ObjetoUtil.getValor2Casas(vUf));
        tribCompraGov.setPAliqIBSMun(ObjetoUtil.getValor4Casas(aliqMun));
        tribCompraGov.setVTribIBSMun(ObjetoUtil.getValor2Casas(vMun));
        tribCompraGov.setPAliqCBS(ObjetoUtil.getValor4Casas(aliqCbs));
        tribCompraGov.setVTribCBS(ObjetoUtil.getValor2Casas(vCbs));
        return tribCompraGov;
    }

    /** Com tributacao regular o item sai com aliquota zero, e a composicao acompanha. */
    private BigDecimal aliquotaSemDestinacao(BigDecimal percentualReducao, BigDecimal aliquota) {
        return Boolean.TRUE.equals(classTribIbsCbs.getIndTribRegular())
                ? BigDecimal.ZERO
                : aliquotaEfetiva(percentualReducao, ObjetoUtil.getOrZero(aliquota));
    }

    /** Valor pela aliquota, ja sem a parte diferida, como o vIBSUF, o vIBSMun e o vCBS do item. */
    private BigDecimal valorSemDestinacao(BigDecimal aliquota) {
        BigDecimal valor = calcularValorImposto(aliquota);
        if (Boolean.TRUE.equals(cstIbsCbs.getIndDif())) {
            valor = valor.multiply(BigDecimal.ONE.subtract(
                    ObjetoUtil.getOrZero(pAliqDiferimento).movePointLeft(2)));
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
