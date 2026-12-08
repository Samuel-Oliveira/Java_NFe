
package br.com.swconsultoria.nfe.schemas;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlType;


/**
 * Tipo Crédito Presumido da Operação
 * 
 * <p>Classe Java de TCredPresOper complex type.
 * 
 * <p>O seguinte fragmento do esquema especifica o conteúdo esperado contido dentro desta classe.
 * 
 * <pre>
 * &lt;complexType name="TCredPresOper">
 *   &lt;complexContent>
 *     &lt;restriction base="{http://www.w3.org/2001/XMLSchema}anyType">
 *       &lt;sequence>
 *         &lt;element name="vBCCredPres" type="{http://www.portalfiscal.inf.br/nfe}TDec1302RTC"/>
 *         &lt;element name="cCredPres" type="{http://www.portalfiscal.inf.br/nfe}TcCredPres"/>
 *         &lt;element name="xDecPag" minOccurs="0">
 *           &lt;simpleType>
 *             &lt;restriction base="{http://www.w3.org/2001/XMLSchema}string">
 *               &lt;whiteSpace value="preserve"/>
 *               &lt;enumeration value="Declaro, para fins de apropriação do crédito presumido solicitado, relativo à operação registrada no documento fiscal eletrônico: I - já ter efetuado o pagamento integral do valor da operação ao fornecedor, nos termos do art. 126, § 5º, II, da Lei Complementar nº 214, de 16 de janeiro de 2025; II - estar ciente de que a prestação de declaração falsa sujeita-me às penalidades administrativas e sanções penais previstas na legislação, sem prejuízo do estorno do crédito indevidamente apropriado com os acréscimos legais."/>
 *               &lt;enumeration value="Declaro, para fins de apropriacao do credito presumido solicitado, relativo a operacao registrada no documento fiscal eletronico: I - ja ter efetuado o pagamento integral do valor da operacao ao fornecedor, nos termos do art. 126, paragrafo 5o, II, da Lei Complementar no 214, de 16 de janeiro de 2025; II - estar ciente de que a prestacao de declaracao falsa sujeita-me as penalidades administrativas e sancoes penais previstas na legislacao, sem prejuizo do estorno do credito indevidamente apropriado com os acrescimos legais."/>
 *             &lt;/restriction>
 *           &lt;/simpleType>
 *         &lt;/element>
 *         &lt;element name="gIBSCredPres" type="{http://www.portalfiscal.inf.br/nfe}TCredPres" minOccurs="0"/>
 *         &lt;element name="gCBSCredPres" type="{http://www.portalfiscal.inf.br/nfe}TCredPres" minOccurs="0"/>
 *       &lt;/sequence>
 *     &lt;/restriction>
 *   &lt;/complexContent>
 * &lt;/complexType>
 * </pre>
 * 
 * 
 */
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(name = "TCredPresOper", propOrder = {
    "vbcCredPres",
    "cCredPres",
    "xDecPag",
    "gibsCredPres",
    "gcbsCredPres"
})
public class TCredPresOper {

    @XmlElement(name = "vBCCredPres", required = true)
    protected String vbcCredPres;
    @XmlElement(required = true)
    protected String cCredPres;
    protected String xDecPag;
    @XmlElement(name = "gIBSCredPres")
    protected TCredPres gibsCredPres;
    @XmlElement(name = "gCBSCredPres")
    protected TCredPres gcbsCredPres;

    /**
     * Obtém o valor da propriedade vbcCredPres.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getVBCCredPres() {
        return vbcCredPres;
    }

    /**
     * Define o valor da propriedade vbcCredPres.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setVBCCredPres(String value) {
        this.vbcCredPres = value;
    }

    /**
     * Obtém o valor da propriedade cCredPres.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getCCredPres() {
        return cCredPres;
    }

    /**
     * Define o valor da propriedade cCredPres.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setCCredPres(String value) {
        this.cCredPres = value;
    }

    /**
     * Obtém o valor da propriedade xDecPag.
     * 
     * @return
     *     possible object is
     *     {@link String }
     *     
     */
    public String getXDecPag() {
        return xDecPag;
    }

    /**
     * Define o valor da propriedade xDecPag.
     * 
     * @param value
     *     allowed object is
     *     {@link String }
     *     
     */
    public void setXDecPag(String value) {
        this.xDecPag = value;
    }

    /**
     * Obtém o valor da propriedade gibsCredPres.
     * 
     * @return
     *     possible object is
     *     {@link TCredPres }
     *     
     */
    public TCredPres getGIBSCredPres() {
        return gibsCredPres;
    }

    /**
     * Define o valor da propriedade gibsCredPres.
     * 
     * @param value
     *     allowed object is
     *     {@link TCredPres }
     *     
     */
    public void setGIBSCredPres(TCredPres value) {
        this.gibsCredPres = value;
    }

    /**
     * Obtém o valor da propriedade gcbsCredPres.
     * 
     * @return
     *     possible object is
     *     {@link TCredPres }
     *     
     */
    public TCredPres getGCBSCredPres() {
        return gcbsCredPres;
    }

    /**
     * Define o valor da propriedade gcbsCredPres.
     * 
     * @param value
     *     allowed object is
     *     {@link TCredPres }
     *     
     */
    public void setGCBSCredPres(TCredPres value) {
        this.gcbsCredPres = value;
    }

}
