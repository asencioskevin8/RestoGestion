package com.restogestion.service;

import com.restogestion.entity.Producto;
import com.restogestion.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProductoServiceTest {
    private ProductoRepository repository;
    private ProductoService service;
    private Producto producto;

    @BeforeEach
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
        service.actualizarStock(1L, 8);

        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(repository).save(captor.capture());
        assertEquals(BigDecimal.ZERO, captor.getValue().getStockActual());
    }
}
