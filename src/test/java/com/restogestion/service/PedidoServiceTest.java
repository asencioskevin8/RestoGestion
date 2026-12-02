package com.restogestion.service;

import com.restogestion.entity.Mesa;
import com.restogestion.entity.Pedido;
import com.restogestion.entity.Producto;
import com.restogestion.entity.Usuario;
import com.restogestion.repository.MesaRepository;
import com.restogestion.repository.PedidoRepository;
import com.restogestion.repository.ProductoRepository;
import com.restogestion.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PedidoServiceTest {
    private PedidoRepository pedidoRepository;
    private MesaRepository mesaRepository;
    private ProductoRepository productoRepository;
    private UsuarioRepository usuarioRepository;
    private PedidoService service;
    private Mesa mesa;
    private Producto producto;

    @BeforeEach
    void preparar() {
        pedidoRepository = mock(PedidoRepository.class);
        mesaRepository = mock(MesaRepository.class);
        productoRepository = mock(ProductoRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        service = new PedidoService(pedidoRepository, mesaRepository, productoRepository, usuarioRepository);

        mesa = new Mesa("M01", 4);
        mesa.setIdMesa(1L);
        producto = new Producto();
        producto.setIdProducto(10L);
        producto.setNombreProducto("Ceviche Clásico");
        producto.setPrecioUnitario(BigDecimal.valueOf(18));
        producto.setStockActual(BigDecimal.valueOf(3));
        producto.setControlaStock(true);
        producto.setDisponible(true);

        Usuario usuario = new Usuario();
        usuario.setUsername("admin");
        when(mesaRepository.findByNumeroMesa("M01")).thenReturn(Optional.of(mesa));
        when(productoRepository.findById(10L)).thenReturn(Optional.of(producto));
        when(usuarioRepository.findByUsername("admin")).thenReturn(Optional.of(usuario));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", null, List.of()));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mesaRepository.save(any(Mesa.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productoRepository.save(any(Producto.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void limpiarAutenticacion() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registrarComandaDescuentaStockYCalculaTotal() {
        Pedido pedido = service.registrarComanda("M01", "SALON", "Sin cebolla",
                List.of(new PedidoService.DetalleItemDTO(10L, BigDecimal.ONE, "Sin cebolla")));

        assertEquals(BigDecimal.valueOf(2), producto.getStockActual());
        assertEquals(BigDecimal.valueOf(18), pedido.getTotalCalculado());
        assertEquals("PENDIENTE", pedido.getEstadoPedido());
        assertEquals("OCUPADA", mesa.getEstado());
        assertEquals(1, pedido.getDetalles().size());
        verify(productoRepository).save(producto);
        verify(pedidoRepository).save(pedido);
    }

    @Test
    void registrarComandaRechazaStockInsuficiente() {
        IllegalStateException error = assertThrows(IllegalStateException.class, () ->
                service.registrarComanda("M01", "SALON", null,
                        List.of(new PedidoService.DetalleItemDTO(10L, BigDecimal.valueOf(4), null))));

        assertEquals("Stock insuficiente para: Ceviche Clásico", error.getMessage());
        verify(productoRepository, never()).save(any(Producto.class));
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void registrarComandaRechazaUsuarioNoAutenticado() {
        SecurityContextHolder.clearContext();

        IllegalStateException error = assertThrows(IllegalStateException.class, () ->
                service.registrarComanda("M01", "SALON", null,
                        List.of(new PedidoService.DetalleItemDTO(10L, BigDecimal.ONE, null))));

        assertEquals("La operación requiere autenticación", error.getMessage());
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }
}
