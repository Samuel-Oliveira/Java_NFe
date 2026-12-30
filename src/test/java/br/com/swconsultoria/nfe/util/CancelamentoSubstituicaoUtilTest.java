package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.certificado.CertificadoService;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.dom.enuns.EventosEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoCancelamentoSubstituicao;
import br.com.swconsultoria.nfe.schemas_eventos.TEventoCancelamentoSubstituicao;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoCancelamentoSubstituicao;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoCancelamentoSubstituicao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CancelamentoSubstituicaoUtilTest {

    private static final String CHAVE           = "52230309158456000159550010000731791567812345";
    private static final String OUTRA_CHAVE = "52230309158456000159550010000731801567812340";
    private static final String CHAVE_SUBST     = "52230309158456000159550010000731801234567890";
    private static final String CNPJ            = "09158456000159";
    private static final String PROTOCOLO       = "352230000123456";
    private static final String MOTIVO          = "Cancelamento por substituicao de NF-e";

    private ConfiguracoesNfe config;

    @BeforeEach
    void setUp() {
        config = new ConfiguracoesNfe();
        config.setEstado(EstadosEnum.GO);
        config.setAmbiente(AmbienteEnum.HOMOLOGACAO);
        config.setZoneId(ZoneId.of("America/Sao_Paulo"));
    }

    private Evento novoEvento() {
        Evento e = new Evento();
        e.setChave(CHAVE);
        e.setCnpj(CNPJ);
        e.setProtocolo(PROTOCOLO);
        e.setMotivo(MOTIVO);
        e.setChaveSusbstituta(CHAVE_SUBST);
        e.setDataEvento(LocalDateTime.of(2024, 1, 20, 11, 0, 0));
        return e;
    }

    @Test
    void montaCancelamento_retornaTEnvEvento() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        assertNotNull(resultado);
        assertEquals(1, resultado.getEvento().size());
    }

    @Test
    void montaCancelamento_tpEvento_ehCancelamentoSubstituicao() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        TEventoCancelamentoSubstituicao.InfEvento info = resultado.getEvento().get(0).getInfEvento();
        assertEquals(EventosEnum.CANCELAMENTO_SUBSTITUICAO.getCodigo(), info.getTpEvento());
    }

    @Test
    void montaCancelamento_idComecaComID() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        assertTrue(resultado.getEvento().get(0).getInfEvento().getId().startsWith("ID"));
    }

    @Test
    void montaCancelamento_chaveNFe_preenchida() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        assertEquals(CHAVE, resultado.getEvento().get(0).getInfEvento().getChNFe());
    }

    @Test
    void montaCancelamento_chaveSubstituta_preenchida() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        assertEquals(CHAVE_SUBST, resultado.getEvento().get(0).getInfEvento().getDetEvento().getChNFeRef());
    }

    @Test
    void montaCancelamento_protocolo_preenchido() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        assertEquals(PROTOCOLO, resultado.getEvento().get(0).getInfEvento().getDetEvento().getNProt());
    }

    @Test
    void montaCancelamento_justificativa_preenchida() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        assertEquals(MOTIVO, resultado.getEvento().get(0).getInfEvento().getDetEvento().getXJust());
    }

    @Test
    void montaCancelamento_descEvento_cancelamentoPorSubstituicao() throws NfeException {
        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(novoEvento(), config);
        assertEquals("Cancelamento por substituicao",
                resultado.getEvento().get(0).getInfEvento().getDetEvento().getDescEvento());
    }

    @Test
    void montaCancelamento_lote_retornaMultiplosEventos() throws NfeException {
        List<Evento> lista = new ArrayList<>();
        lista.add(novoEvento());
        lista.add(novoEvento());

        TEnvEventoCancelamentoSubstituicao resultado = CancelamentoSubstituicaoUtil.montaCancelamento(lista, config);
        assertEquals(2, resultado.getEvento().size());
    }

    @Test
    void montaCancelamento_loteAcimaDe20_lancaExcecao() {
        List<Evento> lista = new ArrayList<>();
        for (int i = 0; i < 21; i++) lista.add(novoEvento());

        assertThrows(NfeException.class, () -> CancelamentoSubstituicaoUtil.montaCancelamento(lista, config));
    }

    @Test
    void criaProcEventoCancelamento_lote_usaEventoDaNotaDoRetorno() throws Exception {
        configuraCertificado();
        TEnvEventoCancelamentoSubstituicao lote = CancelamentoSubstituicaoUtil.montaCancelamento(loteComDuasNotas(), config);

        for (String chave : new String[]{CHAVE, OUTRA_CHAVE}) {
            TProcEventoCancelamentoSubstituicao proc = XmlNfeUtil.xmlToObject(
                    CancelamentoSubstituicaoUtil.criaProcEventoCancelamento(config, lote, retornoDa(chave)), TProcEventoCancelamentoSubstituicao.class);

            assertEquals(chave, proc.getEvento().getInfEvento().getChNFe());
            assertEquals(chave, proc.getRetEvento().getInfEvento().getChNFe());
            assertEquals("#" + proc.getEvento().getInfEvento().getId(),
                    proc.getEvento().getSignature().getSignedInfo().getReference().getURI());
        }
    }

    @Test
    void criaProcEventoCancelamento_retornoDeNotaForaDoLote_lancaExcecao() throws Exception {
        configuraCertificado();
        TEnvEventoCancelamentoSubstituicao lote = CancelamentoSubstituicaoUtil.montaCancelamento(loteComDuasNotas(), config);

        assertThrows(NfeException.class, () -> CancelamentoSubstituicaoUtil.criaProcEventoCancelamento(config, lote, retornoDa(null)));
    }

    private List<Evento> loteComDuasNotas() {
        Evento outra = novoEvento();
        outra.setChave(OUTRA_CHAVE);
        List<Evento> lista = new ArrayList<>();
        lista.add(novoEvento());
        lista.add(outra);
        return lista;
    }

    private static TRetEventoCancelamentoSubstituicao retornoDa(String chave) {
        TRetEventoCancelamentoSubstituicao.InfEvento infEvento = new TRetEventoCancelamentoSubstituicao.InfEvento();
        infEvento.setChNFe(chave);
        TRetEventoCancelamentoSubstituicao retorno = new TRetEventoCancelamentoSubstituicao();
        retorno.setInfEvento(infEvento);
        return retorno;
    }

    /** PFX autoassinado e ficticio. */
    private void configuraCertificado() throws Exception {
        byte[] pfx = Files.readAllBytes(Paths.get("src/test/resources/assinar-empresa-a.pfx"));
        config = ConfiguracoesNfe.criarConfiguracoes(EstadosEnum.GO, AmbienteEnum.HOMOLOGACAO,
                CertificadoService.certificadoPfxBytes(pfx, "123456"), "schemas");
    }
}
