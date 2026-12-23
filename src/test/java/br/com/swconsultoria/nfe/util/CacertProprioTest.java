package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.certificado.Certificado;
import br.com.swconsultoria.certificado.CertificadoService;
import br.com.swconsultoria.nfe.dom.ConfiguracoesNfe;
import br.com.swconsultoria.nfe.dom.enuns.AmbienteEnum;
import br.com.swconsultoria.nfe.dom.enuns.EstadosEnum;
import br.com.swconsultoria.nfe.wsdl.NFeStatusServico4.NFeStatusServico4Stub;
import org.apache.axis2.client.Stub;
import org.apache.axis2.transport.http.HTTPConstants;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reusa a mesma configuracao com cacert proprio, sem abrir conexao. O PFX e autoassinado e ficticio.
 */
class CacertProprioTest {

    private static final String URL = "https://localhost/NFeStatusServico4";
    private static final int THREADS = 8;
    private static final int CHAMADAS = 200;

    @Test
    void certificadoGlobalAceitaMaisDeUmaChamada() throws Exception {
        ConfiguracoesNfe config = configuracoes(false);

        ConfiguracoesUtil.iniciaConfiguracoes(config);
        ConfiguracoesUtil.iniciaConfiguracoes(config);
    }

    @Test
    void modoMultithreadingAceitaMaisDeUmaChamada() throws Exception {
        ConfiguracoesNfe config = configuracoes(true);

        // mesma sequencia dos servicos: valida as configuracoes e depois configura o stub
        for (int i = 0; i < 2; i++) {
            ConfiguracoesUtil.iniciaConfiguracoes(config);
            configuraStub(config);
        }
    }

    @Test
    void modoMultithreadingAceitaChamadasSimultaneas() throws Exception {
        ConfiguracoesNfe config = configuracoes(true);
        List<Callable<Void>> tarefas = new ArrayList<>();
        for (int i = 0; i < CHAMADAS; i++) {
            tarefas.add(() -> {
                configuraStub(config);
                return null;
            });
        }

        int falhas = 0;
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        try {
            for (Future<Void> chamada : executor.invokeAll(tarefas)) {
                try {
                    chamada.get();
                } catch (ExecutionException e) {
                    falhas++;
                }
            }
        } finally {
            executor.shutdownNow();
        }

        assertEquals(0, falhas, "chamadas que nao conseguiram ler o cacert");
    }

    @Test
    void getCacertDevolveSempreOConteudoCompleto() throws Exception {
        ConfiguracoesNfe config = configuracoes(false);

        byte[] original;
        try (InputStream cacert = cacert()) {
            original = bytes(cacert);
        }
        assertTrue(original.length > 0);
        assertArrayEquals(original, bytes(config.getCacert()));
        assertArrayEquals(original, bytes(config.getCacert()));

        KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
        trustStore.load(config.getCacert(), "changeit".toCharArray());
        assertTrue(trustStore.size() > 0);
    }

    @Test
    void cacertNuloVoltaAoPadrao() throws Exception {
        ConfiguracoesNfe config = configuracoes(false);
        config.setCacert(null);

        assertNull(config.getCacert());
        ConfiguracoesUtil.iniciaConfiguracoes(config);
    }

    @Test
    void erroDeLeituraDoCacertNaoFicaEscondido() throws Exception {
        ConfiguracoesNfe config = configuracoes(false);
        InputStream ilegivel = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("ilegivel");
            }
        };

        assertThrows(UncheckedIOException.class, () -> config.setCacert(ilegivel));
    }

    private static void configuraStub(ConfiguracoesNfe config) throws Exception {
        Stub stub = new NFeStatusServico4Stub(URL);
        StubUtil.configuraHttpClient(stub, config, URL);
        assertNotNull(stub._getServiceClient().getOptions().getProperty(HTTPConstants.CACHED_HTTP_CLIENT));
    }

    private static ConfiguracoesNfe configuracoes(boolean modoMultithreading) throws Exception {
        Certificado certificado = CertificadoService.certificadoPfxBytes(
                Files.readAllBytes(Paths.get("src/test/resources/assinar-empresa-a.pfx")), "123456");
        certificado.setModoMultithreading(modoMultithreading);
        ConfiguracoesNfe config = ConfiguracoesNfe.criarConfiguracoes(
                EstadosEnum.SP, AmbienteEnum.HOMOLOGACAO, certificado, "schemas");
        config.setCacert(cacert());
        return config;
    }

    private static InputStream cacert() {
        return CertificadoService.class.getResourceAsStream("/cacert");
    }

    private static byte[] bytes(InputStream entrada) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int lidos;
        while ((lidos = entrada.read(buffer)) != -1) {
            saida.write(buffer, 0, lidos);
        }
        return saida.toByteArray();
    }
}
