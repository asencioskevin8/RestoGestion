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
    }
}
