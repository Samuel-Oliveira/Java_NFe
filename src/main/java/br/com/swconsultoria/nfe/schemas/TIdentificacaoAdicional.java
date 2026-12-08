
package br.com.swconsultoria.nfe.schemas;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlType;


/**
 * Tipo Identificação Adicional
 * 
 * <p>Classe Java de TIdentificacaoAdicional complex type.
 * 
 * <p>O seguinte fragmento do esquema especifica o conteúdo esperado contido dentro desta classe.
 * 
 * <pre>
 * &lt;complexType name="TIdentificacaoAdicional">
 *   &lt;complexContent>
 *     &lt;restriction base="{http://www.w3.org/2001/XMLSchema}anyType">
 *       &lt;choice>
 *         &lt;element name="CPFAdicional" type="{http://www.portalfiscal.inf.br/nfe}TCpf"/>
 *         &lt;element name="CNPJAdicional" type="{http://www.portalfiscal.inf.br/nfe}TCnpj"/>
 *       &lt;/choice>
 *     &lt;/restriction>
 *   &lt;/complexContent>
 * &lt;/complexType>
 * </pre>
 * 
 * 
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "TIdentificacaoAdicional", propOrder = {
    "cpfAdicional",
    "cnpjAdicional"
})
public class TIdentificacaoAdicional {

    @XmlElement(name = "CPFAdicional")
    protected String cpfAdicional;
    @XmlElement(name = "CNPJAdicional")
    protected String cnpjAdicional;

    /**
     * Obtém o valor da propriedade cpfAdicional.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getCPFAdicional() {
        return cpfAdicional;
    }

    /**
     * Define o valor da propriedade cpfAdicional.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setCPFAdicional(String value) {
        this.cpfAdicional = value;
    }

    /**
     * Obtém o valor da propriedade cnpjAdicional.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getCNPJAdicional() {
        return cnpjAdicional;
    }

    /**
     * Define o valor da propriedade cnpjAdicional.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setCNPJAdicional(String value) {
        this.cnpjAdicional = value;
    }

}
