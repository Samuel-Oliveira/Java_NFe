package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.certificado.CertificadoService;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Base64;

/** Apoio aos testes de procEvento em lote. */
class ProcEventoLoteApoio {

    private ProcEventoLoteApoio() {}

    /** PFX autoassinado e ficticio. */
    static ConfiguracoesNfe configComCertificado() throws Exception {
        byte[] pfx = Files.readAllBytes(Paths.get("src/test/resources/assinar-empresa-a.pfx"));
        return ConfiguracoesNfe.criarConfiguracoes(EstadosEnum.GO, AmbienteEnum.HOMOLOGACAO,
                CertificadoService.certificadoPfxBytes(pfx, "123456"), "schemas");
    }

    /** Confere a assinatura do evento dentro do procEvento, com o certificado que esta no proprio XML. */
    static boolean assinaturaValida(String procEvento) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document doc = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(procEvento.getBytes(StandardCharsets.UTF_8)));

        byte[] x509 = Base64.getMimeDecoder().decode(primeiro(doc, "X509Certificate").getTextContent());
        Certificate certificado = CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(x509));

        DOMValidateContext contexto = new DOMValidateContext(certificado.getPublicKey(), primeiro(doc, "Signature"));
        // A NF-e assina com SHA-1, que a validacao segura dos JDKs novos recusa
        contexto.setProperty("org.jcp.xml.dsig.secureValidation", false);
        contexto.setIdAttributeNS(primeiro(doc, "infEvento"), null, "Id");
        return XMLSignatureFactory.getInstance("DOM").unmarshalXMLSignature(contexto).validate(contexto);
    }

    private static Element primeiro(Document doc, String nome) {
        return (Element) doc.getElementsByTagNameNS("*", nome).item(0);
    }
}
