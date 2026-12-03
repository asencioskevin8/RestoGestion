package com.restogestion.controller;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.restogestion.entity.Pedido;
import com.restogestion.repository.CategoriaRepository;
import com.restogestion.service.MesaService;
import com.restogestion.service.PedidoService;
import com.restogestion.service.ProductoService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.LinkedHashMap;

@Controller
@RequestMapping("/pedidos")
public class PedidoController {

    private final PedidoService pedidoService;
    private final MesaService mesaService;
    private final ProductoService productoService;
    private final CategoriaRepository categoriaRepository;

    public PedidoController(PedidoService pedidoService, MesaService mesaService, ProductoService productoService,
                            CategoriaRepository categoriaRepository) {
        this.pedidoService = pedidoService;
        this.mesaService = mesaService;
        this.productoService = productoService;
        this.categoriaRepository = categoriaRepository;
    }
    //Muestra el listado de pedidos registrados.
    @GetMapping
    public String listarPedidos(@RequestParam(name = "estado", required = false, defaultValue = "TODOS") String estado,
                                Model model, Authentication authentication) {
        String filtro = estado == null ? "TODOS" : estado.toUpperCase();
        LocalDateTime inicio = LocalDate.now().atStartOfDay();
        LocalDateTime fin = inicio.plusDays(1);
        boolean esMesero = tieneRol(authentication, "ROLE_MESERO");
        boolean esAdministrador = tieneRol(authentication, "ROLE_ADMINISTRADOR");
        String username = esMesero && authentication != null ? authentication.getName() : null;
        String estadoConsulta = "TODOS".equals(filtro) ? null : filtro;
        List<Pedido> pedidosDelDia = pedidoService.listarPedidosDelDia(inicio, fin, null, username);
        List<Pedido> pedidos = estadoConsulta == null
                ? pedidosDelDia
                : pedidoService.listarPedidosDelDia(inicio, fin, estadoConsulta, username);
        model.addAttribute("pedidos", pedidos);
        model.addAttribute("estadoFiltro", filtro);
        model.addAttribute("esMesero", esMesero);
        model.addAttribute("esAdministrador", esAdministrador);
        model.addAttribute("fechaConsulta", LocalDate.now());
        Map<String, Long> conteoEstados = new LinkedHashMap<>();
        conteoEstados.put("TOTAL", (long) pedidosDelDia.size());
        conteoEstados.put("PENDIENTE", pedidosDelDia.stream().filter(p -> "PENDIENTE".equals(p.getEstadoPedido())).count());
        conteoEstados.put("EN_PREPARACION", pedidosDelDia.stream().filter(p -> "EN_PREPARACION".equals(p.getEstadoPedido())).count());
        conteoEstados.put("LISTO", pedidosDelDia.stream().filter(p -> "LISTO".equals(p.getEstadoPedido())).count());
        conteoEstados.put("ENTREGADO", pedidosDelDia.stream().filter(p -> "ENTREGADO".equals(p.getEstadoPedido())).count());
        model.addAttribute("conteoEstados", conteoEstados);
        model.addAttribute("puedeCrearPedido", esMesero);
        return "pedidos/index";
    }

    private boolean tieneRol(Authentication authentication, String rol) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> rol.equals(authority.getAuthority()));
    }

    // Muestra el formulario para tomar un nuevo pedido/comanda.
    @GetMapping("/nuevo")
    public String nuevoPedidoForm(@RequestParam(name = "numeroMesa", required = false) String numeroMesa,
                                  Model model, RedirectAttributes flash) {
        if (numeroMesa == null || numeroMesa.isBlank()) {
            flash.addFlashAttribute("error", "Selecciona una mesa antes de registrar la comanda.");
            return "redirect:/mesas";
        }
        var mesa = mesaService.obtenerPorNumero(numeroMesa).orElse(null);
        if (mesa == null) {
            flash.addFlashAttribute("error", "Mesa no encontrada: " + numeroMesa);
            return "redirect:/mesas";
        }
        model.addAttribute("mesaSeleccionada", mesa);
        model.addAttribute("mesaTienePedido", pedidoService.mesaTienePedidoActivo(mesa.getIdMesa()));
        model.addAttribute("productos", productoService.listarTodos());
        model.addAttribute("categorias", categoriaRepository.findByActivoTrueOrderByOrdenMenuAsc());
        return "pedidos/form";
    }

    //Procesa la creación manual del pedido con validación de stock y cálculo de totales.
    @PostMapping("/guardar")
    public String guardarPedido(@RequestParam("numeroMesa") String numeroMesa,
                                @RequestParam(name = "origen", defaultValue = "SALON") String origen,
                                @RequestParam(name = "observaciones", required = false) String observaciones,
                                @RequestParam(name = "productoId") List<Long> productoIds,
                                @RequestParam(name = "cantidad") List<BigDecimal> cantidades,
                                @RequestParam(name = "notas", required = false) List<String> notas,
                                RedirectAttributes flash) {
        try {
            List<PedidoService.DetalleItemDTO> items = new ArrayList<>();
            for (int i = 0; i < productoIds.size(); i++) {
                String nota = notas != null && i < notas.size() ? notas.get(i) : null;
                items.add(new PedidoService.DetalleItemDTO(productoIds.get(i), cantidades.get(i), nota));
            }
            Pedido pedidoGuardado = pedidoService.registrarComanda(numeroMesa, origen, observaciones, items);
            flash.addFlashAttribute("mensaje", "Pedido #" + pedidoGuardado.getIdPedido() + " creado con éxito en Mesa " + numeroMesa + ".");
            return "redirect:/pedidos";
        } catch (IllegalArgumentException | IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/pedidos/nuevo";
        }
    }

    @PostMapping("/entregar")
    public String marcarEntregado(@RequestParam Long idPedido,
                                  Authentication authentication,
                                  RedirectAttributes flash) {
        try {
            Pedido pedido = pedidoService.marcarEntregado(idPedido,
                    authentication == null ? null : authentication.getName());
            flash.addFlashAttribute("mensaje", "Pedido #" + pedido.getIdPedido() + " marcado como entregado.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/pedidos?estado=LISTO";
    }

    @PostMapping("/cancelar")
    public String cancelarPedido(@RequestParam Long idPedido, RedirectAttributes flash) {
        try {
            Pedido pedido = pedidoService.cancelarPedido(idPedido);
            flash.addFlashAttribute("mensaje", "Pedido #" + pedido.getIdPedido()
                    + " cancelado. El stock fue devuelto al inventario.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/pedidos";
    }
}
