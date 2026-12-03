package com.restogestion.controller;

import com.restogestion.entity.*;
import com.restogestion.repository.*;
import com.restogestion.service.CajaService;
import com.restogestion.service.CocinaService;
import com.restogestion.service.MesaService;
import com.restogestion.service.PedidoService;
import com.restogestion.service.ProductoService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final MesaRepository mesaRepository;
    private final MesaService mesaService;
    private final CajaService cajaService;
    private final CocinaService cocinaService;
    private final PedidoService pedidoService;
    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final PedidoRepository pedidoRepository;
    private final SesionCajaRepository sesionCajaRepository;
    private final ComprobantePagoRepository comprobantePagoRepository;
    private final ProductoService productoService;
    private final ConfiguracionRestauranteRepository configuracionRepository;
    private final PromocionRepository promocionRepository;

    public ApiController(MesaRepository mesaRepository,
                         MesaService mesaService,
                         CajaService cajaService,
                         CocinaService cocinaService,
                         PedidoService pedidoService,
                         ProductoRepository productoRepository,
                         CategoriaRepository categoriaRepository,
                         PedidoRepository pedidoRepository,
                         SesionCajaRepository sesionCajaRepository,
                         ComprobantePagoRepository comprobantePagoRepository,
                         ProductoService productoService,
                         ConfiguracionRestauranteRepository configuracionRepository,
                         PromocionRepository promocionRepository) {
        this.mesaRepository = mesaRepository;
        this.mesaService = mesaService;
        this.cajaService = cajaService;
        this.cocinaService = cocinaService;
        this.pedidoService = pedidoService;
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
        this.pedidoRepository = pedidoRepository;
        this.sesionCajaRepository = sesionCajaRepository;
        this.comprobantePagoRepository = comprobantePagoRepository;
        this.productoService = productoService;
        this.configuracionRepository = configuracionRepository;
        this.promocionRepository = promocionRepository;
    }

    // ----------------------------------------------------------
    // MESAS
    // ----------------------------------------------------------
    @GetMapping("/mesas")
    public List<Map<String, Object>> getMesas() {
        List<String> estadosActivos = List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO");
        return mesaRepository.findAllByOrderByNumeroMesaAsc().stream().map(mesa -> {
            Map<String, Object> resumen = new LinkedHashMap<>();
            resumen.put("idMesa", mesa.getIdMesa());
            resumen.put("numeroMesa", mesa.getNumeroMesa());
            resumen.put("capacidad", mesa.getCapacidad());
            resumen.put("estado", mesa.getEstado());
            resumen.put("comensalesActuales", mesa.getComensalesActuales());
            resumen.put("fechaApertura", mesa.getFechaApertura());
            var pedidosSesion = pedidoRepository
                    .findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(mesa.getIdMesa(), estadosActivos)
                    .stream()
                    .filter(pedido -> mesa.getFechaApertura() == null
                            || pedido.getFechaHora() == null
                            || !pedido.getFechaHora().isBefore(mesa.getFechaApertura()))
                    .filter(cajaService::estaPendienteDeCobro)
                    .toList();
            resumen.put("pedidoTomado", !List.of("LIBRE", "RESERVADA", "LIMPIEZA").contains(mesa.getEstado())
                    && !pedidosSesion.isEmpty());
            resumen.put("totalPedido", pedidosSesion.stream()
                    .map(Pedido::getTotalCalculado)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            return resumen;
        }).toList();
    }

    @PutMapping("/mesas/{id}/estado")
    public ResponseEntity<?> updateEstadoMesa(@PathVariable Long id, @RequestBody Map<String, String> body) {
        if (mesaService.obtenerPorId(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        try {
            return ResponseEntity.ok(mesaService.transicionarEstado(id, body.get("estado")));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ----------------------------------------------------------
    // PRODUCTOS Y CATEGORÍAS
    // ----------------------------------------------------------
    @GetMapping("/productos")
    public List<Producto> getProductos() {
        return productoRepository.findAll();
    }

    @GetMapping("/categorias")
    public List<Categoria> getCategorias() {
        return categoriaRepository.findByActivoTrueOrderByOrdenMenuAsc();
    }

    @GetMapping("/configuracion")
    public ConfiguracionRestaurante getConfiguracion() {
        return configuracionRepository.findFirstByOrderByIdConfiguracionAsc()
                .orElseGet(() -> crearConfiguracionPorDefecto());
    }

    @PutMapping("/configuracion")
    public ResponseEntity<?> updateConfiguracion(@RequestBody Map<String, String> body) {
        String nombre = body == null ? null : body.get("nombreNegocio");
        if (nombre == null || nombre.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El nombre del negocio es obligatorio"));
        }
        ConfiguracionRestaurante configuracion = configuracionRepository.findFirstByOrderByIdConfiguracionAsc()
                .orElseGet(this::crearConfiguracionPorDefecto);
        configuracion.setNombreNegocio(nombre.trim());
        configuracion.setRuc(body.get("ruc"));
        configuracion.setDescripcion(body.get("descripcion"));
        configuracion.setDireccion(body.get("direccion"));
        configuracion.setTelefonoRedes(body.get("telefonoRedes"));
        configuracion.setColorPrincipal(body.get("colorPrincipal"));
        configuracion.setColorSecundario(body.get("colorSecundario"));
        configuracion.setLogoUrl(body.get("logoUrl"));
        return ResponseEntity.ok(configuracionRepository.save(configuracion));
    }

    @GetMapping("/promociones")
    public List<Promocion> getPromociones() {
        return promocionRepository.findAllByOrderByFechaInicioDesc();
    }

    @PostMapping("/promociones")
    public ResponseEntity<?> crearPromocion(@RequestBody Promocion promocion) {
        if (promocion.getNombre() == null || promocion.getNombre().isBlank()
                || promocion.getFechaInicio() == null || promocion.getFechaFin() == null
                || promocion.getFechaFin().isBefore(promocion.getFechaInicio())
                || !descuentoValido(promocion.getDescuento())) {
            return ResponseEntity.badRequest().body(Map.of("error", "La promoción requiere nombre, fechas válidas y un descuento entre 0 y 100"));
        }
        promocion.setIdPromocion(null);
        promocion.setActivo(true);
        promocion.setProductos(productosDePromocion(promocion));
        return ResponseEntity.ok(promocionRepository.save(promocion));
    }

    @PutMapping("/promociones/{id}")
    public ResponseEntity<?> actualizarPromocion(@PathVariable Long id, @RequestBody Promocion datos) {
        if (datos.getNombre() == null || datos.getNombre().isBlank()
                || datos.getFechaInicio() == null || datos.getFechaFin() == null
                || datos.getFechaFin().isBefore(datos.getFechaInicio())
                || !descuentoValido(datos.getDescuento())) {
            return ResponseEntity.badRequest().body(Map.of("error", "La promoción requiere nombre, fechas válidas y un descuento entre 0 y 100"));
        }
        return promocionRepository.findById(id).map(actual -> {
            actual.setNombre(datos.getNombre().trim());
            actual.setDescripcion(datos.getDescripcion());
            actual.setDescuento(datos.getDescuento() == null ? BigDecimal.ZERO : datos.getDescuento());
            actual.setFechaInicio(datos.getFechaInicio());
            actual.setFechaFin(datos.getFechaFin());
            actual.setProductos(productosDePromocion(datos));
            return ResponseEntity.ok(promocionRepository.save(actual));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/promociones/{id}")
    public ResponseEntity<?> eliminarPromocion(@PathVariable Long id) {
        if (!promocionRepository.existsById(id)) return ResponseEntity.notFound().build();
        promocionRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Set<Producto> productosDePromocion(Promocion promocion) {
        if (promocion.getProductos() == null || promocion.getProductos().isEmpty()) return new LinkedHashSet<>();
        List<Long> ids = promocion.getProductos().stream().map(Producto::getIdProducto).filter(Objects::nonNull).toList();
        return new LinkedHashSet<>(productoRepository.findAllById(ids));
    }

    private boolean descuentoValido(BigDecimal descuento) {
        return descuento == null || (descuento.compareTo(BigDecimal.ZERO) >= 0
                && descuento.compareTo(BigDecimal.valueOf(100)) <= 0);
    }

    @PutMapping("/promociones/{id}/estado")
    public ResponseEntity<?> cambiarEstadoPromocion(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return promocionRepository.findById(id).map(promocion -> {
            Boolean activo = body == null ? null : body.get("activo");
            if (activo == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "El estado de la promoción es obligatorio"));
            }
            promocion.setActivo(activo);
            return ResponseEntity.ok(promocionRepository.save(promocion));
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ConfiguracionRestaurante crearConfiguracionPorDefecto() {
        ConfiguracionRestaurante configuracion = new ConfiguracionRestaurante();
        configuracion.setNombreNegocio("Mar y Limon Cevicheria");
        configuracion.setRuc("20601234567");
        configuracion.setDireccion("Av. La Marina 1234, San Miguel, Lima");
        configuracion.setTelefonoRedes("912268166");
        configuracion.setDescripcion("Sabores marinos preparados al momento");
        configuracion.setColorPrincipal("#1f7660");
        configuracion.setColorSecundario("#e9785e");
        return configuracionRepository.save(configuracion);
    }

    @PutMapping("/productos/{id}/stock")
    public ResponseEntity<?> adjustStock(@PathVariable Long id, @RequestBody Map<String, Integer> body) {
        Integer delta = body == null ? null : body.get("delta");
        if (delta == null || delta == 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "El ajuste de stock no puede ser cero"));
        }
        try {
            return ResponseEntity.ok(productoService.ajustarStock(id, BigDecimal.valueOf(delta)));
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("Producto no encontrado")) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ----------------------------------------------------------
    // PEDIDOS Y COMANDAS
    // ----------------------------------------------------------
    public static class PedidoRequest {
        public String numeroMesa;
        public String observaciones;
        public String origen = "SALON";
        public List<ItemRequest> items;

        public static class ItemRequest {
            public Long idProducto;
            public BigDecimal cantidad;
            public String notas;
        }
    }

    @PostMapping("/pedidos")
    public ResponseEntity<?> crearPedido(@RequestBody PedidoRequest req, Authentication authentication) {
        if (authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMINISTRADOR".equals(authority.getAuthority()))) {
            return ResponseEntity.status(403).body(Map.of("error", "El administrador solo puede consultar pedidos"));
        }
        if (req == null || req.numeroMesa == null || req.numeroMesa.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "La mesa es obligatoria"));
        }
        if (req.items == null || req.items.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "La comanda debe contener al menos un producto"));
        }
        try {
            List<PedidoService.DetalleItemDTO> items = req.items.stream()
                    .map(item -> item == null ? null
                            : new PedidoService.DetalleItemDTO(item.idProducto, item.cantidad, item.notas))
                    .toList();
            Pedido pedido = pedidoService.registrarComanda(
                    req.numeroMesa, req.origen, req.observaciones, items);

            return ResponseEntity.ok(Map.of(
                    "idPedido", pedido.getIdPedido(),
                    "total", pedido.getTotalCalculado(),
                    "estado", pedido.getEstadoPedido(),
                    "mensaje", "Pedido enviado a cocina con éxito"
            ));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ----------------------------------------------------------
    // COCINA / KDS
    // ----------------------------------------------------------
    @GetMapping("/cocina/tickets")
    public List<Map<String, Object>> getTicketsCocina() {
        List<Pedido> pedidosActivos = pedidoRepository.findByEstadoPedido("PENDIENTE");
        pedidosActivos.addAll(pedidoRepository.findByEstadoPedido("EN_PREPARACION"));
        pedidosActivos.addAll(pedidoRepository.findByEstadoPedido("LISTO"));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Pedido p : pedidosActivos) {
            List<String> itemsText = new ArrayList<>();
            for (DetallePedido d : p.getDetalles()) {
                itemsText.add(d.getCantidad().intValue() + " × " + d.getProducto().getNombreProducto());
            }

            Map<String, Object> map = new HashMap<>();
            map.put("idPedido", p.getIdPedido());
            map.put("table", p.getMesa() != null ? p.getMesa().getNumeroMesa() : "Barra");
            map.put("state", "PENDIENTE".equalsIgnoreCase(p.getEstadoPedido()) ? "Pendiente" : "EN_PREPARACION".equalsIgnoreCase(p.getEstadoPedido()) ? "Preparando" : "Listo");
            map.put("items", itemsText);
            String observaciones = p.getObservaciones();
            map.put("note", observaciones != null && observaciones.startsWith("Datos demo")
                    ? null : observaciones);
            map.put("total", p.getTotalCalculado());
            result.add(map);
        }
        return result;
    }

    @PutMapping("/cocina/pedidos/{id}/avanzar")
    public ResponseEntity<?> avanzarPedidoCocina(@PathVariable Long id) {
        try {
            Pedido pedido = cocinaService.avanzarEstadoPedido(id);
            return ResponseEntity.ok(Map.of(
                    "idPedido", pedido.getIdPedido(),
                    "nuevoEstado", pedido.getEstadoPedido()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // ----------------------------------------------------------
    // CAJA Y COBROS
    // ----------------------------------------------------------
    public static class CobroRequest {
        public String numeroMesa;
        public String tipoComprobante; // BOLETA_SIMPLE, BOLETA_DNI, FACTURA
        public String metodoPago;      // EFECTIVO, TARJETA, YAPE, PLIN
        public String tipoDocumentoCliente;
        public String numeroDocumentoCliente;
        public String nombreCliente;
        public String direccionCliente;
        public BigDecimal montoRecibido;
        public Long idPedidoSeleccionado;
    }

    public static class CobroSeparadoRequest {
        public String numeroMesa;
        public String tipoComprobante;
        public String metodoPago;
        public String tipoDocumentoCliente;
        public String numeroDocumentoCliente;
        public String nombreCliente;
        public String direccionCliente;
        public BigDecimal montoRecibido;
        public Integer cantidadCuentas;
        public List<CajaService.AsignacionDetalle> asignaciones;
    }

    public static class CierreCajaRequest {
        public Long idSesion;
        public BigDecimal saldoFinalFisico;
    }

    @PostMapping("/caja/cobrar")
    public ResponseEntity<?> procesarCobro(@RequestBody CobroRequest req) {
        if (req == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Los datos del cobro son obligatorios"));
        }
        try {
            ComprobantePago comprobante = cajaService.registrarCobro(
                    req.numeroMesa, req.tipoComprobante, req.metodoPago,
                    req.tipoDocumentoCliente, req.numeroDocumentoCliente,
                    req.nombreCliente, req.direccionCliente, req.montoRecibido,
                    req.idPedidoSeleccionado);
            return ResponseEntity.ok(Map.of(
                    "idComprobante", comprobante.getIdComprobante(),
                    "comprobante", comprobante.getSerie() + "-" + String.format("%06d", comprobante.getNumero()),
                    "total", comprobante.getImporteTotal(),
                    "vuelto", comprobante.getVueltoEntregado(),
                    "mensaje", "Cobro registrado exitosamente. Mesa en estado Limpieza."
            ));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/caja/cobrar-separado")
    public ResponseEntity<?> procesarCobroSeparado(@RequestBody CobroSeparadoRequest req) {
        if (req == null) return ResponseEntity.badRequest().body(Map.of("error", "Los datos del cobro son obligatorios"));
        try {
            List<ComprobantePago> comprobantes = cajaService.registrarCobrosSeparados(
                    req.numeroMesa, req.tipoComprobante, req.metodoPago,
                    req.tipoDocumentoCliente, req.numeroDocumentoCliente,
                    req.nombreCliente, req.direccionCliente, req.montoRecibido,
                    req.cantidadCuentas, req.asignaciones);
            return ResponseEntity.ok(Map.of(
                    "idsComprobantes", comprobantes.stream().map(ComprobantePago::getIdComprobante).toList(),
                    "comprobantes", comprobantes.stream().map(c -> c.getSerie() + "-" + String.format("%06d", c.getNumero())).toList(),
                    "totalCuentas", comprobantes.size(),
                    "mensaje", "Cuentas separadas registradas correctamente."));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/caja/resumen")
    public Map<String, Object> getResumenCaja() {
        SesionCaja sesion = sesionCajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA")
                .orElse(null);

        BigDecimal totalVentas = sesion != null ? sesion.getTotalVentas() : BigDecimal.ZERO;
        List<ComprobantePago> comprobantes = sesion != null
                ? comprobantePagoRepository.findBySesionCajaIdSesion(sesion.getIdSesion())
                : List.of();

        BigDecimal efectivo = BigDecimal.ZERO;
        BigDecimal tarjeta = BigDecimal.ZERO;
        BigDecimal billeteras = BigDecimal.ZERO;

        for (ComprobantePago c : comprobantes) {
            String m = c.getMetodoPago().getNombreMetodo().toUpperCase();
            switch (m) {
                case "EFECTIVO" -> efectivo = efectivo.add(c.getImporteTotal());
                case "TARJETA" -> tarjeta = tarjeta.add(c.getImporteTotal());
                default -> billeteras = billeteras.add(c.getImporteTotal());
            }
        }

        Map<String, Object> res = new HashMap<>();
        res.put("totalRecaudado", totalVentas);
        res.put("transacciones", comprobantes.size());
        res.put("efectivo", efectivo);
        res.put("tarjeta", tarjeta);
        res.put("billeteras", billeteras);
        res.put("montoInicial", sesion != null ? sesion.getMontoInicial() : BigDecimal.ZERO);
        res.put("idSesion", sesion != null ? sesion.getIdSesion() : null);
        return res;
    }

    @GetMapping("/reportes")
    @Transactional(readOnly = true)
    public Map<String, Object> getReportes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha inicial no puede ser posterior a la fecha final");
        }
        LocalDateTime inicio = desde == null ? null : desde.atStartOfDay();
        LocalDateTime fin = hasta == null ? null : hasta.plusDays(1).atStartOfDay().minusNanos(1);
        List<ComprobantePago> comprobantes = inicio != null && fin != null
                ? comprobantePagoRepository.findByFechaEmisionBetweenOrderByFechaEmisionDesc(inicio, fin)
                : inicio != null
                    ? comprobantePagoRepository.findByFechaEmisionGreaterThanEqualOrderByFechaEmisionDesc(inicio)
                    : fin != null
                        ? comprobantePagoRepository.findByFechaEmisionLessThanEqualOrderByFechaEmisionDesc(fin)
                        : comprobantePagoRepository.findAll();
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal efectivo = BigDecimal.ZERO;
        BigDecimal tarjeta = BigDecimal.ZERO;
        BigDecimal billeteras = BigDecimal.ZERO;
        List<Map<String, Object>> cobros = new ArrayList<>();
        Map<String, BigDecimal> ventasPorCategoria = new HashMap<>();
        Map<String, BigDecimal> unidadesPorProducto = new HashMap<>();

        for (ComprobantePago comprobante : comprobantes) {
            BigDecimal importe = comprobante.getImporteTotal() == null
                    ? BigDecimal.ZERO : comprobante.getImporteTotal();
            String metodo = comprobante.getMetodoPago() == null
                    ? "SIN MÉTODO" : comprobante.getMetodoPago().getNombreMetodo();

            total = total.add(importe);
            switch (metodo.toUpperCase()) {
                case "EFECTIVO" -> efectivo = efectivo.add(importe);
                case "TARJETA" -> tarjeta = tarjeta.add(importe);
                default -> billeteras = billeteras.add(importe);
            }

            Map<String, Object> fila = new HashMap<>();
            fila.put("idComprobante", comprobante.getIdComprobante());
            fila.put("fecha", comprobante.getFechaEmision());
            fila.put("comprobante", comprobante.getSerie() + "-" + String.format("%06d", comprobante.getNumero()));
            fila.put("pedido", comprobante.getPedido() == null ? null : comprobante.getPedido().getIdPedido());
            fila.put("metodo", metodo);
            fila.put("total", importe);
            Map<String, BigDecimal> productosDelComprobante = new HashMap<>();
            cobros.add(fila);
            if (comprobante.getDetallesFacturados() != null && !comprobante.getDetallesFacturados().isEmpty()) {
                for (ComprobanteDetalle facturado : comprobante.getDetallesFacturados()) {
                    DetallePedido detalle = facturado.getDetalle();
                    String producto = detalle.getProducto().getNombreProducto();
                    unidadesPorProducto.merge(producto, facturado.getCantidad(), BigDecimal::add);
                    productosDelComprobante.merge(producto, facturado.getCantidad(), BigDecimal::add);
                    String categoria = detalle.getProducto().getCategoria() == null
                            ? "Sin categoría" : detalle.getProducto().getCategoria().getNombreCategoria();
                    ventasPorCategoria.merge(categoria, facturado.getSubtotal(), BigDecimal::add);
                }
            } else {
                for (Pedido pedido : comprobante.getPedidosParaConsulta()) {
                    for (DetallePedido detalle : pedido.getDetalles()) {
                        String producto = detalle.getProducto().getNombreProducto();
                        unidadesPorProducto.merge(producto, detalle.getCantidad(), BigDecimal::add);
                        productosDelComprobante.merge(producto, detalle.getCantidad(), BigDecimal::add);
                        String categoria = detalle.getProducto().getCategoria() == null
                                ? "Sin categoría" : detalle.getProducto().getCategoria().getNombreCategoria();
                        ventasPorCategoria.merge(categoria, detalle.getSubtotal(), BigDecimal::add);
                    }
                }
            }
            fila.put("productos", productosDelComprobante.entrySet().stream()
                    .map(entry -> Map.of("producto", entry.getKey(), "unidades", entry.getValue()))
                    .toList());
        }

        cobros.sort(Comparator.comparing(
                fila -> (LocalDateTime) fila.get("fecha"),
                Comparator.nullsLast(Comparator.reverseOrder())
        ));

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("total", total);
        respuesta.put("efectivo", efectivo);
        respuesta.put("tarjeta", tarjeta);
        respuesta.put("billeteras", billeteras);
        respuesta.put("cobros", cobros);
        respuesta.put("transacciones", cobros.size());
        respuesta.put("desde", desde);
        respuesta.put("hasta", hasta);
        respuesta.put("porMetodo", List.of(
                Map.of("metodo", "EFECTIVO", "total", efectivo),
                Map.of("metodo", "TARJETA", "total", tarjeta),
                Map.of("metodo", "BILLETERAS", "total", billeteras)));
        respuesta.put("porCategoria", ventasPorCategoria.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(entry -> Map.of("categoria", entry.getKey(), "total", entry.getValue()))
                .toList());
        respuesta.put("productosMasVendidos", unidadesPorProducto.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .limit(10)
                .map(entry -> Map.of("producto", entry.getKey(), "unidades", entry.getValue()))
                .toList());
        return respuesta;
    }

    @GetMapping(value = "/reportes/export.csv", produces = "text/csv")
    @Transactional(readOnly = true)
    public ResponseEntity<String> exportarReportesCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cobros = (List<Map<String, Object>>) getReportes(desde, hasta).get("cobros");
        StringBuilder csv = new StringBuilder("Fecha,Comprobante,Pedido,Método,Total\n");
        for (Map<String, Object> cobro : cobros) {
            csv.append(csvValue(cobro.get("fecha"))).append(',')
                    .append(csvValue(cobro.get("comprobante"))).append(',')
                    .append(csvValue(cobro.get("pedido"))).append(',')
                    .append(csvValue(cobro.get("metodo"))).append(',')
                    .append(csvValue(cobro.get("total"))).append('\n');
        }
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=restogestion-reportes.csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body("\uFEFF" + csv);
    }

    private String csvValue(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    @PostMapping("/caja/cierre")
    @Transactional
    public ResponseEntity<?> cerrarCaja(@RequestBody CierreCajaRequest req, Authentication authentication) {
        if (req == null || req.idSesion == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "La sesión de caja es obligatoria"));
        }
        try {
            boolean administrador = authentication != null && authentication.getAuthorities().stream()
                    .anyMatch(authority -> "ROLE_ADMINISTRADOR".equals(authority.getAuthority()));
            SesionCaja sesion = cajaService.cerrarCaja(req.idSesion, req.saldoFinalFisico,
                    authentication == null ? null : authentication.getName(), administrador);
            return ResponseEntity.ok(Map.of(
                    "idSesion", sesion.getIdSesion(),
                    "estado", sesion.getEstado(),
                    "descuadre", sesion.getDescuadre()
            ));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

}
