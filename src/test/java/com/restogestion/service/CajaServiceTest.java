package com.restogestion.service;

import com.restogestion.entity.ComprobantePago;
import com.restogestion.entity.ComprobanteDetalle;
import com.restogestion.entity.DetallePedido;
import com.restogestion.entity.Mesa;
import com.restogestion.entity.MetodoPago;
import com.restogestion.entity.Pedido;
import com.restogestion.entity.Producto;
import com.restogestion.entity.SesionCaja;
import com.restogestion.entity.Usuario;
import com.restogestion.repository.ComprobantePagoRepository;
import com.restogestion.repository.ComprobanteDetalleRepository;
import com.restogestion.repository.MesaRepository;
import com.restogestion.repository.MetodoPagoRepository;
import com.restogestion.repository.PedidoRepository;
import com.restogestion.repository.SesionCajaRepository;
import com.restogestion.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class CajaServiceTest {
    private SesionCajaRepository sesionRepository;
    private ComprobantePagoRepository comprobanteRepository;
    private ComprobanteDetalleRepository comprobanteDetalleRepository;
    private PedidoRepository pedidoRepository;
    private MesaRepository mesaRepository;
    private MetodoPagoRepository metodoRepository;
    private UsuarioRepository usuarioRepository;
    private CajaService service;
    private Mesa mesa;
    private Pedido pedido;
    private SesionCaja sesion;
    private MetodoPago efectivo;
    private Usuario cajero;

    @BeforeEach
    void preparar() {
        sesionRepository = mock(SesionCajaRepository.class);
        comprobanteRepository = mock(ComprobantePagoRepository.class);
        comprobanteDetalleRepository = mock(ComprobanteDetalleRepository.class);
        pedidoRepository = mock(PedidoRepository.class);
        mesaRepository = mock(MesaRepository.class);
        metodoRepository = mock(MetodoPagoRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        service = new CajaService(sesionRepository, comprobanteRepository, comprobanteDetalleRepository, pedidoRepository,
                mesaRepository, metodoRepository, usuarioRepository);

        mesa = new Mesa("M01", 4);
        mesa.setIdMesa(1L);
        mesa.setEstado("CUENTA");
        pedido = new Pedido();
        pedido.setIdPedido(9L);
        pedido.setMesa(mesa);
        pedido.setEstadoPedido("LISTO");
        pedido.setTotalCalculado(BigDecimal.valueOf(100));

        sesion = new SesionCaja();
        sesion.setIdSesion(2L);
        sesion.setMontoInicial(BigDecimal.valueOf(50));
        sesion.setTotalVentas(BigDecimal.ZERO);
        sesion.setEstado("ABIERTA");
        cajero = new Usuario();
        cajero.setUsername("cajero1");
        sesion.setUsuarioCajero(cajero);

        efectivo = new MetodoPago("EFECTIVO", true);
        when(mesaRepository.findByNumeroMesa("M01")).thenReturn(Optional.of(mesa));
        when(pedidoRepository.findFirstByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraDesc(eq(1L), anyList()))
                .thenReturn(Optional.of(pedido));
        when(comprobanteRepository.findAllByPedidoIdPedido(9L)).thenReturn(List.of());
        when(sesionRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA"))
                .thenReturn(Optional.of(sesion));
        when(sesionRepository.findById(2L)).thenReturn(Optional.of(sesion));
        when(metodoRepository.findByNombreMetodo("EFECTIVO")).thenReturn(Optional.of(efectivo));
        when(comprobanteRepository.findUltimoNumeroPorSerie("B001", "BOLETA")).thenReturn(4);
        when(comprobanteRepository.save(any(ComprobantePago.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(sesionRepository.save(any(SesionCaja.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(mesaRepository.save(any(Mesa.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void registrarCobroEmiteComprobanteActualizaCajaYLiberammesa() {
        ComprobantePago comprobante = service.registrarCobro(
                "M01", "BOLETA_SIMPLE", "EFECTIVO",
                null, null, null, null, BigDecimal.valueOf(120));

        assertEquals("B001", comprobante.getSerie());
        assertEquals(5, comprobante.getNumero());
        assertEquals(BigDecimal.valueOf(100), comprobante.getImporteTotal());
        assertEquals(BigDecimal.valueOf(20), comprobante.getVueltoEntregado());
        assertEquals(BigDecimal.valueOf(100), sesion.getTotalVentas());
        assertEquals("LIMPIEZA", mesa.getEstado());
        verify(comprobanteRepository).save(comprobante);
    }

    @Test
    void registrarCobroRechazaMontoInsuficiente() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
                service.registrarCobro("M01", "BOLETA_SIMPLE", "EFECTIVO",
                        null, null, null, null, BigDecimal.valueOf(99)));

        assertEquals("El monto recibido es menor al total del pedido", error.getMessage());
        verify(comprobanteRepository, never()).save(any(ComprobantePago.class));
        verify(sesionRepository, never()).save(any(SesionCaja.class));
    }

    @Test
    void registrarCobroNoCalculaVueltoParaPagoDigital() {
        MetodoPago yape = new MetodoPago("YAPE", true);
        when(metodoRepository.findByNombreMetodo("YAPE")).thenReturn(Optional.of(yape));

        ComprobantePago comprobante = service.registrarCobro(
                "M01", "BOLETA_SIMPLE", "YAPE",
                null, null, null, null, BigDecimal.valueOf(150));

        assertEquals(BigDecimal.valueOf(100), comprobante.getMontoRecibido());
        assertEquals(BigDecimal.ZERO, comprobante.getVueltoEntregado());
    }

    @Test
    void registrarCobroRechazaPedidoYaCobrado() {
        when(comprobanteRepository.findAllByPedidoIdPedido(9L))
                .thenReturn(List.of(new ComprobantePago()));

        IllegalStateException error = assertThrows(IllegalStateException.class, () ->
                service.registrarCobro("M01", "BOLETA_SIMPLE", "EFECTIVO",
                        null, null, null, null, BigDecimal.valueOf(100)));

        assertEquals("El pedido ya tiene un comprobante registrado", error.getMessage());
        verify(comprobanteRepository, never()).save(any(ComprobantePago.class));
    }

    @Test
    void registrarCobroPermiteCobrarMesaConPedidosPendientes() {
        mesa.setEstado("OCUPADA");

        ComprobantePago comprobante = service.registrarCobro(
                "M01", "BOLETA_SIMPLE", "EFECTIVO",
                null, null, null, null, BigDecimal.valueOf(100));

        assertEquals(BigDecimal.valueOf(100), comprobante.getImporteTotal());
        verify(comprobanteRepository).save(comprobante);
    }

    @Test
    void registrarCobroPuedeSepararUnPedidoDeLaMesa() {
        Pedido segundoPedido = new Pedido();
        segundoPedido.setIdPedido(10L);
        segundoPedido.setMesa(mesa);
        segundoPedido.setEstadoPedido("LISTO");
        segundoPedido.setTotalCalculado(BigDecimal.valueOf(40));
        when(pedidoRepository.findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(eq(1L), anyList()))
                .thenReturn(List.of(pedido, segundoPedido));
        when(comprobanteRepository.findAllByPedidoIdPedido(10L)).thenReturn(List.of());
        when(comprobanteRepository.existsByPedidosIncluidosIdPedido(10L)).thenReturn(false);

        ComprobantePago comprobante = service.registrarCobro(
                "M01", "BOLETA_SIMPLE", "EFECTIVO",
                null, null, null, null, BigDecimal.valueOf(100), 10L);

        assertEquals(BigDecimal.valueOf(40), comprobante.getImporteTotal());
        assertEquals(1, comprobante.getPedidosIncluidos().size());
        assertEquals(10L, comprobante.getPedido().getIdPedido());
        assertEquals("CUENTA", mesa.getEstado());
    }

    @Test
    void registrarCobrosSeparadosDistribuyeProductosEnComprobantesDistintos() {
        Producto ceviche = new Producto();
        ceviche.setIdProducto(21L);
        ceviche.setNombreProducto("Ceviche");
        ceviche.setPrecioUnitario(BigDecimal.valueOf(10));
        Producto bebida = new Producto();
        bebida.setIdProducto(22L);
        bebida.setNombreProducto("Bebida");
        bebida.setPrecioUnitario(BigDecimal.valueOf(20));

        DetallePedido detalleCeviche = new DetallePedido();
        detalleCeviche.setIdDetalle(101L);
        detalleCeviche.setPedido(pedido);
        detalleCeviche.setProducto(ceviche);
        detalleCeviche.setCantidad(BigDecimal.valueOf(2));
        detalleCeviche.setPrecioUnitario(BigDecimal.valueOf(10));
        detalleCeviche.setSubtotal(BigDecimal.valueOf(20));
        DetallePedido detalleBebida = new DetallePedido();
        detalleBebida.setIdDetalle(102L);
        detalleBebida.setPedido(pedido);
        detalleBebida.setProducto(bebida);
        detalleBebida.setCantidad(BigDecimal.ONE);
        detalleBebida.setPrecioUnitario(BigDecimal.valueOf(20));
        detalleBebida.setSubtotal(BigDecimal.valueOf(20));
        pedido.setDetalles(List.of(detalleCeviche, detalleBebida));
        pedido.setTotalCalculado(BigDecimal.valueOf(40));
        when(pedidoRepository.findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(eq(1L), anyList()))
                .thenReturn(List.of(pedido));
        when(comprobanteDetalleRepository.findByDetallePedidoIdPedido(9L)).thenReturn(List.of());
        when(comprobanteRepository.existsByPedidosIncluidosIdPedido(9L)).thenReturn(false);

        CajaService.AsignacionDetalle primeraCuentaCeviche = new CajaService.AsignacionDetalle();
        primeraCuentaCeviche.idDetalle = 101L;
        primeraCuentaCeviche.cuenta = 1;
        primeraCuentaCeviche.cantidad = BigDecimal.ONE;
        CajaService.AsignacionDetalle primeraCuentaBebida = new CajaService.AsignacionDetalle();
        primeraCuentaBebida.idDetalle = 102L;
        primeraCuentaBebida.cuenta = 1;
        primeraCuentaBebida.cantidad = BigDecimal.ONE;
        CajaService.AsignacionDetalle segundaCuentaCeviche = new CajaService.AsignacionDetalle();
        segundaCuentaCeviche.idDetalle = 101L;
        segundaCuentaCeviche.cuenta = 2;
        segundaCuentaCeviche.cantidad = BigDecimal.ONE;

        List<ComprobantePago> comprobantes = service.registrarCobrosSeparados(
                "M01", "BOLETA_SIMPLE", "EFECTIVO", null, null, null, null, null, 2,
                List.of(primeraCuentaCeviche, primeraCuentaBebida, segundaCuentaCeviche));

        assertEquals(2, comprobantes.size());
        assertEquals(BigDecimal.valueOf(30), comprobantes.get(0).getImporteTotal());
        assertEquals(BigDecimal.valueOf(10), comprobantes.get(1).getImporteTotal());
        assertEquals(2, comprobantes.get(0).getDetallesFacturados().size());
        assertEquals(1, comprobantes.get(1).getDetallesFacturados().size());
        assertEquals(BigDecimal.valueOf(40), sesion.getTotalVentas());
        assertEquals("LIMPIEZA", mesa.getEstado());
    }

    @Test
    void cerrarCajaRechazaUsuarioQueNoEsResponsable() {
        IllegalStateException error = assertThrows(IllegalStateException.class, () ->
                service.cerrarCaja(2L, BigDecimal.valueOf(50), "otro_usuario", false));

        assertEquals("Solo el cajero responsable puede cerrar esta sesión", error.getMessage());
        verify(sesionRepository, never()).save(any(SesionCaja.class));
    }

    @Test
    void cerrarCajaCalculaDescuadre() {
        when(comprobanteRepository.findBySesionCajaIdSesion(2L)).thenReturn(List.of());
        SesionCaja cerrada = service.cerrarCaja(2L, BigDecimal.valueOf(45));

        assertEquals("CERRADA", cerrada.getEstado());
        assertEquals(BigDecimal.valueOf(-5), cerrada.getDescuadre());
        assertEquals(BigDecimal.valueOf(45), cerrada.getSaldoFinalFisico());
        verify(sesionRepository).save(sesion);
    }
}
