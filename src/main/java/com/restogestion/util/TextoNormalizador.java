package com.restogestion.util;

import java.text.Normalizer;

/**
 * Corrige textos antiguos que fueron guardados con codificación incorrecta y
 * normaliza el catálogo para que las altas futuras no vuelvan a mostrar
 * palabras truncadas. La estrategia del proyecto usa texto ASCII en los datos
 * editables del catálogo y mantiene UTF-8 en HTTP/JDBC.
 */
public final class TextoNormalizador {

    private TextoNormalizador() {}

    public static String corregir(String texto) {
        if (texto == null || texto.isBlank()) return texto;
        String corregido = texto
                .replace("Mar y Limn", "Mar y Limon")
                .replace("Ceviche clsico", "Ceviche clasico")
                .replace("Tiradito clsico", "Tiradito clasico")
                .replace("Chicharrn", "Chicharron")
                .replace("Porcin", "Porcion")
                .replace("Presentacin", "Presentacion")
                .replace("presentacin", "presentacion")
                .replace("Seleccin", "Seleccion")
                .replace("seleccin", "seleccion")
                .replace("acompaado", "acompanado")
                .replace("Acompaado", "Acompanado")
                .replace("limn", "limon")
                .replace("Limn", "Limon")
                .replace("Do: ceviche", "Duo: ceviche")
                .replace("Tro: ceviche", "Trio: ceviche");
        return Normalizer.normalize(corregido, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }
}
