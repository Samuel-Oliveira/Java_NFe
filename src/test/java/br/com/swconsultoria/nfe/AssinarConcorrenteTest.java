package br.com.swconsultoria.nfe;

import br.com.swconsultoria.certificado.CertificadoService;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.AssinaturaEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Assina em paralelo com os certificados de duas empresas. Os PFX sao autoassinados e ficticios.
 */
class AssinarConcorrenteTest {

    private static final String SENHA = "123456";
    private static final int THREADS = 8;
    private static final int ASSINATURAS = 400;
    private static final String XML = "<enviNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\">"
            + "<NFe><infNFe Id=\"NFe1\"><ide>1</ide></infNFe></NFe></enviNFe>";

    @Test
    void cadaEmpresaAssinaComOProprioCertificado() throws Exception {
        Empresa[] empresas = {new Empresa("empresa-a"), new Empresa("empresa-b")};
        List<Callable<Boolean>> tarefas = new ArrayList<>();
        for (int i = 0; i < ASSINATURAS; i++) {
            Empresa empresa = empresas[i % empresas.length];
            tarefas.add(() -> empresa.assinou(Assinar.assinaNfe(empresa.config, XML, AssinaturaEnum.NFE)));
        }

        int trocadas = 0;
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        try {
            for (Future<Boolean> assinatura : executor.invokeAll(tarefas)) {
                trocadas += assinatura.get() ? 0 : 1;
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(0, trocadas, "XMLs assinados com a chave ou o certificado de outra empresa");
    }

    private static final class Empresa {

        private final ConfiguracoesNfe config;
        private final X509Certificate certificado;

        private Empresa(String nome) throws Exception {
            byte[] pfx = Files.readAllBytes(Paths.get("src/test/resources/assinar-" + nome + ".pfx"));
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(new ByteArrayInputStream(pfx), SENHA.toCharArray());
            certificado = (X509Certificate) keyStore.getCertificate(nome);
            config = ConfiguracoesNfe.criarConfiguracoes(EstadosEnum.SP, AmbienteEnum.HOMOLOGACAO,
                    CertificadoService.certificadoPfxBytes(pfx, SENHA), "schemas");
        }

        private boolean assinou(String xml) throws Exception {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Document document = factory.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            ((Element) document.getElementsByTagName("infNFe").item(0)).setIdAttribute("Id", true);

            String publicado = document.getElementsByTagNameNS(XMLSignature.XMLNS, "X509Certificate")
                    .item(0).getTextContent().replaceAll("\\s", "");
            DOMValidateContext contexto = new DOMValidateContext(certificado.getPublicKey(),
                    document.getElementsByTagNameNS(XMLSignature.XMLNS, "Signature").item(0));
            // a NF-e assina com SHA-1, que a validacao segura dos JDKs novos recusa
            contexto.setProperty("org.jcp.xml.dsig.secureValidation", Boolean.FALSE);

            return publicado.equals(Base64.getEncoder().encodeToString(certificado.getEncoded()))
                    && XMLSignatureFactory.getInstance("DOM").unmarshalXMLSignature(contexto).validate(contexto);
        }
    }
}
