package com.restogestion.util;

/**
 * Corrige textos antiguos que fueron guardados sin tildes por una conexión
 * con codificación incorrecta. No cambia el esquema y deja intactos los
 * valores que ya están escritos correctamente.
 */
public final class TextoNormalizador {

    private TextoNormalizador() {}

    public static String corregir(String texto) {
        if (texto == null || texto.isBlank()) return texto;
        return texto
                .replace("Mar y Limn", "Mar y Limón")
                .replace("Ceviche clsico", "Ceviche clásico")
                .replace("Tiradito clsico", "Tiradito clásico")
                .replace("Chicharrn", "Chicharrón")
                .replace("Porcin", "Porción")
                .replace("Presentacin", "Presentación")
                .replace("presentacin", "presentación")
                .replace("Seleccin", "Selección")
                .replace("seleccin", "selección")
                .replace("acompaado", "acompañado")
                .replace("Acompaado", "Acompañado")
                .replace("limn", "limón")
                .replace("Limn", "Limón")
                .replace("aji", "ají")
                .replace("aj.", "ají.")
                .replace("Do: ceviche", "Dúo: ceviche")
                .replace("Tro: ceviche", "Trío: ceviche");
    }
}
