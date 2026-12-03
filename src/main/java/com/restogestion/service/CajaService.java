package com.restogestion.service;

import com.restogestion.entity.ComprobantePago;
import com.restogestion.entity.ComprobanteDetalle;
import com.restogestion.entity.DetallePedido;
import com.restogestion.entity.Mesa;
import com.restogestion.entity.MetodoPago;
import com.restogestion.entity.Pedido;
import com.restogestion.entity.SesionCaja;
import com.restogestion.entity.Usuario;
import com.restogestion.repository.ComprobantePagoRepository;
import com.restogestion.repository.ComprobanteDetalleRepository;
import com.restogestion.repository.MesaRepository;
import com.restogestion.repository.MetodoPagoRepository;
import com.restogestion.repository.PedidoRepository;
import com.restogestion.repository.SesionCajaRepository;
import com.restogestion.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class CajaService {

    private final SesionCajaRepository sesionCajaRepository;
    private final ComprobantePagoRepository comprobantePagoRepository;
    private final ComprobanteDetalleRepository comprobanteDetalleRepository;
    private final PedidoRepository pedidoRepository;
    private final MesaRepository mesaRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final UsuarioRepository usuarioRepository;

    public CajaService(SesionCajaRepository sesionCajaRepository,
                       ComprobantePagoRepository comprobantePagoRepository,
                       ComprobanteDetalleRepository comprobanteDetalleRepository,
                       PedidoRepository pedidoRepository,
                       MesaRepository mesaRepository,
                       MetodoPagoRepository metodoPagoRepository,
                       UsuarioRepository usuarioRepository) {
        this.sesionCajaRepository = sesionCajaRepository;
        this.comprobantePagoRepository = comprobantePagoRepository;
        this.comprobanteDetalleRepository = comprobanteDetalleRepository;
        this.pedidoRepository = pedidoRepository;
        this.mesaRepository = mesaRepository;
        this.metodoPagoRepository = metodoPagoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public Optional<SesionCaja> obtenerSesionActiva() {
        return sesionCajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA");
    }

    public boolean estaPendienteDeCobro(Pedido pedido) {
        if (pedido == null || pedido.getIdPedido() == null) return false;
        List<ComprobantePago> comprobantesDirectos = comprobantePagoRepository.findAllByPedidoIdPedido(pedido.getIdPedido());
        if (!comprobantesDirectos.isEmpty()) {
            boolean tieneDetalleFacturado = comprobantesDirectos.stream()
                    .anyMatch(c -> c.getDetallesFacturados() != null && !c.getDetallesFacturados().isEmpty());
            if (!tieneDetalleFacturado) return false;
            return pedido.getDetalles().stream().anyMatch(detalle -> cantidadPendiente(detalle).signum() > 0);
        }
        return !comprobantePagoRepository.existsByPedidosIncluidosIdPedido(pedido.getIdPedido());
    }

    public BigDecimal calcularSaldoEsperado(SesionCaja sesion) {
        List<ComprobantePago> comprobantes = comprobantePagoRepository.findBySesionCajaIdSesion(sesion.getIdSesion());
        BigDecimal efectivo = comprobantes.stream()
                .filter(c -> "EFECTIVO".equalsIgnoreCase(c.getMetodoPago().getNombreMetodo()))
                .map(ComprobantePago::getImporteTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return sesion.getMontoInicial().add(efectivo);
    }

    @Transactional
    public SesionCaja abrirCaja(BigDecimal montoInicial, String usernameCajero) {
        if (montoInicial == null || montoInicial.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El monto inicial no puede ser negativo");
        }
        if (obtenerSesionActiva().isPresent()) {
            throw new IllegalStateException("Ya existe una sesión de caja abierta");
        }
        Usuario cajero = usuarioRepository.findByUsername(usernameCajero)
                .filter(usuario -> "ACTIVO".equalsIgnoreCase(usuario.getEstado()))
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado no está disponible"));
        SesionCaja sesion = new SesionCaja();
        sesion.setUsuarioCajero(cajero);
        sesion.setMontoInicial(montoInicial);
        sesion.setTotalVentas(BigDecimal.ZERO);
        sesion.setEstado("ABIERTA");
        return sesionCajaRepository.save(sesion);
    }

    @Transactional
    public ComprobantePago registrarCobro(String numeroMesa, String tipoComprobante, String metodoNombre,
                                          String tipoDocumentoCliente, String numeroDocumentoCliente,
                                          String nombreCliente, String direccionCliente,
                                          BigDecimal montoRecibido) {
        return registrarCobro(numeroMesa, tipoComprobante, metodoNombre, tipoDocumentoCliente,
                numeroDocumentoCliente, nombreCliente, direccionCliente, montoRecibido, null);
    }

    @Transactional
    public ComprobantePago registrarCobro(String numeroMesa, String tipoComprobante, String metodoNombre,
                                          String tipoDocumentoCliente, String numeroDocumentoCliente,
                                          String nombreCliente, String direccionCliente,
                                          BigDecimal montoRecibido, Long idPedidoSeleccionado) {
        if (numeroMesa == null || numeroMesa.isBlank()) {
            throw new IllegalArgumentException("La mesa es obligatoria");
        }
        if (metodoNombre == null || metodoNombre.isBlank()) {
            throw new IllegalArgumentException("El método de pago es obligatorio");
        }
        Mesa mesa = mesaRepository.findByNumeroMesa(numeroMesa)
                .orElseThrow(() -> new IllegalArgumentException("Mesa no encontrada: " + numeroMesa));
        List<String> estadosValidos = List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO");
        List<Pedido> pedidosRegistrados = new java.util.ArrayList<>(pedidoRepository
                .findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(mesa.getIdMesa(), estadosValidos)
                .stream()
                .filter(pedido -> mesa.getFechaApertura() == null
                        || pedido.getFechaHora() == null
                        || !pedido.getFechaHora().isBefore(mesa.getFechaApertura()))
                .toList());
        // Compatibilidad con instalaciones antiguas donde la consulta de la
        // mesa aún devuelve un solo pedido como respaldo.
        if (pedidosRegistrados.isEmpty()) {
            pedidoRepository.findFirstByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraDesc(mesa.getIdMesa(), estadosValidos)
                    .ifPresent(pedidosRegistrados::add);
        }
        List<Pedido> pedidosSeleccionados = pedidosRegistrados.stream()
                .filter(this::estaPendienteDeCobro)
                .toList();
        if (idPedidoSeleccionado != null) {
            pedidosSeleccionados = pedidosSeleccionados.stream()
                    .filter(pedido -> idPedidoSeleccionado.equals(pedido.getIdPedido()))
                    .toList();
            if (pedidosSeleccionados.isEmpty()) {
                throw new IllegalStateException("El pedido seleccionado no pertenece a esta cuenta o ya fue cobrado");
            }
        }
        if (pedidosSeleccionados.isEmpty()) {
            throw new IllegalStateException(pedidosRegistrados.isEmpty()
                    ? "No hay pedidos pendientes de cobro para la mesa " + numeroMesa
                    : "El pedido ya tiene un comprobante registrado");
        }
        List<Pedido> pedidosCobrados = pedidosSeleccionados;
        Pedido pedido = pedidosCobrados.get(pedidosCobrados.size() - 1);

        SesionCaja sesion = obtenerSesionActiva()
                .orElseThrow(() -> new IllegalStateException("No existe una sesión de caja ABIERTA actualmente."));

        MetodoPago metodo = metodoPagoRepository.findByNombreMetodo(metodoNombre.trim())
                .orElseThrow(() -> new IllegalArgumentException("Método de pago no válido: " + metodoNombre));
        if (!Boolean.TRUE.equals(metodo.getActivo())) {
            throw new IllegalArgumentException("El método de pago no está disponible");
        }

        BigDecimal total = calcularTotalPendiente(pedidosCobrados);
        BigDecimal subtotal = total.divide(BigDecimal.valueOf(1.18), 2, RoundingMode.HALF_UP);
        BigDecimal igv = total.subtract(subtotal);

        boolean pagoEnEfectivo = "EFECTIVO".equalsIgnoreCase(metodo.getNombreMetodo());
        // En pagos digitales o con tarjeta no existe efectivo recibido ni vuelto.
        // El monto informado por el navegador no debe alterar el comprobante.
        BigDecimal recibido = pagoEnEfectivo && montoRecibido != null ? montoRecibido : total;
        if (pagoEnEfectivo && recibido.compareTo(total) < 0) {
            throw new IllegalArgumentException("El monto recibido es menor al total del pedido");
        }
        BigDecimal vuelto = pagoEnEfectivo ? recibido.subtract(total) : BigDecimal.ZERO;

        String modalidad = tipoComprobante == null ? "" : tipoComprobante.trim().toUpperCase();
        if (!List.of("BOLETA_SIMPLE", "BOLETA_DNI", "FACTURA").contains(modalidad)) {
            throw new IllegalArgumentException("Tipo de comprobante no válido");
        }
        if ("BOLETA_DNI".equals(modalidad)) {
            validarDocumentoCliente("DNI", tipoDocumentoCliente, numeroDocumentoCliente, nombreCliente);
        }
        if ("FACTURA".equals(modalidad)) {
            validarDocumentoCliente("RUC", tipoDocumentoCliente, numeroDocumentoCliente, nombreCliente);
        }
        if ("BOLETA_SIMPLE".equals(modalidad)) {
            tipoDocumentoCliente = null;
            numeroDocumentoCliente = null;
            nombreCliente = "Público en general";
            direccionCliente = null;
        }

        String tipo = "FACTURA".equals(modalidad) ? "FACTURA" : "BOLETA";
        String serie = "FACTURA".equals(tipo) ? "F001" : "B001";
        Integer nuevoNumero = siguienteNumero(serie, tipo);

        ComprobantePago comprobante = new ComprobantePago();
        comprobante.setPedido(pedido);
        comprobante.setPedidosIncluidos(new LinkedHashSet<>(pedidosCobrados));
        comprobante.setSesionCaja(sesion);
        comprobante.setMetodoPago(metodo);
        comprobante.setTipoComprobante(tipo);
        comprobante.setSerie(serie);
        comprobante.setNumero(nuevoNumero);
        comprobante.setSubtotal(subtotal);
        comprobante.setIgv(igv);
        comprobante.setImporteTotal(total);
        comprobante.setMontoRecibido(recibido);
        comprobante.setVueltoEntregado(vuelto);
        comprobante.setTipoDocumentoCliente(tipoDocumentoCliente);
        comprobante.setNumeroDocumentoCliente(numeroDocumentoCliente);
        comprobante.setNombreCliente(nombreCliente);
        comprobante.setDireccionCliente(direccionCliente);
        agregarDetallesPendientes(comprobante, pedidosCobrados);
        comprobantePagoRepository.save(comprobante);

        // Acumular ventas en la sesión de caja
        sesion.setTotalVentas(sesion.getTotalVentas().add(total));
        sesionCajaRepository.save(sesion);

        pedidosCobrados.forEach(p -> p.setEstadoPedido("ENTREGADO"));
        pedidoRepository.saveAll(pedidosCobrados);

        boolean quedanPedidosPendientes = pedidosRegistrados.stream()
                .filter(pedidoRegistrado -> !pedidosCobrados.contains(pedidoRegistrado))
                .anyMatch(this::estaPendienteDeCobro);
        if (quedanPedidosPendientes) {
            // La mesa sigue activa porque todavía quedan pedidos por cobrar.
            // Se conserva CUENTA si ya se había solicitado la cuenta; de lo
            // contrario permanece OCUPADA para permitir pedidos adicionales.
            if (!"CUENTA".equalsIgnoreCase(mesa.getEstado())) {
                mesa.setEstado("OCUPADA");
            }
        } else {
            // Solo se libera la mesa cuando ya no quedan pedidos pendientes.
            mesa.setEstado("LIMPIEZA");
            mesa.setComensalesActuales(0);
            mesa.setFechaApertura(null);
        }
        mesaRepository.save(mesa);

        return comprobante;
    }

    @Transactional
    public List<ComprobantePago> registrarCobrosSeparados(String numeroMesa, String tipoComprobante,
                                                           String metodoNombre, String tipoDocumentoCliente,
                                                           String numeroDocumentoCliente, String nombreCliente,
                                                           String direccionCliente, BigDecimal montoRecibido,
                                                           Integer cantidadCuentas,
                                                           List<AsignacionDetalle> asignaciones) {
        if (cantidadCuentas == null || cantidadCuentas < 2 || cantidadCuentas > 8) {
            throw new IllegalArgumentException("La cantidad de cuentas debe estar entre 2 y 8");
        }
        if (asignaciones == null || asignaciones.isEmpty()) {
            throw new IllegalArgumentException("Debes asignar los productos a las cuentas");
        }
        Mesa mesa = mesaRepository.findByNumeroMesa(numeroMesa)
                .orElseThrow(() -> new IllegalArgumentException("Mesa no encontrada: " + numeroMesa));
        List<Pedido> pedidosPendientes = obtenerPedidosPendientes(mesa);
        Map<Long, DetallePedido> detallesDisponibles = new LinkedHashMap<>();
        for (Pedido pedido : pedidosPendientes) {
            for (DetallePedido detalle : pedido.getDetalles()) {
                detallesDisponibles.put(detalle.getIdDetalle(), detalle);
            }
        }
        Map<Integer, Map<Long, BigDecimal>> porCuenta = new LinkedHashMap<>();
        Map<Long, BigDecimal> acumulado = new LinkedHashMap<>();
        for (AsignacionDetalle asignacion : asignaciones) {
            if (asignacion == null || asignacion.idDetalle == null || asignacion.cuenta == null
                    || asignacion.cantidad == null || asignacion.cantidad.signum() <= 0
                    || asignacion.cantidad.stripTrailingZeros().scale() > 0
                    || asignacion.cuenta < 1 || asignacion.cuenta > cantidadCuentas) {
                throw new IllegalArgumentException("La distribución de productos debe usar cantidades enteras válidas");
            }
            DetallePedido detalle = detallesDisponibles.get(asignacion.idDetalle);
            if (detalle == null) throw new IllegalArgumentException("El producto no pertenece a los pedidos pendientes");
            BigDecimal pendiente = cantidadPendiente(detalle);
            BigDecimal nuevoAcumulado = acumulado.getOrDefault(asignacion.idDetalle, BigDecimal.ZERO).add(asignacion.cantidad);
            if (nuevoAcumulado.compareTo(pendiente) > 0) {
                throw new IllegalArgumentException("La cantidad asignada supera la cantidad pendiente de " + detalle.getProducto().getNombreProducto());
            }
            acumulado.put(asignacion.idDetalle, nuevoAcumulado);
            porCuenta.computeIfAbsent(asignacion.cuenta, ignored -> new LinkedHashMap<>())
                    .merge(asignacion.idDetalle, asignacion.cantidad, BigDecimal::add);
        }
        for (DetallePedido detalle : detallesDisponibles.values()) {
            if (acumulado.getOrDefault(detalle.getIdDetalle(), BigDecimal.ZERO)
                    .compareTo(cantidadPendiente(detalle)) != 0) {
                throw new IllegalArgumentException("Debes distribuir toda la cantidad pendiente de " + detalle.getProducto().getNombreProducto());
            }
        }
        for (int cuenta = 1; cuenta <= cantidadCuentas; cuenta++) {
            if (!porCuenta.containsKey(cuenta) || porCuenta.get(cuenta).isEmpty()) {
                throw new IllegalArgumentException("La cuenta " + cuenta + " no tiene productos asignados");
            }
        }
        if (metodoNombre == null || metodoNombre.isBlank()) {
            throw new IllegalArgumentException("El método de pago es obligatorio");
        }
        SesionCaja sesion = obtenerSesionActiva()
                .orElseThrow(() -> new IllegalStateException("No existe una sesión de caja ABIERTA actualmente."));
        MetodoPago metodo = metodoPagoRepository.findByNombreMetodo(metodoNombre.trim())
                .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .orElseThrow(() -> new IllegalArgumentException("Método de pago no disponible: " + metodoNombre));
        String modalidad = validarDatosComprobante(tipoComprobante, tipoDocumentoCliente, numeroDocumentoCliente, nombreCliente);
        if ("BOLETA_SIMPLE".equals(modalidad)) {
            tipoDocumentoCliente = null;
            numeroDocumentoCliente = null;
            nombreCliente = "Público en general";
            direccionCliente = null;
        }
        BigDecimal totalDistribuido = BigDecimal.ZERO;
        List<BigDecimal> totales = new ArrayList<>();
        for (int cuenta = 1; cuenta <= cantidadCuentas; cuenta++) {
            BigDecimal totalCuenta = totalDeAsignaciones(porCuenta.get(cuenta), detallesDisponibles);
            totales.add(totalCuenta);
            totalDistribuido = totalDistribuido.add(totalCuenta);
        }
        if ("EFECTIVO".equalsIgnoreCase(metodo.getNombreMetodo()) && montoRecibido != null
                && montoRecibido.compareTo(totalDistribuido) != 0) {
            throw new IllegalArgumentException("En cuentas separadas, el monto recibido debe coincidir con el total distribuido");
        }
        String tipo = "FACTURA".equals(modalidad) ? "FACTURA" : "BOLETA";
        String serie = "FACTURA".equals(tipo) ? "F001" : "B001";
        int siguienteNumeroComprobante = siguienteNumero(serie, tipo);
        List<ComprobantePago> comprobantes = new ArrayList<>();
        for (int cuenta = 1; cuenta <= cantidadCuentas; cuenta++) {
            Map<Long, BigDecimal> items = porCuenta.get(cuenta);
            BigDecimal total = totales.get(cuenta - 1);
            BigDecimal subtotal = total.divide(BigDecimal.valueOf(1.18), 2, RoundingMode.HALF_UP);
            BigDecimal igv = total.subtract(subtotal);
            Set<Pedido> pedidosIncluidos = new LinkedHashSet<>();
            Pedido pedidoPrincipal = null;
            for (Long idDetalle : items.keySet()) {
                DetallePedido detalle = detallesDisponibles.get(idDetalle);
                pedidosIncluidos.add(detalle.getPedido());
                pedidoPrincipal = detalle.getPedido();
            }
            ComprobantePago comprobante = new ComprobantePago();
            comprobante.setPedido(pedidoPrincipal);
            comprobante.setPedidosIncluidos(pedidosIncluidos);
            comprobante.setSesionCaja(sesion);
            comprobante.setMetodoPago(metodo);
            comprobante.setTipoComprobante(tipo);
            comprobante.setSerie(serie);
            comprobante.setNumero(siguienteNumeroComprobante++);
            comprobante.setSubtotal(subtotal);
            comprobante.setIgv(igv);
            comprobante.setImporteTotal(total);
            comprobante.setMontoRecibido(total);
            comprobante.setVueltoEntregado(BigDecimal.ZERO);
            comprobante.setTipoDocumentoCliente(tipoDocumentoCliente);
            comprobante.setNumeroDocumentoCliente(numeroDocumentoCliente);
            comprobante.setNombreCliente(nombreCliente);
            comprobante.setDireccionCliente(direccionCliente);
            for (Map.Entry<Long, BigDecimal> item : items.entrySet()) {
                ComprobanteDetalle detalleFacturado = new ComprobanteDetalle();
                detalleFacturado.setDetalle(detallesDisponibles.get(item.getKey()));
                detalleFacturado.setCantidad(item.getValue());
                comprobante.addDetalleFacturado(detalleFacturado);
            }
            comprobantes.add(comprobantePagoRepository.save(comprobante));
        }
        sesion.setTotalVentas(sesion.getTotalVentas().add(totalDistribuido));
        sesionCajaRepository.save(sesion);
        pedidosPendientes.forEach(pedido -> pedido.setEstadoPedido("ENTREGADO"));
        pedidoRepository.saveAll(pedidosPendientes);
        mesa.setEstado("LIMPIEZA");
        mesa.setComensalesActuales(0);
        mesa.setFechaApertura(null);
        mesaRepository.save(mesa);
        return comprobantes;
    }

    public static class AsignacionDetalle {
        public Long idDetalle;
        public Integer cuenta;
        public BigDecimal cantidad;
    }

    private List<Pedido> obtenerPedidosPendientes(Mesa mesa) {
        List<String> estadosValidos = List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO");
        List<Pedido> pedidos = new ArrayList<>(pedidoRepository
                .findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(mesa.getIdMesa(), estadosValidos)
                .stream()
                .filter(pedido -> mesa.getFechaApertura() == null || pedido.getFechaHora() == null
                        || !pedido.getFechaHora().isBefore(mesa.getFechaApertura()))
                .filter(this::estaPendienteDeCobro)
                .toList());
        if (pedidos.isEmpty()) {
            pedidoRepository.findFirstByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraDesc(mesa.getIdMesa(), estadosValidos)
                    .filter(this::estaPendienteDeCobro)
                    .ifPresent(pedidos::add);
        }
        return pedidos;
    }

    private BigDecimal cantidadPendiente(DetallePedido detalle) {
        BigDecimal facturado = comprobanteDetalleRepository.findByDetallePedidoIdPedido(detalle.getPedido().getIdPedido()).stream()
                .filter(item -> item.getDetalle() != null && detalle.getIdDetalle().equals(item.getDetalle().getIdDetalle()))
                .map(ComprobanteDetalle::getCantidad)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return detalle.getCantidad().subtract(facturado).max(BigDecimal.ZERO);
    }

    private BigDecimal calcularTotalPendiente(List<Pedido> pedidos) {
        return pedidos.stream().map(pedido -> pedido.getDetalles().isEmpty()
                        ? pedido.getTotalCalculado()
                        : pedido.getDetalles().stream().map(detalle -> detalle.getPrecioUnitario().multiply(cantidadPendiente(detalle)))
                                .reduce(BigDecimal.ZERO, BigDecimal::add))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void agregarDetallesPendientes(ComprobantePago comprobante, List<Pedido> pedidos) {
        for (Pedido pedido : pedidos) {
            for (DetallePedido detalle : pedido.getDetalles()) {
                BigDecimal cantidad = cantidadPendiente(detalle);
                if (cantidad.signum() > 0) {
                    ComprobanteDetalle detalleFacturado = new ComprobanteDetalle();
                    detalleFacturado.setDetalle(detalle);
                    detalleFacturado.setCantidad(cantidad);
                    comprobante.addDetalleFacturado(detalleFacturado);
                }
            }
        }
    }

    private BigDecimal totalDeAsignaciones(Map<Long, BigDecimal> items, Map<Long, DetallePedido> detalles) {
        return items.entrySet().stream()
                .map(item -> detalles.get(item.getKey()).getPrecioUnitario().multiply(item.getValue()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String validarDatosComprobante(String tipoComprobante, String tipoDocumentoCliente,
                                           String numeroDocumentoCliente, String nombreCliente) {
        String modalidad = tipoComprobante == null ? "" : tipoComprobante.trim().toUpperCase();
        if (!List.of("BOLETA_SIMPLE", "BOLETA_DNI", "FACTURA").contains(modalidad)) {
            throw new IllegalArgumentException("Tipo de comprobante no válido");
        }
        if ("BOLETA_DNI".equals(modalidad)) validarDocumentoCliente("DNI", tipoDocumentoCliente, numeroDocumentoCliente, nombreCliente);
        if ("FACTURA".equals(modalidad)) validarDocumentoCliente("RUC", tipoDocumentoCliente, numeroDocumentoCliente, nombreCliente);
        return modalidad;
    }

    /**
     * Reserva el siguiente número dentro de esta instancia de la aplicación.
     * La restricción UNIQUE(serie, numero) de la BD sigue siendo la última
     * barrera contra duplicados si hubiera más de una instancia desplegada.
     */
    private synchronized Integer siguienteNumero(String serie, String tipo) {
        Integer ultimoNumero = comprobantePagoRepository.findUltimoNumeroPorSerie(serie, tipo);
        return (ultimoNumero == null ? 0 : ultimoNumero) + 1;
    }

    private void validarDocumentoCliente(String requerido, String tipo, String numero, String nombre) {
        if (!requerido.equalsIgnoreCase(tipo == null ? "" : tipo.trim())) {
            throw new IllegalArgumentException("Para este comprobante debe seleccionar " + requerido);
        }
        String documento = numero == null ? "" : numero.trim();
        String patron = "DNI".equals(requerido) ? "\\d{8}" : "\\d{11}";
        if (!documento.matches(patron)) {
            throw new IllegalArgumentException("El " + requerido + " debe tener " + ("DNI".equals(requerido) ? "8" : "11") + " dígitos");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Debe validar y completar los datos del cliente");
        }
    }

    @Transactional
    public SesionCaja cerrarCaja(Long idSesion, BigDecimal saldoFinalFisico) {
        return cerrarCaja(idSesion, saldoFinalFisico, null, true);
    }

    @Transactional
    public SesionCaja cerrarCaja(Long idSesion, BigDecimal saldoFinalFisico,
                                 String username, boolean administrador) {
        return sesionCajaRepository.findById(idSesion).map(sesion -> {
            if (!"ABIERTA".equalsIgnoreCase(sesion.getEstado())) {
                throw new IllegalStateException("La sesión de caja ya está cerrada");
            }
            if (!administrador && (username == null || sesion.getUsuarioCajero() == null
                    || !username.equals(sesion.getUsuarioCajero().getUsername()))) {
                throw new IllegalStateException("Solo el cajero responsable puede cerrar esta sesión");
            }
            BigDecimal esperado = calcularSaldoEsperado(sesion);
            BigDecimal saldoCierre = saldoFinalFisico == null ? esperado : saldoFinalFisico;
            if (saldoCierre.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("El saldo físico final no puede ser negativo");
            }
            sesion.setFechaCierre(LocalDateTime.now());
            // Si el cierre no informa efectivo contado, se usa el saldo esperado
            // también como valor persistido para que el arqueo quede completo.
            sesion.setSaldoFinalFisico(saldoCierre);
            sesion.setEstado("CERRADA");

            BigDecimal descuadre = saldoCierre.subtract(esperado);
            sesion.setDescuadre(descuadre);

            return sesionCajaRepository.save(sesion);
        }).orElseThrow(() -> new IllegalArgumentException("Sesión no encontrada"));
    }
}
