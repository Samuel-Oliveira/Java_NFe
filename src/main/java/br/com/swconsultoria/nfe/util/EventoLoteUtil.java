package br.com.swconsultoria.nfe.util;

import br.com.swconsultoria.nfe.exception.NfeException;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Localiza no lote enviado o evento a que um retorno se refere. */
class EventoLoteUtil {

    private EventoLoteUtil() {}

    /**
     * Com um único evento no lote, devolve esse evento.
     *
     * @param eventos    eventos do lote enviado
     * @param doRetorno  diz se o evento é o do retorno
     * @param chave      chave da nota do retorno, para a mensagem de erro
     * @throws NfeException se nenhum evento do lote é o do retorno, ou se mais de um pode ser
     */
    static <E> E eventoDoRetorno(List<E> eventos, Predicate<E> doRetorno, String chave) throws NfeException {
        if (eventos.size() == 1) {
            return eventos.get(0);
        }
        List<E> encontrados = eventos.stream().filter(doRetorno).collect(Collectors.toList());
        if (encontrados.isEmpty()) {
            throw new NfeException("Evento da chave " + chave + " não encontrado no lote.");
        }
        if (encontrados.size() > 1) {
            throw new NfeException("O lote tem mais de um evento da chave " + chave + " que corresponde ao retorno.");
        }
        return encontrados.get(0);
    }

    /** O retorno pode omitir tpEvento e nSeqEvento: quando omite, o campo não entra na comparação. */
    static boolean igualSeInformado(String doRetorno, String doEvento) {
        return doRetorno == null || doRetorno.equals(doEvento);
    }

    /** Como {@link #igualSeInformado}, sem diferenciar "01" de "1": o schema de alguns eventos aceita as duas formas. */
    static boolean mesmaSequencia(String doRetorno, String doEvento) {
        return doRetorno == null || semZeroAEsquerda(doRetorno).equals(semZeroAEsquerda(doEvento));
    }

    private static String semZeroAEsquerda(String sequencia) {
        return sequencia.replaceFirst("^0+(?=.)", "");
    }

}
