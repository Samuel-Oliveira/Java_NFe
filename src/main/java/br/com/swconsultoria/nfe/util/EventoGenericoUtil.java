package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.Assinar;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AssinaturaEnum;
import br.com.swconsultoria.nfe.dom.enuns.EventosEnum;
import br.com.swconsultoria.nfe.dom.enuns.ServicosEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoGenerico;
import br.com.swconsultoria.nfe.schemas_eventos.TEventoGenerico;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoGenerico;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoGenerico;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.bind.JAXBException;
import javax.xml.namespace.QName;
import java.util.List;

public class EventoGenericoUtil {

    /** cOrgao do Ambiente Nacional na parte geral do evento (tabela do IBGE, MOC 5.8). */
    static final String ORGAO_AMBIENTE_NACIONAL = "91";

    private EventoGenericoUtil() {}

    /**
     * MOnta o Evento Generico
     *
     * @param evento
     * @param configuracao
     * @return
     * @throws NfeException
     */
    public static TEnvEventoGenerico montaEvento(Evento evento, Class<?> clazz, EventosEnum eventosEnum, ConfiguracoesNfe configuracao) throws NfeException {

        TEnvEventoGenerico enviEvento = new TEnvEventoGenerico();
        enviEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_GENERICO);
        enviEvento.setIdLote("1");

        String id = "ID" + eventosEnum.getCodigo() + evento.getChave()+ ChaveUtil.completarComZerosAEsquerda(String.valueOf(evento.getSequencia()), 2);

        TEventoGenerico eventoGenerico = new TEventoGenerico();
        eventoGenerico.setVersao(ConstantesUtil.VERSAO.EVENTO_GENERICO);

        TEventoGenerico.InfEvento infoEvento = new TEventoGenerico.InfEvento();
        infoEvento.setId(id);
        infoEvento.setChNFe(evento.getChave());
        infoEvento.setCOrgao(String.valueOf(configuracao.getEstado().getCodigoUF()));
        infoEvento.setTpAmb(configuracao.getAmbiente().getCodigo());

        infoEvento.setCPF(evento.getCpf());
        infoEvento.setCNPJ(evento.getCnpj());

        infoEvento.setDhEvento(XmlNfeUtil.dataNfe(evento.getDataEvento(), configuracao.getZoneId()));
        infoEvento.setTpEvento(eventosEnum.getCodigo());
        infoEvento.setNSeqEvento(String.valueOf(evento.getSequencia()));
        infoEvento.setVerEvento(ConstantesUtil.VERSAO.EVENTO_GENERICO);

        TEventoGenerico.InfEvento.DetEventoGenerico detEvento = new TEventoGenerico.InfEvento.DetEventoGenerico();
        Element element = XmlNfeUtil.objectToElement(evento. getDetEvento(), clazz);
        detEvento.getOtherAttributes().put(new QName("versao"), element.getAttribute("versao"));

        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                detEvento.getAny().add((Element) child);
            }
        }

        infoEvento.setDetEvento(detEvento);
        if (EventosEnum.isAmbienteNacional(codigoQueDefineAmbiente(infoEvento))) {
            infoEvento.setCOrgao(ORGAO_AMBIENTE_NACIONAL);
        }

        eventoGenerico.setInfEvento(infoEvento);
        enviEvento.getEvento().add(eventoGenerico);

        return enviEvento;
    }

    /**
     * Serviço de envio do lote: {@link ServicosEnum#EVENTO_GENERICO_AN} quando os eventos são autorizados no Ambiente
     * Nacional (211122 da NT 2026.011, e o cancelamento 110001 dele), {@link ServicosEnum#EVENTO_GENERICO} (SVRS)
     * nos demais casos.
     *
     * @throws NfeException se o lote mistura eventos dos dois ambientes, que precisam de envios separados
     */
    public static ServicosEnum servico(TEnvEventoGenerico enviEvento) throws NfeException {
        Boolean nacional = null;
        for (TEventoGenerico evento : enviEvento.getEvento()) {
            String codigo = evento.getInfEvento() == null ? null : codigoQueDefineAmbiente(evento.getInfEvento());
            boolean deste = EventosEnum.isAmbienteNacional(codigo);
            if (nacional != null && nacional != deste) {
                throw new NfeException("O lote mistura eventos do Ambiente Nacional (211122) com eventos da SVRS:"
                        + " envie cada evento separadamente.");
            }
            nacional = deste;
        }
        return Boolean.TRUE.equals(nacional) ? ServicosEnum.EVENTO_GENERICO_AN : ServicosEnum.EVENTO_GENERICO;
    }

    /**
     * Código do evento que define o ambiente de autorização: o tpEvento ou, no cancelamento de evento (110001), o
     * tpEventoAut do evento cancelado, que vai para o mesmo ambiente dele (NT 2026.011, regra P23-20).
     */
    static String codigoQueDefineAmbiente(TEventoGenerico.InfEvento infEvento) {
        String tpEvento = infEvento.getTpEvento();
        if (!EventosEnum.CANCELAMENTO_EVENTO.getCodigo().equals(tpEvento) || infEvento.getDetEvento() == null) {
            return tpEvento;
        }
        for (Element filho : infEvento.getDetEvento().getAny()) {
            String nome = filho.getLocalName() != null ? filho.getLocalName() : filho.getNodeName();
            if ("tpEventoAut".equals(nome)) {
                return filho.getTextContent().trim();
            }
        }
        return tpEvento;
    }

    /**
     * Cria o ProcEvento de Generico
     *
     * @param config
     * @param enviEvento
     * @param retorno retorno de um dos eventos do lote
     * @return
     * @throws JAXBException
     * @throws NfeException se o lote tem mais de um evento e não dá para saber qual é o do retorno
     */
    public static String criaProcEventoGenerico(ConfiguracoesNfe config, TEnvEventoGenerico enviEvento, TRetEventoGenerico retorno) throws JAXBException, NfeException {

        String xml = XmlNfeUtil.objectToXml(enviEvento, config.getEncode());
        xml = xml.replace(" xmlns:ns2=\"http://www.w3.org/2000/09/xmldsig#\"", "")
                .replace("<evento v", "<evento xmlns=\"http://www.portalfiscal.inf.br/nfe\" v")
                .replace("<detEvento v", "<detEvento xmlns=\"http://www.portalfiscal.inf.br/nfe\" v");

        String assinado = Assinar.assinaNfe(ConfiguracoesUtil.iniciaConfiguracoes(config), xml, AssinaturaEnum.EVENTO);

        TProcEventoGenerico procEvento = new TProcEventoGenerico();
        procEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_GENERICO);
        procEvento.setEvento(eventoDoRetorno(XmlNfeUtil.xmlToObject(assinado, TEnvEventoGenerico.class).getEvento(), retorno));
        procEvento.setRetEvento(retorno);

        return XmlNfeUtil.objectToXml(procEvento, config.getEncode());
    }

    /** Evento do lote que corresponde ao retorno: a mesma nota pode ter eventos de tipos ou sequências diferentes. */
    private static TEventoGenerico eventoDoRetorno(List<TEventoGenerico> eventos, TRetEventoGenerico retorno) throws NfeException {
        TRetEventoGenerico.InfEvento infRetorno = retorno.getInfEvento();
        return EventoLoteUtil.eventoDoRetorno(eventos,
                evento -> evento.getInfEvento().getChNFe().equals(infRetorno.getChNFe())
                        && EventoLoteUtil.igualSeInformado(infRetorno.getTpEvento(), evento.getInfEvento().getTpEvento())
                        && EventoLoteUtil.igualSeInformado(infRetorno.getNSeqEvento(), evento.getInfEvento().getNSeqEvento()),
                infRetorno.getChNFe());
    }

}
