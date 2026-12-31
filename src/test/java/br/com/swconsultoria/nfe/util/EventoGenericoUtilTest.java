package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.dom.enuns.EventosEnum;
import br.com.swconsultoria.nfe.dom.enuns.ServicosEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.DetEvento110001;
import br.com.swconsultoria.nfe.schemas_eventos.DetEvento211122;
import br.com.swconsultoria.nfe.schemas_eventos.DetEvento211134;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoGenerico;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoGenerico;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoGenerico;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Eventos da NT 2026.011 pelo evento genérico: o 211122 (e o cancelamento 110001 dele) é autorizado no Ambiente
 * Nacional, com cOrgao 91; os demais eventos da Reforma Tributária, na SVRS, com o cOrgao da UF.
 */
class EventoGenericoUtilTest {

    private static final String CHAVE = "52261209158456000159550010000731791567812345";
    private static final String CNPJ = "09158456000159";

    private ConfiguracoesNfe config;

    @BeforeEach
    void setUp() {
        config = new ConfiguracoesNfe();
        config.setEstado(EstadosEnum.GO);
        config.setAmbiente(AmbienteEnum.HOMOLOGACAO);
        config.setZoneId(ZoneId.of("America/Sao_Paulo"));
    }

    private Evento evento(Object detEvento) {
        Evento evento = new Evento();
        evento.setChave(CHAVE);
        evento.setCnpj(CNPJ);
        evento.setDataEvento(LocalDateTime.of(2027, 1, 18, 10, 0, 0));
        evento.setSequencia(1);
        evento.setDetEvento(detEvento);
        return evento;
    }

    private static DetEvento211122 creditoCbsDevolucao() {
        DetEvento211122 det = new DetEvento211122();
        det.setVersao("1.00");
        det.setDescEvento("Solicitação de Apropriação de Crédito de CBS relativo a bens recebidos em devolução de vendas anteriores a janeiro/2027");
        det.setCOrgaoAutor("52");
        det.setTpAutor("1");
        det.setVerAplic("1.0");
        DetEvento211122.GCreditoCBS credito = new DetEvento211122.GCreditoCBS();
        credito.setNItem("1");
        credito.setVCredCBS("10.00");
        det.getGCreditoCBS().add(credito);
        return det;
    }

    private static DetEvento211134 aceiteCreditoNotaDebito() {
        DetEvento211134 det = new DetEvento211134();
        det.setVersao("1.00");
        det.setDescEvento("Aceite de crédito na apuração por emissão de nota de débito");
        det.setCOrgaoAutor("52");
        det.setTpAutor("2");
        det.setVerAplic("1.0");
        det.setIndAceitacao("1");
        return det;
    }

    private static DetEvento110001 cancelamentoDe(String tpEventoAut) {
        DetEvento110001 det = new DetEvento110001();
        det.setVersao("1.00");
        det.setDescEvento("Cancelamento de Evento");
        det.setCOrgaoAutor("52");
        det.setVerAplic("1.0");
        det.setTpEventoAut(tpEventoAut);
        det.setNProtEvento("152270000000001");
        return det;
    }

    @Test
    void creditoDeCbsNaDevolucaoVaiParaOAmbienteNacional() throws NfeException {
        TEnvEventoGenerico envio = EventoGenericoUtil.montaEvento(evento(creditoCbsDevolucao()), DetEvento211122.class,
                EventosEnum.APROPRIACAO_CREDITO_CBS_DEVOLUCAO_ANTERIOR_2027, config);

        assertEquals("211122", envio.getEvento().get(0).getInfEvento().getTpEvento());
        assertEquals("91", envio.getEvento().get(0).getInfEvento().getCOrgao(), "Ambiente Nacional");
        assertEquals(ServicosEnum.EVENTO_GENERICO_AN, EventoGenericoUtil.servico(envio));
    }

    @Test
    void demaisEventosDaReformaVaoParaASvrs() throws NfeException {
        TEnvEventoGenerico envio = EventoGenericoUtil.montaEvento(evento(aceiteCreditoNotaDebito()), DetEvento211134.class,
                EventosEnum.ACEITE_CREDITO_NOTA_DEBITO, config);

        assertEquals("211134", envio.getEvento().get(0).getInfEvento().getTpEvento());
        assertEquals("52", envio.getEvento().get(0).getInfEvento().getCOrgao(), "UF do emitente");
        assertEquals(ServicosEnum.EVENTO_GENERICO, EventoGenericoUtil.servico(envio));
    }

    @Test
    void cancelamentoVaiParaOAmbienteDoEventoCancelado() throws NfeException {
        // NT 2026.011, P23-20: o cancelamento do 211122 é rejeitado (1355) fora do Ambiente Nacional
        TEnvEventoGenerico doAn = EventoGenericoUtil.montaEvento(evento(cancelamentoDe("211122")), DetEvento110001.class,
                EventosEnum.CANCELAMENTO_EVENTO, config);
        assertEquals("91", doAn.getEvento().get(0).getInfEvento().getCOrgao());
        assertEquals(ServicosEnum.EVENTO_GENERICO_AN, EventoGenericoUtil.servico(doAn));

        TEnvEventoGenerico daSvrs = EventoGenericoUtil.montaEvento(evento(cancelamentoDe("112130")), DetEvento110001.class,
                EventosEnum.CANCELAMENTO_EVENTO, config);
        assertEquals("52", daSvrs.getEvento().get(0).getInfEvento().getCOrgao());
        assertEquals(ServicosEnum.EVENTO_GENERICO, EventoGenericoUtil.servico(daSvrs));
    }

    @Test
    void loteQueMisturaOsDoisAmbientesEhRecusado() throws NfeException {
        TEnvEventoGenerico lote = EventoGenericoUtil.montaEvento(evento(creditoCbsDevolucao()), DetEvento211122.class,
                EventosEnum.APROPRIACAO_CREDITO_CBS_DEVOLUCAO_ANTERIOR_2027, config);
        lote.getEvento().addAll(EventoGenericoUtil.montaEvento(evento(aceiteCreditoNotaDebito()), DetEvento211134.class,
                EventosEnum.ACEITE_CREDITO_NOTA_DEBITO, config).getEvento());

        NfeException erro = assertThrows(NfeException.class, () -> EventoGenericoUtil.servico(lote));
        assertTrue(erro.getMessage().contains("separadamente"));
    }

    @Test
    void codigosDaNt2026011() {
        assertTrue(EventosEnum.isAmbienteNacional("211122"));
        assertFalse(EventosEnum.isAmbienteNacional("211134"));
        assertFalse(EventosEnum.isAmbienteNacional("412150"));
        assertFalse(EventosEnum.isAmbienteNacional(null));
        assertEquals("211134", EventosEnum.ACEITE_CREDITO_NOTA_DEBITO.getCodigo());
        assertEquals("412150", EventosEnum.APRESENTACAO_DESEMBARACO_AREA_INCENTIVADA.getCodigo());
        assertEquals("412154", EventosEnum.CONCLUSAO_DESEMBARACO_AREA_INCENTIVADA.getCodigo());
    }

    @Test
    void procEventoDoLoteUsaOEventoDoTipoEDaSequenciaDoRetorno() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoGenerico lote = loteDaMesmaNota();

        String[][] retornos = {{"211134", "1"}, {"211134", "2"}, {"110001", "1"}};
        for (String[] esperado : retornos) {
            String xml = EventoGenericoUtil.criaProcEventoGenerico(config, lote, retornoDo(CHAVE, esperado[0], esperado[1]));
            TProcEventoGenerico proc = XmlNfeUtil.xmlToObject(xml, TProcEventoGenerico.class);

            assertEquals(esperado[0], proc.getEvento().getInfEvento().getTpEvento());
            assertEquals(esperado[1], proc.getEvento().getInfEvento().getNSeqEvento());
            assertTrue(ProcEventoLoteApoio.assinaturaValida(xml));
        }
    }

    @Test
    void procEventoDoLoteRecusaRetornoQueNaoIdentificaOEvento() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoGenerico lote = loteDaMesmaNota();

        assertThrows(NfeException.class, () -> EventoGenericoUtil.criaProcEventoGenerico(config, lote, retornoDo(null, "211134", "1")));
        assertThrows(NfeException.class, () -> EventoGenericoUtil.criaProcEventoGenerico(config, lote, retornoDo(CHAVE, null, null)));
    }

    /** Tres eventos da mesma nota: 211134 com sequencias 1 e 2, e o cancelamento 110001. */
    private TEnvEventoGenerico loteDaMesmaNota() throws NfeException {
        Evento segundo = evento(aceiteCreditoNotaDebito());
        segundo.setSequencia(2);
        TEnvEventoGenerico lote = EventoGenericoUtil.montaEvento(evento(aceiteCreditoNotaDebito()), DetEvento211134.class,
                EventosEnum.ACEITE_CREDITO_NOTA_DEBITO, config);
        lote.getEvento().addAll(EventoGenericoUtil.montaEvento(segundo, DetEvento211134.class,
                EventosEnum.ACEITE_CREDITO_NOTA_DEBITO, config).getEvento());
        lote.getEvento().addAll(EventoGenericoUtil.montaEvento(evento(cancelamentoDe("211134")), DetEvento110001.class,
                EventosEnum.CANCELAMENTO_EVENTO, config).getEvento());
        return lote;
    }

    private static TRetEventoGenerico retornoDo(String chave, String tpEvento, String sequencia) {
        TRetEventoGenerico.InfEvento infEvento = new TRetEventoGenerico.InfEvento();
        infEvento.setChNFe(chave);
        infEvento.setTpEvento(tpEvento);
        infEvento.setNSeqEvento(sequencia);
        TRetEventoGenerico retorno = new TRetEventoGenerico();
        retorno.setInfEvento(infEvento);
        return retorno;
    }
}
