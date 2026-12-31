package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.dom.enuns.EventosEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEnvEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoCartaCorrecao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CartaCorrecaoUtilTest {

    private static final String CHAVE     = "52230309158456000159550010000731791567812345";
    private static final String OUTRA_CHAVE = "52230309158456000159550010000731801567812340";
    private static final String CNPJ      = "09158456000159";
    private static final String CORRECAO  = "Correcao no campo de endereco do destinatario";

    private ConfiguracoesNfe config;

    @BeforeEach
    void setUp() {
        config = new ConfiguracoesNfe();
        config.setEstado(EstadosEnum.GO);
        config.setAmbiente(AmbienteEnum.HOMOLOGACAO);
        config.setZoneId(ZoneId.of("America/Sao_Paulo"));
    }

    private Evento novoCCe() {
        Evento e = new Evento();
        e.setChave(CHAVE);
        e.setCnpj(CNPJ);
        e.setMotivo(CORRECAO);
        e.setSequencia(1);
        e.setDataEvento(LocalDateTime.of(2024, 3, 10, 9, 0, 0));
        return e;
    }

    @Test
    void montaCCe_unico_retornaTEnvEvento() throws NfeException {
        TEnvEventoCartaCorrecao resultado = CartaCorrecaoUtil.montaCCe(novoCCe(), config);
        assertNotNull(resultado);
        assertEquals(1, resultado.getEvento().size());
    }

    @Test
    void montaCCe_tpEvento_ehCCe() throws NfeException {
        TEnvEventoCartaCorrecao resultado = CartaCorrecaoUtil.montaCCe(novoCCe(), config);
        TEventoCartaCorrecao.InfEvento info = resultado.getEvento().get(0).getInfEvento();
        assertEquals(EventosEnum.CCE.getCodigo(), info.getTpEvento());
    }

    @Test
    void montaCCe_chaveNFe_preenchida() throws NfeException {
        TEnvEventoCartaCorrecao resultado = CartaCorrecaoUtil.montaCCe(novoCCe(), config);
        assertEquals(CHAVE, resultado.getEvento().get(0).getInfEvento().getChNFe());
    }

    @Test
    void montaCCe_correcao_preenchida() throws NfeException {
        TEnvEventoCartaCorrecao resultado = CartaCorrecaoUtil.montaCCe(novoCCe(), config);
        assertEquals(CORRECAO, resultado.getEvento().get(0).getInfEvento().getDetEvento().getXCorrecao());
    }

    @Test
    void montaCCe_descEvento_cartaDeCorrecao() throws NfeException {
        TEnvEventoCartaCorrecao resultado = CartaCorrecaoUtil.montaCCe(novoCCe(), config);
        assertEquals("Carta de Correcao",
                resultado.getEvento().get(0).getInfEvento().getDetEvento().getDescEvento());
    }

    @Test
    void montaCCe_lote_retornaMultiplosEventos() throws NfeException {
        List<Evento> lista = new ArrayList<>();
        lista.add(novoCCe());
        lista.add(novoCCe());

        TEnvEventoCartaCorrecao resultado = CartaCorrecaoUtil.montaCCe(lista, config);
        assertEquals(2, resultado.getEvento().size());
    }

    @Test
    void montaCCe_loteAcimaDe20_lancaExcecao() {
        List<Evento> lista = new ArrayList<>();
        for (int i = 0; i < 21; i++) lista.add(novoCCe());

        assertThrows(NfeException.class, () -> CartaCorrecaoUtil.montaCCe(lista, config));
    }

    @Test
    void montaCCe_idComecaComID() throws NfeException {
        TEnvEventoCartaCorrecao resultado = CartaCorrecaoUtil.montaCCe(novoCCe(), config);
        assertTrue(resultado.getEvento().get(0).getInfEvento().getId().startsWith("ID"));
    }

    @Test
    void criaProcEventoCCe_lote_usaEventoDaNotaEDaSequenciaDoRetorno() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoCartaCorrecao lote = loteComTresCCe();

        String[][] retornos = {{CHAVE, "1"}, {CHAVE, "2"}, {OUTRA_CHAVE, "1"}};
        for (String[] esperado : retornos) {
            String xml = CartaCorrecaoUtil.criaProcEventoCCe(config, lote, retornoDa(esperado[0], esperado[1]));
            TProcEventoCartaCorrecao proc = XmlNfeUtil.xmlToObject(xml, TProcEventoCartaCorrecao.class);

            assertEquals(esperado[0], proc.getEvento().getInfEvento().getChNFe());
            assertEquals(esperado[1], proc.getEvento().getInfEvento().getNSeqEvento());
            assertEquals(esperado[0], proc.getRetEvento().getInfEvento().getChNFe());
            assertTrue(ProcEventoLoteApoio.assinaturaValida(xml));
        }
    }

    @Test
    void criaProcEventoCCe_retornoDoLoteInteiro_usaEventoDoPrimeiroRetorno() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TRetEnvEventoCartaCorrecao retorno = new TRetEnvEventoCartaCorrecao();
        retorno.getRetEvento().add(retornoDa(OUTRA_CHAVE, "1"));
        retorno.getRetEvento().add(retornoDa(CHAVE, "1"));

        TProcEventoCartaCorrecao proc = XmlNfeUtil.xmlToObject(
                CartaCorrecaoUtil.criaProcEventoCCe(config, loteComTresCCe(), retorno), TProcEventoCartaCorrecao.class);

        assertEquals(OUTRA_CHAVE, proc.getEvento().getInfEvento().getChNFe());
        assertEquals(OUTRA_CHAVE, proc.getRetEvento().getInfEvento().getChNFe());
    }

    @Test
    void criaProcEventoCCe_retornoQueNaoIdentificaOEvento_lancaExcecao() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoCartaCorrecao lote = loteComTresCCe();

        assertThrows(NfeException.class, () -> CartaCorrecaoUtil.criaProcEventoCCe(config, lote, retornoDa(null, "1")));
        assertThrows(NfeException.class, () -> CartaCorrecaoUtil.criaProcEventoCCe(config, lote, retornoDa(CHAVE, null)),
                "duas CC-e da mesma nota e retorno sem a sequencia");
    }

    @Test
    void criaProcEventoCCe_eventoUnico_naoDependeDosCamposDoRetorno() throws Exception {
        config = ProcEventoLoteApoio.configComCertificado();
        TEnvEventoCartaCorrecao envio = CartaCorrecaoUtil.montaCCe(novoCCe(), config);

        TProcEventoCartaCorrecao proc = XmlNfeUtil.xmlToObject(
                CartaCorrecaoUtil.criaProcEventoCCe(config, envio, retornoDa(null, null)), TProcEventoCartaCorrecao.class);

        assertEquals(CHAVE, proc.getEvento().getInfEvento().getChNFe());
    }

    /** Duas CC-e da mesma nota, com sequencias 1 e 2, e uma de outra nota. */
    private TEnvEventoCartaCorrecao loteComTresCCe() throws NfeException {
        Evento segunda = novoCCe();
        segunda.setSequencia(2);
        Evento outraNota = novoCCe();
        outraNota.setChave(OUTRA_CHAVE);
        List<Evento> lista = new ArrayList<>();
        lista.add(novoCCe());
        lista.add(segunda);
        lista.add(outraNota);
        return CartaCorrecaoUtil.montaCCe(lista, config);
    }

    private static TRetEventoCartaCorrecao retornoDa(String chave, String sequencia) {
        TRetEventoCartaCorrecao.InfEvento infEvento = new TRetEventoCartaCorrecao.InfEvento();
        infEvento.setChNFe(chave);
        infEvento.setNSeqEvento(sequencia);
        TRetEventoCartaCorrecao retorno = new TRetEventoCartaCorrecao();
        retorno.setInfEvento(infEvento);
        return retorno;
    }
}
