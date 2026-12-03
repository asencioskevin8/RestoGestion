package com.restogestion.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextoNormalizadorTest {

    @Test
    void corrigeTextosTruncadosYEliminaTildes() {
        assertEquals("Mar y Limon Cevicheria", TextoNormalizador.corregir("Mar y Limn Cevichería"));
        assertEquals("Porcion de arroz blanco", TextoNormalizador.corregir("Porción de arroz blanco"));
        assertEquals("Ceviche clasico de pescado", TextoNormalizador.corregir("Ceviche clásico de pescado"));
        assertEquals("Chicharron acompanado de limon", TextoNormalizador.corregir("Chicharrón acompañado de limón"));
        assertEquals("Duo: ceviche y chicharron", TextoNormalizador.corregir("Dúo: ceviche y chicharrón"));
        assertEquals("Tiradito clasico", TextoNormalizador.corregir("Tiradito clsico"));
        assertEquals("Leche de tigre clasica", TextoNormalizador.corregir("Leche de tigre clsica"));
        assertEquals("Laminas de pescado banadas", TextoNormalizador.corregir("Lminas de pescado baadas"));
        assertEquals("Chicharron de pescado", TextoNormalizador.corregir("Chicharrn de pescado"));
        assertEquals("Acompanamientos y bebida bien fria", TextoNormalizador.corregir("Acompaamientos y bebida bien fra"));
    }
}
