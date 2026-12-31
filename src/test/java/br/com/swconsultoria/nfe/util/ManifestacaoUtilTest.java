package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.dom.enuns.ManifestacaoEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoManifestacao;
import br.com.swconsultoria.nfe.schemas_eventos.TEventoManifestacao;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoManifestacao;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoManifestacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ManifestacaoUtilTest {

    private static final String CHAVE = "52230309158456000159550010000731791567812345";
    private static final String OUTRA_CHAVE = "52230309158456000159550010000731801567812340";
    private static final String CNPJ  = "09158456000159";

    private ConfiguracoesNfe config;

    @BeforeEach
    void setUp() {
        config = new ConfiguracoesNfe();
        config.setEstado(EstadosEnum.GO);
        config.setAmbiente(AmbienteEnum.HOMOLOGACAO);
        config.setZoneId(ZoneId.of("America/Sao_Paulo"));
    }

    private Evento novoEvento(ManifestacaoEnum tipo) {
        Evento e = new Evento();
        e.setChave(CHAVE);
        e.setCnpj(CNPJ);
        e.setTipoManifestacao(tipo);
        e.setSequencia(1);
        e.setDataEvento(LocalDateTime.of(2024, 4, 1, 12, 0, 0));
        return e;
    }

    @Test
    void montaManifestacao_confirmacao_retornaTEnvEvento() throws NfeException {
        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(
                novoEvento(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO), config);
        assertNotNull(resultado);
        assertEquals(1, resultado.getEvento().size());
    }

    @Test
    void montaManifestacao_tpEvento_confirmacao() throws NfeException {
        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(
                novoEvento(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO), config);
        TEventoManifestacao.InfEvento info = resultado.getEvento().get(0).getInfEvento();
        assertEquals(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO.getCodigo(), info.getTpEvento());
    }

    @Test
    void montaManifestacao_ciencia_tpEvento() throws NfeException {
        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(
                novoEvento(ManifestacaoEnum.CIENCIA_DA_OPERACAO), config);
        assertEquals(ManifestacaoEnum.CIENCIA_DA_OPERACAO.getCodigo(),
                resultado.getEvento().get(0).getInfEvento().getTpEvento());
    }

    @Test
    void montaManifestacao_desconhecimento_tpEvento() throws NfeException {
        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(
                novoEvento(ManifestacaoEnum.DESCONHECIMENTO_DA_OPERACAO), config);
        assertEquals(ManifestacaoEnum.DESCONHECIMENTO_DA_OPERACAO.getCodigo(),
                resultado.getEvento().get(0).getInfEvento().getTpEvento());
    }

    @Test
    void montaManifestacao_operacaoNaoRealizada_comJustificativa() throws NfeException {
        Evento e = novoEvento(ManifestacaoEnum.OPERACAO_NAO_REALIZADA);
        e.setMotivo("Mercadoria nao recebida");

        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(e, config);
        TEventoManifestacao.InfEvento.DetEventoManifestacao det = resultado.getEvento().get(0).getInfEvento().getDetEvento();
        assertEquals("Mercadoria nao recebida", det.getXJust());
    }

    @Test
    void montaManifestacao_sequenciaZero_usaUm() throws NfeException {
        Evento e = novoEvento(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO);
        e.setSequencia(0); // deve ser corrigido para 1

        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(e, config);
        assertEquals("1", resultado.getEvento().get(0).getInfEvento().getNSeqEvento());
    }

    @Test
    void montaManifestacao_lote_retornaMultiplosEventos() throws NfeException {
        List<Evento> lista = new ArrayList<>();
        lista.add(novoEvento(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO));
        lista.add(novoEvento(ManifestacaoEnum.CIENCIA_DA_OPERACAO));

        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(lista, config);
        assertEquals(2, resultado.getEvento().size());
    }

    @Test
    void montaManifestacao_loteAcimaDe20_lancaExcecao() {
        List<Evento> lista = new ArrayList<>();
        for (int i = 0; i < 21; i++)
            lista.add(novoEvento(ManifestacaoEnum.CIENCIA_DA_OPERACAO));

        assertThrows(NfeException.class, () -> ManifestacaoUtil.montaManifestacao(lista, config));
    }

    @Test
    void montaManifestacao_chaveNFe_preenchida() throws NfeException {
        TEnvEventoManifestacao resultado = ManifestacaoUtil.montaManifestacao(
                novoEvento(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO), config);
        assertEquals(CHAVE, resultado.getEvento().get(0).getInfEvento().getChNFe());
    }

    @Test
    void criaProcEventoManifestacao_lote_usaEventoDaNotaEDoTipoDoRetorno() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoManifestacao lote = loteComTresManifestacoes();

        // a sequencia do retorno pode vir como "1" ou "01"
        String[][] retornos = {{CHAVE, "210210", "1"}, {CHAVE, "210200", "01"}, {OUTRA_CHAVE, "210200", "1"}};
        for (String[] esperado : retornos) {
            String xml = ManifestacaoUtil.criaProcEventoManifestacao(config, lote, retornoDa(esperado[0], esperado[1], esperado[2]));
            TProcEventoManifestacao proc = XmlNfeUtil.xmlToObject(xml, TProcEventoManifestacao.class);

            assertEquals(esperado[0], proc.getEvento().getInfEvento().getChNFe());
            assertEquals(esperado[1], proc.getEvento().getInfEvento().getTpEvento());
            assertEquals(esperado[0], proc.getRetEvento().getInfEvento().getChNFe());
            assertTrue(ProcEventoLoteApoio.assinaturaValida(xml));
        }
    }

    @Test
    void criaProcEventoManifestacao_retornoQueNaoIdentificaOEvento_lancaExcecao() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoManifestacao lote = loteComTresManifestacoes();

        assertThrows(NfeException.class, () -> ManifestacaoUtil.criaProcEventoManifestacao(config, lote, retornoDa(null, "210210", "1")));
        assertThrows(NfeException.class, () -> ManifestacaoUtil.criaProcEventoManifestacao(config, lote, retornoDa(CHAVE, null, "1")),
                "duas manifestacoes da mesma nota e retorno sem o tipo");
    }

    @Test
    void criaProcEventoManifestacao_eventoUnico_naoSaiSemOEvento() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoManifestacao envio = ManifestacaoUtil.montaManifestacao(novoEvento(ManifestacaoEnum.CIENCIA_DA_OPERACAO), config);

        TProcEventoManifestacao proc = XmlNfeUtil.xmlToObject(
                ManifestacaoUtil.criaProcEventoManifestacao(config, envio, retornoDa(null, null, null)), TProcEventoManifestacao.class);

        assertNotNull(proc.getEvento());
        assertEquals(CHAVE, proc.getEvento().getInfEvento().getChNFe());
    }

    /** Ciencia e confirmacao da mesma nota, e confirmacao de outra. */
    private TEnvEventoManifestacao loteComTresManifestacoes() throws NfeException {
        Evento outraNota = novoEvento(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO);
        outraNota.setChave(OUTRA_CHAVE);
        List<Evento> lista = new ArrayList<>();
        lista.add(novoEvento(ManifestacaoEnum.CIENCIA_DA_OPERACAO));
        lista.add(novoEvento(ManifestacaoEnum.CONFIRMACAO_DA_OPERACAO));
        lista.add(outraNota);
        return ManifestacaoUtil.montaManifestacao(lista, config);
    }

    private static TRetEventoManifestacao retornoDa(String chave, String tpEvento, String sequencia) {
        TRetEventoManifestacao.InfEvento infEvento = new TRetEventoManifestacao.InfEvento();
        infEvento.setChNFe(chave);
        infEvento.setTpEvento(tpEvento);
        infEvento.setNSeqEvento(sequencia);
        TRetEventoManifestacao retorno = new TRetEventoManifestacao();
        retorno.setInfEvento(infEvento);
        return retorno;
    }
}
