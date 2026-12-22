package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.certificado.Certificado;
import br.com.swconsultoria.certificado.CertificadoService;
import br.com.swconsultoria.certificado.exception.CertificadoException;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas.TNFe;
import org.junit.jupiter.api.Test;

import java.io.FileNotFoundException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.security.*;
import java.util.Base64;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class NFCeUtilTest {

    @Test
    void geraHashCSRTSucesso() throws NoSuchAlgorithmException {
        String chave = "41180678393592000146558900000006041028190697";
        String csrt = "G8063VRTNDMO886SFNK5LDUDEI24XJ22YIPO";

        assertArrayEquals("aWv6LeEM4X6u4+qBI2OYZ8grigw=".getBytes(StandardCharsets.UTF_8), geraHashCSRTBase64(chave, csrt));
    }

    @Test
    void geraHashCSRTParametrosInvalidos() {
        String chave = "41180678393592000146558900000006041028190697";
        String csrt = "G8063VRTNDMO886SFNK5LDUDEI24XJ22YIPO";

        //Chave Nula
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, ()
                -> geraHashCSRTBase64(null, csrt)
        );
        assertEquals("Chave não deve ser nula ou vazia", exception.getMessage());

        //Chave Com menos Caracteres
        exception = assertThrows(IllegalArgumentException.class, ()
                -> geraHashCSRTBase64("123", csrt)
        );
        assertEquals("Chave deve conter 44 caracteres.", exception.getMessage());

        //CSRC Vazio
        exception = assertThrows(IllegalArgumentException.class, ()
                -> geraHashCSRTBase64(chave, "")
        );
        assertEquals("CSRT não deve ser nulo ou vazio", exception.getMessage());
    }

    private byte[] geraHashCSRTBase64(String chave, String csrt) throws NoSuchAlgorithmException {
        //O XSD é xs:base64Binary e já faz o base64, aqui é uma "simulação" para os testes
        return Base64.getEncoder().encode(NFCeUtil.geraHashCSRT(chave, csrt));
    }

    @Test
    void getCodeQRCodeContingenciaV3Sucesso() throws Exception {
        String chave = "41180678393592000146558900000006041028190697";
        String tpAmp = "2";
        String dhEmi = "2025-07-01T12:37:06-03:00";
        String vNF = "12.34";
        String tpDestRegraQrCode = "2";
        String cpf = "11111111111";
        String dadosAssinar = obterDadosAssinar(chave, tpAmp, dhEmi, vNF, tpDestRegraQrCode, cpf);
        Certificado certificado = obterCertificado();

        String qrcodeGerado = NFCeUtil.getCodeQRCodeContingenciaV3(chave, tpAmp, dhEmi, vNF, tpDestRegraQrCode, cpf,
                "https://fake.it", certificado);
        byte[] assinatura = Base64.getDecoder().decode(qrcodeGerado.split("\\|")[7]);

        assertTrue(isAssinaturaValida(certificado, dadosAssinar, assinatura));
    }

    /**
     * Neste caso da assinatura não bater a Sefaz retorna:
     * 583-Rejeicao: Valor da assinatura do qrCode difere do valor calculado
     */
    @Test
    void getCodeQRCodeContingenciaV3FalhaDadosDivergentes()
            throws FileNotFoundException, URISyntaxException, CertificadoException, NfeException, GeneralSecurityException {
        String chave = "41180678393592000146558900000006041028190697";
        String tpAmp = "2";
        String dhEmi = "2025-07-01T12:37:06-03:00";
        String vNF = "12.34";
        String tpDestRegraQrCode = "2";
        String cpf = "11111111111";

        String dadosAssinar = obterDadosAssinar(chave, tpAmp, dhEmi, vNF, tpDestRegraQrCode, "22222222222");
        Certificado certificado = obterCertificado();

        String qrcodeGerado = NFCeUtil.getCodeQRCodeContingenciaV3(chave, tpAmp, dhEmi, vNF, tpDestRegraQrCode, cpf,
                "https://fake.it", certificado);
        byte[] assinatura = Base64.getDecoder().decode(qrcodeGerado.split("\\|")[7]);

        assertFalse(isAssinaturaValida(certificado, dadosAssinar, assinatura));
    }

    // ---- infNFeSupl da NF-e com DANFE Simplificado Tipo 2 (tpImp=6, NT 2026.002) ----

    private static final String CHAVE_NFE_GO = "52261210732644000128550030000000011000000066";
    private static final String CHAVE_NFE_MG = "31261210732644000128550030000000011000000066";
    private static final String DH_EMI = "2026-12-14T10:15:30-03:00";

    @Test
    void montaInfNFeSuplNfeTipo2OnlineGoHomologacao() throws NfeException {
        TNFe nfe = nfe(CHAVE_NFE_GO, "55", "6", "1", "2", null);

        TNFe.InfNFeSupl supl = NFCeUtil.montaInfNFeSupl(config(EstadosEnum.GO, AmbienteEnum.HOMOLOGACAO), nfe);

        assertEquals("https://nfewebhomolog.sefaz.go.gov.br/nfeweb/sites/nfce/danfeNFCe?p=" + CHAVE_NFE_GO + "|3|2",
                supl.getQrCode());
        assertEquals("http://www.sefaz.go.gov.br/nfce/consulta", supl.getUrlChave());
    }

    @Test
    void montaInfNFeSuplNfeTipo2OnlineMgProducao() throws NfeException {
        TNFe nfe = nfe(CHAVE_NFE_MG, "55", "6", "1", "1", null);

        TNFe.InfNFeSupl supl = NFCeUtil.montaInfNFeSupl(config(EstadosEnum.MG, AmbienteEnum.PRODUCAO), nfe);

        assertEquals("https://portalsped.fazenda.mg.gov.br/portalnfce/sistema/qrcode.xhtml?p=" + CHAVE_NFE_MG + "|3|1",
                supl.getQrCode());
        assertEquals("https://portalsped.fazenda.mg.gov.br/portalnfce", supl.getUrlChave());
    }

    @Test
    void montaInfNFeSuplNfeTipo2ContingenciaOfflineComCnpj() throws Exception {
        TNFe nfe = nfe(CHAVE_NFE_GO, "55", "6", "9", "2", "CNPJ");
        Certificado certificado = obterCertificado();
        ConfiguracoesNfe config = ConfiguracoesNfe.criarConfiguracoes(EstadosEnum.GO, AmbienteEnum.HOMOLOGACAO,
                certificado, null);

        TNFe.InfNFeSupl supl = NFCeUtil.montaInfNFeSupl(config, nfe);

        String dados = CHAVE_NFE_GO + "|3|2|14|100.00|1|32330160000195";
        String prefixo = "https://nfewebhomolog.sefaz.go.gov.br/nfeweb/sites/nfce/danfeNFCe?p=" + dados + "|";
        assertTrue(supl.getQrCode().startsWith(prefixo), supl.getQrCode());
        byte[] assinatura = Base64.getDecoder().decode(supl.getQrCode().substring(prefixo.length()));
        assertTrue(isAssinaturaValida(certificado, dados, assinatura));
        assertEquals("http://www.sefaz.go.gov.br/nfce/consulta", supl.getUrlChave());
    }

    @Test
    void montaInfNFeSuplContingenciaOfflineIdentificaCpfEEstrangeiro() throws Exception {
        Certificado certificado = obterCertificado();
        ConfiguracoesNfe config = ConfiguracoesNfe.criarConfiguracoes(EstadosEnum.MG, AmbienteEnum.PRODUCAO,
                certificado, null);

        String qrCpf = NFCeUtil.montaInfNFeSupl(config, nfe(CHAVE_NFE_MG, "55", "6", "9", "1", "CPF")).getQrCode();
        assertTrue(qrCpf.contains("?p=" + CHAVE_NFE_MG + "|3|1|14|100.00|2|11111111111|"), qrCpf);

        String qrEstrangeiro = NFCeUtil.montaInfNFeSupl(config, nfe(CHAVE_NFE_MG, "55", "6", "9", "1", "EST"))
                .getQrCode();
        // estrangeiro: tp_idDest=3 e idDest vazio (NT 2026.003, tabela 2)
        assertTrue(qrEstrangeiro.contains("?p=" + CHAVE_NFE_MG + "|3|1|14|100.00|3||"), qrEstrangeiro);

        // NFC-e off-line sem destinatario: tp_idDest e idDest vazios
        String chaveNfce = CHAVE_NFE_MG.substring(0, 20) + "65" + CHAVE_NFE_MG.substring(22);
        String qrSemDest = NFCeUtil.montaInfNFeSupl(config, nfe(chaveNfce, "65", "4", "9", "1", null)).getQrCode();
        assertTrue(qrSemDest.contains("?p=" + chaveNfce + "|3|1|14|100.00|||"), qrSemDest);
    }

    @Test
    void montaInfNFeSuplNfceOnline() throws NfeException {
        String chaveNfce = CHAVE_NFE_GO.substring(0, 20) + "65" + CHAVE_NFE_GO.substring(22);
        TNFe nfce = nfe(chaveNfce, "65", "4", "1", "2", null);

        TNFe.InfNFeSupl supl = NFCeUtil.montaInfNFeSupl(config(EstadosEnum.GO, AmbienteEnum.HOMOLOGACAO), nfce);

        assertEquals("https://nfewebhomolog.sefaz.go.gov.br/nfeweb/sites/nfce/danfeNFCe?p=" + chaveNfce + "|3|2",
                supl.getQrCode());
    }

    @Test
    void montaInfNFeSuplRecusaNfeSemTpImp6() {
        TNFe nfe = nfe(CHAVE_NFE_GO, "55", "1", "1", "2", "CNPJ");

        NfeException e = assertThrows(NfeException.class,
                () -> NFCeUtil.montaInfNFeSupl(config(EstadosEnum.GO, AmbienteEnum.HOMOLOGACAO), nfe));
        assertTrue(e.getMessage().contains("tpImp=6"), e.getMessage());
    }

    private static ConfiguracoesNfe config(EstadosEnum estado, AmbienteEnum ambiente) {
        ConfiguracoesNfe config = new ConfiguracoesNfe();
        config.setEstado(estado);
        config.setAmbiente(ambiente);
        return config;
    }

    /** NF-e/NFC-e mínima, só com o que o QR Code usa. tipoDest: CNPJ, CPF, EST (idEstrangeiro) ou null (sem dest). */
    private static TNFe nfe(String chave, String mod, String tpImp, String tpEmis, String tpAmb, String tipoDest) {
        TNFe.InfNFe.Ide ide = new TNFe.InfNFe.Ide();
        ide.setMod(mod);
        ide.setTpImp(tpImp);
        ide.setTpEmis(tpEmis);
        ide.setTpAmb(tpAmb);
        ide.setDhEmi(DH_EMI);

        TNFe.InfNFe.Total.ICMSTot icmsTot = new TNFe.InfNFe.Total.ICMSTot();
        icmsTot.setVNF("100.00");
        TNFe.InfNFe.Total total = new TNFe.InfNFe.Total();
        total.setICMSTot(icmsTot);

        TNFe.InfNFe infNFe = new TNFe.InfNFe();
        infNFe.setId("NFe" + chave);
        infNFe.setIde(ide);
        infNFe.setTotal(total);
        if (tipoDest != null) {
            TNFe.InfNFe.Dest dest = new TNFe.InfNFe.Dest();
            if ("CNPJ".equals(tipoDest)) {
                dest.setCNPJ("32330160000195");
            } else if ("CPF".equals(tipoDest)) {
                dest.setCPF("11111111111");
            } else {
                dest.setIdEstrangeiro("AB123456");
            }
            infNFe.setDest(dest);
        }

        TNFe nfe = new TNFe();
        nfe.setInfNFe(infNFe);
        return nfe;
    }

    private String obterDadosAssinar(String chave, String tpAmp, String dhEmi, String vNF, String tpDestRegraQrCode,
                                     String cpf) {
        //Conforme manual v6.0 QRCode - Assinar apenas Campos 1 ao 7, incluindo os separadores |.
        return String.format("%s|3|%s|%s|%s|%s|%s", chave, tpAmp, dhEmi.substring(8, 10), vNF, tpDestRegraQrCode, cpf);
    }

    private Certificado obterCertificado() throws URISyntaxException, CertificadoException, FileNotFoundException {
        URI uri = Objects.requireNonNull(NFCeUtilTest.class.getClassLoader()
                         .getResource("NAO_UTILIZE.pfx"))
                         .toURI();
        return CertificadoService.certificadoPfx(Paths.get(uri).toString(), "123456");
    }

    private boolean isAssinaturaValida(Certificado certificado, String dadosAssinar, byte[] assinatura)
            throws GeneralSecurityException, CertificadoException {
        Signature verifier = Signature.getInstance("SHA1withRSA");
        KeyStore keyStore = CertificadoService.getKeyStore(certificado);
        PublicKey publicKey = keyStore.getCertificate(certificado.getNome()).getPublicKey();

        verifier.initVerify(publicKey);
        verifier.update(dadosAssinar.getBytes(StandardCharsets.UTF_8));
        return verifier.verify(assinatura);
    }

}