package com.restogestion.controller;

import com.restogestion.entity.Mesa;
import com.restogestion.entity.Pedido;
import com.restogestion.entity.SesionCaja;
import com.restogestion.repository.MesaRepository;
import com.restogestion.repository.PedidoRepository;
import com.restogestion.repository.ComprobantePagoRepository;
import com.restogestion.repository.ConfiguracionRestauranteRepository;
import com.restogestion.service.CajaService;
import org.springframework.stereotype.Controller;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/caja")
public class CajaController {

    private final CajaService cajaService;
    private final MesaRepository mesaRepository;
    private final PedidoRepository pedidoRepository;
    private final ComprobantePagoRepository comprobantePagoRepository;
    private final ConfiguracionRestauranteRepository configuracionRepository;

    public CajaController(CajaService cajaService, MesaRepository mesaRepository,
                          PedidoRepository pedidoRepository,
                          ComprobantePagoRepository comprobantePagoRepository,
                          ConfiguracionRestauranteRepository configuracionRepository) {
        this.cajaService = cajaService;
        this.mesaRepository = mesaRepository;
        this.pedidoRepository = pedidoRepository;
        this.comprobantePagoRepository = comprobantePagoRepository;
        this.configuracionRepository = configuracionRepository;
    }

    @GetMapping
    public String resumen(Model model) {
        // Caja puede cobrar cualquier mesa que tenga pedidos pendientes. No se
        // exige que el estado visual ya sea CUENTA: así se evita bloquear el
        // cobro cuando el mesero aún no solicitó la cuenta desde el mapa.
        List<Mesa> todasLasMesas = mesaRepository.findAllByOrderByNumeroMesaAsc();
        List<String> estadosActivos = List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO");
        Map<Long, List<Pedido>> pedidosPorMesa = new HashMap<>();
        Map<Long, BigDecimal> totalesPorMesa = new HashMap<>();
        for (Mesa mesa : todasLasMesas) {
            List<Pedido> pedidos = pedidoRepository
                    .findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(mesa.getIdMesa(), estadosActivos)
                    .stream()
                    .filter(pedido -> mesa.getFechaApertura() == null
                            || pedido.getFechaHora() == null
                            || !pedido.getFechaHora().isBefore(mesa.getFechaApertura()))
                    .filter(cajaService::estaPendienteDeCobro)
                    .toList();
            pedidosPorMesa.put(mesa.getIdMesa(), pedidos);
            totalesPorMesa.put(mesa.getIdMesa(), pedidos.stream()
                    .map(Pedido::getTotalCalculado)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
        }
        List<Mesa> mesas = todasLasMesas.stream()
                .filter(mesa -> !pedidosPorMesa.getOrDefault(mesa.getIdMesa(), List.of()).isEmpty())
                .toList();
        var sesion = cajaService.obtenerSesionActiva().orElse(null);
        model.addAttribute("sesion", sesion);
        model.addAttribute("saldoEsperado", sesion == null ? BigDecimal.ZERO : cajaService.calcularSaldoEsperado(sesion));
        model.addAttribute("mesas", mesas);
        model.addAttribute("mesasConCobro", mesas.stream().map(Mesa::getIdMesa).collect(Collectors.toSet()));
        model.addAttribute("pedidosPorMesa", pedidosPorMesa);
        model.addAttribute("totalesPorMesa", totalesPorMesa);
        // Un pedido con comprobante ya no debe aparecer como pendiente para caja.
        List<Pedido> pedidosPendientes = pedidoRepository.findByEstadoPedidoIn(
                        java.util.List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "ENTREGADO"))
                .stream()
                .filter(cajaService::estaPendienteDeCobro)
                .toList();
        model.addAttribute("pedidosActivos", pedidosPendientes);
        return "caja/index";
    }

    @PostMapping("/cobrar")
    public String cobrar(@RequestParam String numeroMesa,
                         @RequestParam String tipoComprobante,
                         @RequestParam String metodoPago,
                         @RequestParam(required = false) String tipoDocumentoCliente,
                         @RequestParam(required = false) String numeroDocumentoCliente,
                         @RequestParam(required = false) String nombreCliente,
                         @RequestParam(required = false) String direccionCliente,
                         @RequestParam(required = false) BigDecimal montoRecibido,
                         @RequestParam(required = false) Long idPedidoSeleccionado,
                         RedirectAttributes flash) {
        try {
            var comprobante = cajaService.registrarCobro(numeroMesa, tipoComprobante, metodoPago,
                    tipoDocumentoCliente, numeroDocumentoCliente, nombreCliente, direccionCliente,
                    montoRecibido, idPedidoSeleccionado);
            return "redirect:/caja/comprobante/" + comprobante.getIdComprobante();
        } catch (IllegalArgumentException | IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/caja";
    }

    @GetMapping("/comprobante/{id}")
    public String comprobante(@PathVariable Long id, Model model, RedirectAttributes flash) {
        return comprobantePagoRepository.findComprobanteParaImpresion(id).map(comprobante -> {
            model.addAttribute("comprobante", comprobante);
            model.addAttribute("configuracion", configuracionRepository.findFirstByOrderByIdConfiguracionAsc().orElse(null));
            return "caja/comprobante";
        }).orElseGet(() -> {
            flash.addFlashAttribute("error", "Comprobante no encontrado");
            return "redirect:/caja";
        });
    }

    @PostMapping("/apertura")
    public String abrir(@RequestParam BigDecimal montoInicial, Authentication authentication, RedirectAttributes flash) {
        try {
            cajaService.abrirCaja(montoInicial, authentication.getName());
            flash.addFlashAttribute("mensaje", "Caja abierta correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/caja";
    }

    @PostMapping("/cierre")
    public String cerrar(@RequestParam Long idSesion,
                         @RequestParam(required = false) BigDecimal saldoFinalFisico,
                         Authentication authentication,
                         RedirectAttributes flash) {
        try {
            boolean administrador = authentication.getAuthorities().stream()
                    .anyMatch(authority -> "ROLE_ADMINISTRADOR".equals(authority.getAuthority()));
            SesionCaja sesion = cajaService.cerrarCaja(idSesion, saldoFinalFisico,
                    authentication.getName(), administrador);
            flash.addFlashAttribute("mensaje", "Caja cerrada. Descuadre: S/ " + sesion.getDescuadre());
        } catch (IllegalArgumentException | IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/caja";
    }
}
