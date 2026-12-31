package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.EventoEpec;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.dom.enuns.EventosEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoEpec;
import br.com.swconsultoria.nfe.schemas_eventos.TEventoEpec;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoEpec;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEnvEventoEpec;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoEpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EpecUtilTest {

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

    private Evento novoEpec() {
        EventoEpec epecDetalhe = new EventoEpec();
        epecDetalhe.setTipoNF("1");
        epecDetalhe.setIeEmitente("104282215");
        epecDetalhe.setEstadoDestinatario(EstadosEnum.SP);
        epecDetalhe.setCnpjDestinatario("08944957000360");
        epecDetalhe.setvNF("1000.00");
        epecDetalhe.setvICMS("0.00");
        epecDetalhe.setvST("0.00");

        Evento e = new Evento();
        e.setChave(CHAVE);
        e.setCnpj(CNPJ);
        e.setDataEvento(LocalDateTime.of(2024, 2, 28, 15, 30, 0));
        e.setEventoEpec(epecDetalhe);
        return e;
    }

    @Test
    void montaEpec_unico_retornaTEnvEvento() throws NfeException {
        TEnvEventoEpec resultado = EpecUtil.montaEpec(novoEpec(), config);
        assertNotNull(resultado);
        assertEquals(1, resultado.getEvento().size());
    }

    @Test
    void montaEpec_tpEvento_ehEpec() throws NfeException {
        TEnvEventoEpec resultado = EpecUtil.montaEpec(novoEpec(), config);
        TEventoEpec.InfEvento info = resultado.getEvento().get(0).getInfEvento();
        assertEquals(EventosEnum.EPEC.getCodigo(), info.getTpEvento());
    }

    @Test
    void montaEpec_chaveNFe_preenchida() throws NfeException {
        TEnvEventoEpec resultado = EpecUtil.montaEpec(novoEpec(), config);
        assertEquals(CHAVE, resultado.getEvento().get(0).getInfEvento().getChNFe());
    }

    @Test
    void montaEpec_idComecaComID() throws NfeException {
        TEnvEventoEpec resultado = EpecUtil.montaEpec(novoEpec(), config);
        assertTrue(resultado.getEvento().get(0).getInfEvento().getId().startsWith("ID"));
    }

    @Test
    void montaEpec_descEvento_epec() throws NfeException {
        TEnvEventoEpec resultado = EpecUtil.montaEpec(novoEpec(), config);
        assertEquals("EPEC", resultado.getEvento().get(0).getInfEvento().getDetEvento().getDescEvento());
    }

    @Test
    void montaEpec_lote_retornaMultiplosEventos() throws NfeException {
        List<Evento> lista = new ArrayList<>();
        lista.add(novoEpec());
        lista.add(novoEpec());

        TEnvEventoEpec resultado = EpecUtil.montaEpec(lista, config);
        assertEquals(2, resultado.getEvento().size());
    }

    @Test
    void montaEpec_loteAcimaDe20_lancaExcecao() {
        List<Evento> lista = new ArrayList<>();
        for (int i = 0; i < 21; i++) lista.add(novoEpec());

        assertThrows(NfeException.class, () -> EpecUtil.montaEpec(lista, config));
    }

    @Test
    void montaEpec_ambiente_preenchido() throws NfeException {
        TEnvEventoEpec resultado = EpecUtil.montaEpec(novoEpec(), config);
        assertEquals(AmbienteEnum.HOMOLOGACAO.getCodigo(),
                resultado.getEvento().get(0).getInfEvento().getTpAmb());
    }

    @Test
    void criaProcEventoEpec_lote_usaEventoDaNotaDoRetorno() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoEpec lote = loteComDuasNotas();

        for (String chave : new String[]{CHAVE, OUTRA_CHAVE}) {
            String xml = EpecUtil.criaProcEventoEpec(config, lote, retornoDa(chave));
            TProcEventoEpec proc = XmlNfeUtil.xmlToObject(xml, TProcEventoEpec.class);

            assertEquals(chave, proc.getEvento().getInfEvento().getChNFe());
            assertEquals(chave, proc.getRetEvento().getInfEvento().getChNFe());
            assertTrue(ProcEventoLoteApoio.assinaturaValida(xml));
        }
    }

    @Test
    void criaProcEventoEpec_retornoDoLoteInteiro_usaEventoDoPrimeiroRetorno() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TRetEnvEventoEpec retorno = new TRetEnvEventoEpec();
        retorno.getRetEvento().add(retornoDa(OUTRA_CHAVE));
        retorno.getRetEvento().add(retornoDa(CHAVE));

        TProcEventoEpec proc = XmlNfeUtil.xmlToObject(
                EpecUtil.criaProcEventoEpec(config, loteComDuasNotas(), retorno), TProcEventoEpec.class);

        assertEquals(OUTRA_CHAVE, proc.getEvento().getInfEvento().getChNFe());
        assertEquals(OUTRA_CHAVE, proc.getRetEvento().getInfEvento().getChNFe());
    }

    @Test
    void criaProcEventoEpec_retornoSemChave_lancaExcecao() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoEpec lote = loteComDuasNotas();

        assertThrows(NfeException.class, () -> EpecUtil.criaProcEventoEpec(config, lote, retornoDa(null)));
    }

    private TEnvEventoEpec loteComDuasNotas() throws NfeException {
        Evento outra = novoEpec();
        outra.setChave(OUTRA_CHAVE);
        List<Evento> lista = new ArrayList<>();
        lista.add(novoEpec());
        lista.add(outra);
        return EpecUtil.montaEpec(lista, config);
    }

    private static TRetEventoEpec retornoDa(String chave) {
        TRetEventoEpec.InfEvento infEvento = new TRetEventoEpec.InfEvento();
        infEvento.setChNFe(chave);
        TRetEventoEpec retorno = new TRetEventoEpec();
        retorno.setInfEvento(infEvento);
        return retorno;
    }
}
