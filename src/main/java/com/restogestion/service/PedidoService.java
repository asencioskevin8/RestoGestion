package com.restogestion.service;

import com.restogestion.entity.DetallePedido;
import com.restogestion.entity.Mesa;
import com.restogestion.entity.Pedido;
import com.restogestion.entity.Producto;
import com.restogestion.entity.Usuario;
import com.restogestion.repository.MesaRepository;
import com.restogestion.repository.ComprobantePagoRepository;
import com.restogestion.repository.PedidoRepository;
import com.restogestion.repository.ProductoRepository;
import com.restogestion.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final MesaRepository mesaRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final ComprobantePagoRepository comprobantePagoRepository;

    public PedidoService(PedidoRepository pedidoRepository,
                         MesaRepository mesaRepository,
                         ProductoRepository productoRepository,
                         UsuarioRepository usuarioRepository,
                         ComprobantePagoRepository comprobantePagoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.mesaRepository = mesaRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
        this.comprobantePagoRepository = comprobantePagoRepository;
    }

    public List<Pedido> listarPedidosPorEstado(String estado) {
        return pedidoRepository.findByEstadoPedido(estado);
    }

    public List<Pedido> listarPedidosActivos() {
        return pedidoRepository.findByEstadoPedidoIn(List.of(
                "PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO"));
    }

    public List<Pedido> listarPedidosDelDia(LocalDateTime inicio, LocalDateTime fin, String estado, String username) {
        if (username != null && !username.isBlank()) {
            return estado == null
                    ? pedidoRepository.findByUsuarioMeseroUsernameAndFechaHoraBetweenOrderByFechaHoraDesc(username, inicio, fin)
                    : pedidoRepository.findByUsuarioMeseroUsernameAndEstadoPedidoAndFechaHoraBetweenOrderByFechaHoraDesc(username, estado, inicio, fin);
        }
        return estado == null
                ? pedidoRepository.findByFechaHoraBetweenOrderByFechaHoraDesc(inicio, fin)
                : pedidoRepository.findByEstadoPedidoAndFechaHoraBetweenOrderByFechaHoraDesc(estado, inicio, fin);
    }

    public boolean mesaTienePedidoActivo(Long idMesa) {
        Mesa mesa = mesaRepository.findById(idMesa).orElse(null);
        if (mesa == null || List.of("LIBRE", "RESERVADA", "LIMPIEZA").contains(mesa.getEstado())) {
            return false;
        }
        return pedidoRepository.findByMesaIdMesaAndEstadoPedidoNot(idMesa, "CANCELADO").stream()
                .filter(p -> mesa.getFechaApertura() == null || p.getFechaHora() == null
                        || !p.getFechaHora().isBefore(mesa.getFechaApertura()))
                .anyMatch(p -> List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO")
                        .contains(p.getEstadoPedido()));
    }

    @Transactional
    public Pedido registrarComanda(String numeroMesa, String origen, String observaciones, List<DetalleItemDTO> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La comanda debe contener al menos un producto");
        }
        Mesa mesa = mesaRepository.findByNumeroMesa(numeroMesa)
                .orElseThrow(() -> new IllegalArgumentException("Mesa no encontrada: " + numeroMesa));

        Usuario mesero = usuarioActual();

        Pedido pedido = new Pedido();
        pedido.setMesa(mesa);
        pedido.setUsuarioMesero(mesero);
        pedido.setOrigen(origen != null ? origen : "SALON");
        pedido.setEstadoPedido("PENDIENTE");
        pedido.setObservaciones(observaciones);

        BigDecimal total = BigDecimal.ZERO;

        for (DetalleItemDTO item : items) {
            if (item == null || item.idProducto == null || item.cantidad == null
                    || item.cantidad.compareTo(BigDecimal.ZERO) <= 0
                    || item.cantidad.stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("Cada detalle debe tener producto y una cantidad entera mayor a cero");
            }
            Producto prod = productoRepository.findById(item.idProducto)
                    .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + item.idProducto));

            if (!Boolean.TRUE.equals(prod.getDisponible())) {
                throw new IllegalStateException("Producto no disponible: " + prod.getNombreProducto());
            }

            if (Boolean.TRUE.equals(prod.getControlaStock())) {
                if (prod.getStockActual().compareTo(item.cantidad) < 0) {
                    throw new IllegalStateException("Stock insuficiente para: " + prod.getNombreProducto());
                }
                prod.setStockActual(prod.getStockActual().subtract(item.cantidad));
                if (prod.getStockActual().compareTo(BigDecimal.ZERO) <= 0) {
                    prod.setDisponible(false);
                }
                productoRepository.save(prod);
            }

            DetallePedido detalle = new DetallePedido();
            detalle.setProducto(prod);
            detalle.setCantidad(item.cantidad);
            detalle.setPrecioUnitario(prod.getPrecioUnitario());
            detalle.setSubtotal(prod.getPrecioUnitario().multiply(item.cantidad));
            detalle.setObservaciones(item.notas);
            detalle.setEstadoCocina("PENDIENTE");

            pedido.addDetalle(detalle);
            total = total.add(detalle.getSubtotal());
        }

        pedido.setTotalCalculado(total);
        pedidoRepository.save(pedido);

        mesa.setEstado("OCUPADA");
        if (mesa.getFechaApertura() == null) {
            mesa.setFechaApertura(LocalDateTime.now());
        }
        mesaRepository.save(mesa);

        return pedido;
    }

    @Transactional
    public Pedido marcarEntregado(Long idPedido, String username) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new IllegalArgumentException("Pedido no encontrado con ID: " + idPedido));
        if (!"LISTO".equalsIgnoreCase(pedido.getEstadoPedido())) {
            throw new IllegalStateException("El pedido solo puede marcarse como entregado cuando está LISTO");
        }
        if (username != null && (pedido.getUsuarioMesero() == null
                || !username.equals(pedido.getUsuarioMesero().getUsername()))) {
            throw new IllegalStateException("Solo el mesero que registró el pedido puede marcarlo como entregado");
        }
        pedido.setEstadoPedido("ENTREGADO");
        for (DetallePedido detalle : pedido.getDetalles()) {
            detalle.setEstadoCocina("ENTREGADO");
        }
        return pedidoRepository.save(pedido);
    }

    /**
     * Cancela una comanda activa desde administración y devuelve al inventario
     * las unidades que habían sido reservadas para sus detalles.
     */
    @Transactional
    public Pedido cancelarPedido(Long idPedido) {
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new IllegalArgumentException("Pedido no encontrado con ID: " + idPedido));

        if (!List.of("PENDIENTE", "EN_PREPARACION", "LISTO").contains(pedido.getEstadoPedido())) {
            throw new IllegalStateException("Solo se pueden cancelar pedidos pendientes, en preparación o listos");
        }
        if (!comprobantePagoRepository.findAllByPedidoIdPedido(idPedido).isEmpty()
                || comprobantePagoRepository.existsByPedidosIncluidosIdPedido(idPedido)) {
            throw new IllegalStateException("El pedido ya está incluido en un comprobante y no se puede cancelar");
        }

        for (DetallePedido detalle : pedido.getDetalles()) {
            Producto producto = detalle.getProducto();
            if (producto != null && Boolean.TRUE.equals(producto.getControlaStock())) {
                BigDecimal stockActual = producto.getStockActual() == null
                        ? BigDecimal.ZERO : producto.getStockActual();
                producto.setStockActual(stockActual.add(detalle.getCantidad()));
                producto.setDisponible(true);
                productoRepository.save(producto);
            }
            detalle.setEstadoCocina("CANCELADO");
        }

        pedido.setEstadoPedido("CANCELADO");
        Pedido cancelado = pedidoRepository.save(pedido);

        if (pedido.getMesa() != null) {
            List<Pedido> activos = pedidoRepository
                    .findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(
                            pedido.getMesa().getIdMesa(),
                            List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO"));
            if (activos.isEmpty()) {
                pedido.getMesa().setEstado("LIBRE");
                pedido.getMesa().setComensalesActuales(0);
                pedido.getMesa().setFechaApertura(null);
                mesaRepository.save(pedido.getMesa());
            }
        }
        return cancelado;
    }

    private Usuario usuarioActual() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getPrincipal())) {
            return usuarioRepository.findByUsername(authentication.getName())
                    .orElseThrow(() -> new IllegalStateException("Usuario autenticado no encontrado"));
        }
        throw new IllegalStateException("La operación requiere autenticación");
    }

    public static class DetalleItemDTO {
        public Long idProducto;
        public BigDecimal cantidad;
        public String notas;

        public DetalleItemDTO() {}

        public DetalleItemDTO(Long idProducto, BigDecimal cantidad, String notas) {
            this.idProducto = idProducto;
            this.cantidad = cantidad;
            this.notas = notas;
        }
    }
}
