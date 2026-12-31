package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.Assinar;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AssinaturaEnum;
import br.com.swconsultoria.nfe.dom.enuns.EventosEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEnvEventoCartaCorrecao;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoCartaCorrecao;

import javax.xml.bind.JAXBException;
import java.util.Collections;
import java.util.List;

/**
 * @author Samuel Oliveira - samuk.exe@hotmail.com
 * Data: 02/03/2019 - 22:51
 */
public class CartaCorrecaoUtil {

    private CartaCorrecaoUtil() {}

    /**
     * MOnta o Evento de CCe unico
     *
     * @param cce
     * @param configuracao
     * @return
     * @throws NfeException
     */
    public static TEnvEventoCartaCorrecao montaCCe(Evento cce, ConfiguracoesNfe configuracao) throws NfeException {
        return montaCCe(Collections.singletonList(cce), configuracao);
    }

    /**
     * MOnta o Evento de CCe em Lote
     *
     * @param listaCCe
     * @param configuracao
     * @return
     * @throws NfeException
     */
    public static TEnvEventoCartaCorrecao montaCCe(List<Evento> listaCCe, ConfiguracoesNfe configuracao) throws NfeException {

        if (listaCCe.size() > 20) {
            throw new NfeException("Podem ser enviados no máximo 20 eventos no Lote.");
        }

        TEnvEventoCartaCorrecao envEvento = new TEnvEventoCartaCorrecao();
        envEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_CCE);
        envEvento.setIdLote("1");

        listaCCe.forEach(cce -> {
            String id = "ID" + EventosEnum.CCE.getCodigo() + cce.getChave() + ChaveUtil.completarComZerosAEsquerda(String.valueOf(cce.getSequencia()), 2);

            TEventoCartaCorrecao evento = new TEventoCartaCorrecao();
            evento.setVersao(ConstantesUtil.VERSAO.EVENTO_CCE);

            TEventoCartaCorrecao.InfEvento infEvento = new TEventoCartaCorrecao.InfEvento();
            infEvento.setId(id);
            infEvento.setCOrgao(configuracao.getEstado().getCodigoUF());
            infEvento.setTpAmb(configuracao.getAmbiente().getCodigo());

            infEvento.setCPF(cce.getCpf());
            infEvento.setCNPJ(cce.getCnpj());

            infEvento.setChNFe(cce.getChave());

            // Altere a Data
            infEvento.setDhEvento(XmlNfeUtil.dataNfe(cce.getDataEvento(), configuracao.getZoneId()));
            infEvento.setTpEvento(EventosEnum.CCE.getCodigo());
            infEvento.setNSeqEvento(String.valueOf(cce.getSequencia()));
            infEvento.setVerEvento(ConstantesUtil.VERSAO.EVENTO_CCE);

            TEventoCartaCorrecao.InfEvento.DetEventoCartaCorrecao detEvento = new TEventoCartaCorrecao.InfEvento.DetEventoCartaCorrecao();
            detEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_CCE);
            detEvento.setDescEvento("Carta de Correcao");

            // Informe a Correção
            detEvento.setXCorrecao(cce.getMotivo());
            detEvento.setXCondUso("A Carta de Correcao e disciplinada pelo paragrafo 1o-A do art. 7o do Convenio S/N, de 15 de dezembro de 1970 e pode ser utilizada para regularizacao de erro ocorrido na emissao de documento fiscal, desde que o erro nao esteja relacionado com: I - as variaveis que determinam o valor do imposto tais como: base de calculo, aliquota, diferenca de preco, quantidade, valor da operacao ou da prestacao; II - a correcao de dados cadastrais que implique mudanca do remetente ou do destinatario; III - a data de emissao ou de saida.");
            infEvento.setDetEvento(detEvento);
            evento.setInfEvento(infEvento);
            envEvento.getEvento().add(evento);
        });

        return envEvento;
    }

    /**
     * Cria o ProcEvento do primeiro retorno do lote. Para lote com mais de um evento, use
     * {@link #criaProcEventoCCe(ConfiguracoesNfe, TEnvEventoCartaCorrecao, TRetEventoCartaCorrecao)} com cada retorno.
     *
     * @param config
     * @param enviEvento
     * @param retorno
     * @return
     * @throws JAXBException
     * @throws NfeException
     */
    public static String criaProcEventoCCe(ConfiguracoesNfe config, TEnvEventoCartaCorrecao enviEvento, TRetEnvEventoCartaCorrecao retorno) throws JAXBException, NfeException {
        return criaProcEventoCCe(config, enviEvento, retorno.getRetEvento().get(0));
    }

    /**
     * Cria o ProcEvento de CCe de um dos eventos do lote
     *
     * @param config
     * @param enviEvento lote enviado
     * @param retorno retorno de um dos eventos do lote
     * @return
     * @throws JAXBException
     * @throws NfeException se o lote tem mais de um evento e não dá para saber qual é o do retorno
     */
    public static String criaProcEventoCCe(ConfiguracoesNfe config, TEnvEventoCartaCorrecao enviEvento, TRetEventoCartaCorrecao retorno) throws JAXBException, NfeException {

        String xml = XmlNfeUtil.objectToXml(enviEvento, config.getEncode());
        xml = xml.replace(" xmlns:ns2=\"http://www.w3.org/2000/09/xmldsig#\"", "")
                .replace("<evento v", "<evento xmlns=\"http://www.portalfiscal.inf.br/nfe\" v");

        String assinado = Assinar.assinaNfe(ConfiguracoesUtil.iniciaConfiguracoes(config), xml, AssinaturaEnum.EVENTO);

        TProcEventoCartaCorrecao procEvento = new TProcEventoCartaCorrecao();
        procEvento.setEvento(eventoDoRetorno(XmlNfeUtil.xmlToObject(assinado, TEnvEventoCartaCorrecao.class).getEvento(), retorno));
        procEvento.setRetEvento(retorno);
        procEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_CCE);

        return XmlNfeUtil.objectToXml(procEvento, config.getEncode());
    }

    /** Evento do lote que corresponde ao retorno: a mesma nota pode ter mais de uma CC-e, com sequências diferentes. */
    private static TEventoCartaCorrecao eventoDoRetorno(List<TEventoCartaCorrecao> eventos, TRetEventoCartaCorrecao retorno) throws NfeException {
        TRetEventoCartaCorrecao.InfEvento infRetorno = retorno.getInfEvento();
        return EventoLoteUtil.eventoDoRetorno(eventos,
                evento -> evento.getInfEvento().getChNFe().equals(infRetorno.getChNFe())
                        && EventoLoteUtil.igualSeInformado(infRetorno.getNSeqEvento(), evento.getInfEvento().getNSeqEvento()),
                infRetorno.getChNFe());
    }
}
