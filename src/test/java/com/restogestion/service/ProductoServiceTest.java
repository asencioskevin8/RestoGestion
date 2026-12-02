package com.restogestion.service;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.test.util.ReflectionTestUtils;

import com.restogestion.entity.Producto;
import com.restogestion.repository.ProductoRepository;

class ProductoServiceTest {
    private ProductoRepository repository;
    private ProductoService service;
    private Producto producto;

    @BeforeEach
    @SuppressWarnings("unused")
    void preparar() {
        repository = mock(ProductoRepository.class);
        service = new ProductoService();
        ReflectionTestUtils.setField(service, "productoRepository", repository);

        producto = new Producto();
        producto.setIdProducto(1L);
        producto.setNombreProducto("Ceviche Clásico");
        producto.setStockActual(BigDecimal.valueOf(5));
        when(repository.findById(1L)).thenReturn(Optional.of(producto));
        when(repository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void actualizarStockDescuentaLaCantidadSolicitada() {
        service.actualizarStock(1L, 2);

        assertEquals(BigDecimal.valueOf(3), producto.getStockActual());
        verify(repository).save(producto);
    }

    @Test
    void actualizarStockNuncaDejaStockNegativo() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.actualizarStock(1L, 8));

        assertEquals("El stock no puede quedar negativo", error.getMessage());
        verify(repository, never()).save(any(Producto.class));
    }

    @Test
    void ajustarStockActualizaDisponibilidad() {
        Producto actualizado = service.ajustarStock(1L, BigDecimal.valueOf(-5));

        assertEquals(BigDecimal.ZERO, actualizado.getStockActual());
        assertEquals(false, actualizado.getDisponible());
        verify(repository).save(producto);
    }

    @Test
    void ajustarStockRechazaAjusteCero() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.ajustarStock(1L, BigDecimal.ZERO));

        assertEquals("El ajuste de stock no puede ser cero", error.getMessage());
        verify(repository, never()).save(any(Producto.class));
    }
}
