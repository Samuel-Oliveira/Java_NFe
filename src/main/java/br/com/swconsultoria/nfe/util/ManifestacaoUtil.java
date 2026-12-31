package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.Assinar;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.Evento;
import br.com.swconsultoria.nfe.dom.enuns.AssinaturaEnum;
import br.com.swconsultoria.nfe.dom.enuns.ManifestacaoEnum;
import br.com.swconsultoria.nfe.exception.NfeException;
import br.com.swconsultoria.nfe.schemas_eventos.TEnvEventoManifestacao;
import br.com.swconsultoria.nfe.schemas_eventos.TEventoManifestacao;
import br.com.swconsultoria.nfe.schemas_eventos.TProcEventoManifestacao;
import br.com.swconsultoria.nfe.schemas_eventos.TRetEventoManifestacao;

import javax.xml.bind.JAXBException;
import java.util.Collections;
import java.util.List;

/**
 * @author Samuel Oliveira - samuk.exe@hotmail.com
 * Data: 02/03/2019 - 22:51
 */
public class ManifestacaoUtil {

    private ManifestacaoUtil() {}

    /**
     * MOnta o Evento de Manifestacao Unico
     *
     * @param manifesta
     * @param configuracao
     * @return
     * @throws NfeException
     */
    public static TEnvEventoManifestacao montaManifestacao(Evento manifesta, ConfiguracoesNfe configuracao) throws NfeException {
        return montaManifestacao(Collections.singletonList(manifesta), configuracao);
    }

    /**
     * MOnta o Evento de Manifestacao Lote
     *
     * @param listaManifestacao
     * @param configuracao
     * @return
     * @throws NfeException
     */
    public static TEnvEventoManifestacao montaManifestacao(List<Evento> listaManifestacao, ConfiguracoesNfe configuracao) throws NfeException {

        if (listaManifestacao.size() > 20) {
            throw new NfeException("Podem ser enviados no máximo 20 eventos no Lote.");
        }

        TEnvEventoManifestacao enviEvento = new TEnvEventoManifestacao();
        enviEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_MANIFESTAR);
        enviEvento.setIdLote("1");

        listaManifestacao.forEach(manifestacao -> {

            if (manifestacao.getSequencia() == 0) {
                manifestacao.setSequencia(1);
            }

            String id =
                    "ID" + manifestacao.getTipoManifestacao().getCodigo() + manifestacao.getChave() + ChaveUtil.completarComZerosAEsquerda(String.valueOf(manifestacao.getSequencia()), 2);

            TEventoManifestacao evento = new TEventoManifestacao();
            evento.setVersao(ConstantesUtil.VERSAO.EVENTO_MANIFESTAR);

            TEventoManifestacao.InfEvento infEvento = new TEventoManifestacao.InfEvento();
            infEvento.setId(id);
            infEvento.setCOrgao("91");
            infEvento.setTpAmb(configuracao.getAmbiente().getCodigo());

            infEvento.setCPF(manifestacao.getCpf());
            infEvento.setCNPJ(manifestacao.getCnpj());

            infEvento.setChNFe(manifestacao.getChave());
            infEvento.setDhEvento(XmlNfeUtil.dataNfe(manifestacao.getDataEvento(), configuracao.getZoneId()));
            infEvento.setTpEvento(manifestacao.getTipoManifestacao().getCodigo());
            infEvento.setNSeqEvento(String.valueOf(manifestacao.getSequencia()));
            infEvento.setVerEvento(ConstantesUtil.VERSAO.EVENTO_MANIFESTAR);

            TEventoManifestacao.InfEvento.DetEventoManifestacao detEvento = new TEventoManifestacao.InfEvento.DetEventoManifestacao();
            detEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_MANIFESTAR);
            detEvento.setDescEvento(manifestacao.getTipoManifestacao().getValor());
            if (ManifestacaoEnum.OPERACAO_NAO_REALIZADA.equals(manifestacao.getTipoManifestacao())) {
                detEvento.setXJust(manifestacao.getMotivo());
            }
            infEvento.setDetEvento(detEvento);
            evento.setInfEvento(infEvento);
            enviEvento.getEvento().add(evento);
        });

        return enviEvento;
    }

    /**
     * Cria e assina o tag procEventoNFe
     *
     * @param config     Um {@link ConfiguracoesNfe}, interface de configuração da NF-e ou NFC-e.
     * @param enviEvento Um {@link TEnvEventoManifestacao} com a estrutura com a mensagem enviada para o sistema de distribuição.
     * @param retorno    Um {@link TRetEventoManifestacao} com os dados do resultado do Envio de um dos eventos do lote.
     * @return Uma {@link String} retornando um XML de evento assinado.
     * @throws JAXBException
     * @throws NfeException se o lote tem mais de um evento e não dá para saber qual é o do retorno
     */
    public static String criaProcEventoManifestacao(ConfiguracoesNfe config, TEnvEventoManifestacao enviEvento, TRetEventoManifestacao retorno) throws JAXBException, NfeException {

        String xml = XmlNfeUtil.objectToXml(enviEvento, config.getEncode());
        xml = xml.replaceAll(" xmlns:ns2=\"http://www.w3.org/2000/09/xmldsig#\"", "");
        xml = xml.replace("<evento v", "<evento xmlns=\"http://www.portalfiscal.inf.br/nfe\" v");

        String assinado = Assinar.assinaNfe(ConfiguracoesUtil.iniciaConfiguracoes(config), xml, AssinaturaEnum.EVENTO);

        TProcEventoManifestacao procEvento = new TProcEventoManifestacao();
        procEvento.setVersao(ConstantesUtil.VERSAO.EVENTO_MANIFESTAR);
        procEvento.setEvento(eventoDoRetorno(XmlNfeUtil.xmlToObject(assinado, TEnvEventoManifestacao.class).getEvento(), retorno));
        procEvento.setRetEvento(retorno);

        return XmlNfeUtil.objectToXml(procEvento, config.getEncode());
    }

    /** Evento do lote que corresponde ao retorno: a mesma nota pode ter, por exemplo, ciência e confirmação. */
    private static TEventoManifestacao eventoDoRetorno(List<TEventoManifestacao> eventos, TRetEventoManifestacao retorno) throws NfeException {
        TRetEventoManifestacao.InfEvento infRetorno = retorno.getInfEvento();
        return EventoLoteUtil.eventoDoRetorno(eventos,
                evento -> evento.getInfEvento().getChNFe().equals(infRetorno.getChNFe())
                        && EventoLoteUtil.igualSeInformado(infRetorno.getTpEvento(), evento.getInfEvento().getTpEvento())
                        && EventoLoteUtil.mesmaSequencia(infRetorno.getNSeqEvento(), evento.getInfEvento().getNSeqEvento()),
                infRetorno.getChNFe());
    }

}
