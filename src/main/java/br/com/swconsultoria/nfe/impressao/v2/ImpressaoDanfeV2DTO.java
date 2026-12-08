package br.com.swconsultoria.nfe.impressao.v2;

import br.com.swconsultoria.nfe.exception.DanfeException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * Model responsavel por armazenar as informações da impressão (Thymeleaf): DANFE da NF-e, DANFE NFC-e e CC-e.
 * A fonte de dados é sempre o XML. Obtenha o padrão com {@link ImpressaoDanfeV2Util#impressaoPadraoNFe(String)},
 * {@link ImpressaoDanfeV2Util#impressaoPadraoNFCe(String)} ou {@link ImpressaoDanfeV2Util#impressaoPadraoCCe(String)}.
 * <p>
 * Customizações:
 * <ul>
 *     <li>logo: {@link #setLogo(InputStream)} / {@link #setLogo(byte[])} / {@link #setLogoArquivo(String)};
 *     {@link #removerLogo()} imprime sem logo (setLogo(null) não compila por causa das sobrecargas)</li>
 *     <li>template: caminho de um arquivo .html Thymeleaf próprio no lugar do padrão</li>
 *     <li>parametros: valores livres disponíveis no template como ${parametros.nome}</li>
 *     <li>orientacao e exibirCanhoto (DANFE A4)</li>
 *     <li>larguraPapelMm, margemLateralMm e viaEstabelecimento (DANFE em bobina: NFC-e e Simplificado Tipo 2)</li>
 * </ul>
 */
public class ImpressaoDanfeV2DTO {

    /** Largura padrão da bobina do DANFE NFC-e e do Simplificado Tipo 2, em mm. */
    public static final int LARGURA_PAPEL_PADRAO_MM = 80;
    /** Largura mínima do papel do DANFE em bobina (Ajuste SINIEF 19/16; NT 2026.003 item 3.3), em mm. */
    public static final int LARGURA_PAPEL_MINIMA_MM = 56;
    /**
     * Margem lateral padrão do DANFE em bobina, em mm, de cada lado. A impressora térmica não imprime a borda do papel:
     * a de 80 mm imprime os 72 mm do meio e a de 58 mm, 48 mm. Com 5 mm o conteúdo cabe nessa faixa com folga de 1 mm
     * de cada lado (80 mm) e também quando o driver declara o papel com a largura da faixa impressa e centraliza o PDF.
     */
    public static final double MARGEM_LATERAL_PADRAO_MM = 5;
    /** Margem lateral mínima do DANFE em bobina (NT 2026.003 item 3.3), em mm. */
    public static final double MARGEM_LATERAL_MINIMA_MM = 2;

    private String xml;
    private byte[] logo;
    private String template;
    private OrientacaoDanfeEnum orientacao = OrientacaoDanfeEnum.AUTOMATICA;
    private boolean exibirCanhoto = true;
    private int larguraPapelMm = LARGURA_PAPEL_PADRAO_MM;
    private double margemLateralMm = MARGEM_LATERAL_PADRAO_MM;
    private boolean viaEstabelecimento;
    private Map<String, Object> parametros;

    public String getXml() {
        return xml;
    }

    public void setXml(String xml) {
        this.xml = xml;
    }

    public byte[] getLogo() {
        return logo;
    }

    public void setLogo(byte[] logo) {
        this.logo = logo;
    }

    /**
     * Lê e fecha o InputStream informado.
     */
    public void setLogo(InputStream logo) {
        if (logo == null) {
            this.logo = null;
            return;
        }
        try (InputStream in = logo; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int lidos;
            while ((lidos = in.read(buffer)) != -1) {
                out.write(buffer, 0, lidos);
            }
            this.logo = out.toByteArray();
        } catch (IOException e) {
            throw new DanfeException("Erro ao ler logo", e);
        }
    }

    /**
     * Lê o logo de um arquivo (PNG, JPEG, GIF ou BMP). Caminho nulo/vazio remove o logo.
     */
    public void setLogoArquivo(String caminho) {
        if (caminho == null || caminho.trim().isEmpty()) {
            this.logo = null;
            return;
        }
        try {
            this.logo = Files.readAllBytes(Paths.get(caminho));
        } catch (IOException | InvalidPathException e) {
            throw new DanfeException("Erro ao ler logo " + caminho, e);
        }
    }

    /**
     * Imprime o DANFE sem logo no quadro do emitente.
     */
    public void removerLogo() {
        this.logo = null;
    }

    public String getTemplate() {
        return template;
    }

    /**
     * Caminho de um template Thymeleaf próprio, terminado em .html, .htm ou .xhtml (sem extensão o nome só é
     * procurado no classpath, entre os padrões). Null usa o template padrão do tipo de XML; um dos nomes padrão
     * (ImpressaoDanfeV2Util.TEMPLATE_PADRAO, TEMPLATE_BOBINA, TEMPLATE_CCE) força aquele leiaute.
     * O template pode reaproveitar os fragmentos padrão: th:replace="~{fragmentos :: campo(...)}"
     */
    public void setTemplate(String template) {
        this.template = template;
    }

    public OrientacaoDanfeEnum getOrientacao() {
        return orientacao;
    }

    public void setOrientacao(OrientacaoDanfeEnum orientacao) {
        this.orientacao = orientacao == null ? OrientacaoDanfeEnum.AUTOMATICA : orientacao;
    }

    public boolean isExibirCanhoto() {
        return exibirCanhoto;
    }

    public void setExibirCanhoto(boolean exibirCanhoto) {
        this.exibirCanhoto = exibirCanhoto;
    }

    public int getLarguraPapelMm() {
        return larguraPapelMm;
    }

    /**
     * Largura do papel (bobina) do DANFE NFC-e e do Simplificado Tipo 2, em mm: 80 (padrão), 58 etc. A altura da folha
     * acompanha o conteúdo. Abaixo de 72 mm o QR Code sai centralizado; a partir daí, ao lado da identificação.
     * Não se aplica ao DANFE A4.
     *
     * @throws DanfeException largura menor que {@value #LARGURA_PAPEL_MINIMA_MM} mm (NT 2026.003 item 3.3), ou papel
     *                        estreito demais para a margem já informada em {@link #setMargemLateralMm}
     */
    public void setLarguraPapelMm(int larguraPapelMm) {
        if (larguraPapelMm < LARGURA_PAPEL_MINIMA_MM) {
            throw new DanfeException("Largura do papel do DANFE em bobina menor que "
                    + LARGURA_PAPEL_MINIMA_MM + " mm: " + larguraPapelMm);
        }
        if (margemLateralMm * 4 > larguraPapelMm) {
            throw new DanfeException("Margem lateral de " + margemLateralMm + " mm passa de um quarto do papel de "
                    + larguraPapelMm + " mm: reduza a margem em setMargemLateralMm antes de estreitar o papel");
        }
        this.larguraPapelMm = larguraPapelMm;
    }

    public double getMargemLateralMm() {
        return margemLateralMm;
    }

    /**
     * Margem de cada lado do DANFE em bobina (NFC-e e Simplificado Tipo 2), em mm; padrão
     * {@value #MARGEM_LATERAL_PADRAO_MM}. Aumente se a impressora ainda cortar a lateral (faixa impressa menor que
     * 72 mm no papel de 80 mm); diminua só se ela imprimir até a borda. Não se aplica ao DANFE A4.
     *
     * @throws DanfeException margem menor que {@value #MARGEM_LATERAL_MINIMA_MM} mm (NT 2026.003 item 3.3) ou que
     *                        deixe menos da metade do papel para o conteúdo
     */
    public void setMargemLateralMm(double margemLateralMm) {
        // !(>=) recusa também NaN, que passaria pelas duas comparações
        if (!(margemLateralMm >= MARGEM_LATERAL_MINIMA_MM) || margemLateralMm * 4 > larguraPapelMm) {
            throw new DanfeException("Margem lateral do DANFE em bobina fora do intervalo de "
                    + MARGEM_LATERAL_MINIMA_MM + " mm a um quarto da largura do papel (" + larguraPapelMm + " mm): "
                    + margemLateralMm);
        }
        this.margemLateralMm = margemLateralMm;
    }

    public boolean isViaEstabelecimento() {
        return viaEstabelecimento;
    }

    /**
     * DANFE em bobina (NFC-e ou Simplificado Tipo 2) em contingência: a segunda via, que fica no estabelecimento
     * até a autorização da nota, sai com "Via do Estabelecimento" ao lado da data de emissão (NT 2026.003 item
     * 3.1.9). Sem esta marca, a nota em contingência sai como "Via do Consumidor". Imprima as duas.
     */
    public void setViaEstabelecimento(boolean viaEstabelecimento) {
        this.viaEstabelecimento = viaEstabelecimento;
    }

    public Map<String, Object> getParametros() {
        if (this.parametros == null) {
            this.parametros = new HashMap<>();
        }
        return parametros;
    }
}
