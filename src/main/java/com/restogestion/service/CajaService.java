package com.restogestion.service;

import com.restogestion.entity.ComprobantePago;
import com.restogestion.entity.Mesa;
import com.restogestion.entity.MetodoPago;
import com.restogestion.entity.Pedido;
import com.restogestion.entity.SesionCaja;
import com.restogestion.entity.Usuario;
import com.restogestion.repository.ComprobantePagoRepository;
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
import java.util.LinkedHashSet;
import java.util.Optional;

@Service
public class CajaService {

    private final SesionCajaRepository sesionCajaRepository;
    private final ComprobantePagoRepository comprobantePagoRepository;
    private final PedidoRepository pedidoRepository;
    private final MesaRepository mesaRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final UsuarioRepository usuarioRepository;

    public CajaService(SesionCajaRepository sesionCajaRepository,
                       ComprobantePagoRepository comprobantePagoRepository,
                       PedidoRepository pedidoRepository,
                       MesaRepository mesaRepository,
                       MetodoPagoRepository metodoPagoRepository,
                       UsuarioRepository usuarioRepository) {
        this.sesionCajaRepository = sesionCajaRepository;
        this.comprobantePagoRepository = comprobantePagoRepository;
        this.pedidoRepository = pedidoRepository;
        this.mesaRepository = mesaRepository;
        this.metodoPagoRepository = metodoPagoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public Optional<SesionCaja> obtenerSesionActiva() {
        return sesionCajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA");
    }

    /**
     * Un pedido solo puede participar una vez en un comprobante. La relación
     * comprobante-pedido cubre tanto el pedido principal como los pedidos
     * adicionales incluidos en un cobro acumulado.
     */
    public boolean estaPendienteDeCobro(Pedido pedido) {
        return pedido != null
                && pedido.getIdPedido() != null
                && comprobantePagoRepository.findByPedidoIdPedido(pedido.getIdPedido()).isEmpty()
                && !comprobantePagoRepository.existsByPedidosIncluidosIdPedido(pedido.getIdPedido());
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

        BigDecimal total = pedidosCobrados.stream()
                .map(Pedido::getTotalCalculado)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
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
