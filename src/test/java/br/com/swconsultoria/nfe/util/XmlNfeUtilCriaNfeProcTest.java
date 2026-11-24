package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.schemas.TNfeProc;
import br.com.swconsultoria.nfe.schemas.TEnviNFe;
import br.com.swconsultoria.nfe.schemas.TNFe;
import br.com.swconsultoria.nfe.schemas.TProtNFe;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class XmlNfeUtilCriaNfeProcTest {

    private static final String MOTIVO_733 = "Rejeicao: CFOP de operacao interna e idDest <> 1";

    @Test
    void criaNfeProcComMotivoContendoMenorMaiorNaoDeveLancarExcecao() throws Exception {
        TNFe nfe = new TNFe();
        TNFe.InfNFe infNFe = new TNFe.InfNFe();
        infNFe.setId("NFe52230309158456010159550010000731761567812345");
        infNFe.setVersao("4.00");
        nfe.setInfNFe(infNFe);

        TEnviNFe enviNFe = new TEnviNFe();
        enviNFe.setVersao("4.00");
        enviNFe.setIdLote("1");
        enviNFe.setIndSinc("1");
        enviNFe.getNFe().add(nfe);

        TProtNFe prot = new TProtNFe();
        prot.setVersao("4.00");
        TProtNFe.InfProt infProt = new TProtNFe.InfProt();
        infProt.setTpAmb("2");
        infProt.setVerAplic("SVRS");
        infProt.setDhRecbto("2026-11-24T15:27:00-03:00");
        infProt.setCStat("733");
        infProt.setXMotivo(MOTIVO_733);
        prot.setInfProt(infProt);

        String xml = XmlNfeUtil.criaNfeProc(enviNFe, prot);

        assertTrue(xml.contains("idDest &lt;&gt; 1"), xml);
        TNfeProc proc = XmlNfeUtil.xmlToObject(xml, TNfeProc.class);
        assertEquals(MOTIVO_733, proc.getProtNFe().getInfProt().getXMotivo());
    }

    @Test
    void objectToXmlMantemCdataDoQrCode() throws Exception {
        TNFe.InfNFeSupl supl = new TNFe.InfNFeSupl();
        supl.setQrCode("<![CDATA[https://sefaz/qr?p=1|2&x=<a>]]>");
        supl.setUrlChave("https://sefaz/consulta");
        TNFe nfe = new TNFe();
        nfe.setInfNFeSupl(supl);

        String xml = XmlNfeUtil.objectToXml(nfe);

        assertTrue(xml.contains("<qrCode><![CDATA[https://sefaz/qr?p=1|2&amp;x=<a>]]></qrCode>"), xml);
    }
}
