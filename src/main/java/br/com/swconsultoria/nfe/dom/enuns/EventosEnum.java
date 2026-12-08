package br.com.swconsultoria.nfe.dom.enuns;

/**
 * @author Samuel Oliveira - samuk.exe@hotmail.com
 * Data: 02/03/2019 - 22:31
 */
public enum EventosEnum {

    CANCELAMENTO("110111"),
    CANCELAMENTO_SUBSTITUICAO("110112"),
    CANCELAMENTO_EVENTO("110001"),
    CCE("110110"),
    MANIFESTACAO("000000"),
    EPEC("110140"),
    PAGAMENTO_INTEGRAL_CREDITO_PRESUMIDO("112110"),
    IMPORTACAO_ALC_ZFM_NAO_CONVERTIDA("112120"),
    PERECIMENTO_TRANSPORTE_FORNECEDOR("112130"),
    FORNECIMENTO_NAO_REALIZADO_PAGAMENTO_ANTECIPADO("112140"),
    ATUALIZACAO_DATA_PREVISAO_ENTREGA("112150"),
    APROPRIACAO_CREDITO_PRESUMIDO("211110"),
    /**
     * Eliminado pela NT 2025.002 v1.40 e fora da lista da NT 2026.011, que consolida os eventos da Reforma
     * Tributária. Fica para quem ainda consulta eventos antigos.
     */
    @Deprecated
    DESTINACAO_CONSUMO_PESSOAL("211120"),
    /**
     * NT 2026.011: autorizado no Ambiente Nacional, e não na SVRS como os demais eventos da Reforma Tributária.
     */
    APROPRIACAO_CREDITO_CBS_DEVOLUCAO_ANTERIOR_2027("211122", true),
    PERECIMENTO_TRANSPORTE_ADQUIRENTE("211124"),
    ACEITE_DEBITO_NOTA_CREDITO("211128"),
    IMOBILIZACAO_ITEM("211130"),
    ACEITE_CREDITO_NOTA_DEBITO("211134"),
    APROPRIACAO_CREDITO_COMBUSTIVEL("211140"),
    APROPRIACAO_CREDITO_BENS_SERVICOS("211150"),
    MANIFESTACAO_TRANSFERENCIA_CREDITO_IBS("212110"),
    MANIFESTACAO_TRANSFERENCIA_CREDITO_CBS("212120"),
    MANIFESTACAO_FISCO_TRANSFERENCIA_IBS("412120"),
    MANIFESTACAO_FISCO_TRANSFERENCIA_CBS("412130"),
    APRESENTACAO_DESEMBARACO_AREA_INCENTIVADA("412150"),
    CONCLUSAO_DESEMBARACO_AREA_INCENTIVADA("412154");

    private final String codigo;
    private final boolean ambienteNacional;

    EventosEnum(String codigo) {
        this(codigo, false);
    }

    EventosEnum(String codigo, boolean ambienteNacional) {
        this.codigo = codigo;
        this.ambienteNacional = ambienteNacional;
    }

    public String getCodigo() {
        return codigo;
    }

    /**
     * Evento enviado pelo evento genérico ({@code Nfe.eventoGenerico}) que é autorizado no Ambiente Nacional da
     * NF-e, e não na SVRS. O cancelamento dele (110001) vai para o mesmo ambiente.
     */
    public boolean isAmbienteNacional() {
        return ambienteNacional;
    }

    /**
     * Se o evento de código informado é autorizado no Ambiente Nacional (ver {@link #isAmbienteNacional()}).
     * Código desconhecido ou nulo: false.
     */
    public static boolean isAmbienteNacional(String codigo) {
        for (EventosEnum evento : values()) {
            if (evento.codigo.equals(codigo)) {
                return evento.ambienteNacional;
            }
        }
        return false;
    }
}
