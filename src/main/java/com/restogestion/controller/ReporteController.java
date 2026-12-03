package com.restogestion.controller;

import com.restogestion.entity.ComprobantePago;
import com.restogestion.entity.DetallePedido;
import com.restogestion.entity.ComprobanteDetalle;
import com.restogestion.repository.ComprobantePagoRepository;
import com.restogestion.repository.SesionCajaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

@Controller
@RequestMapping("/reportes")
public class ReporteController {
    private final ComprobantePagoRepository comprobanteRepository;
    private final SesionCajaRepository sesionRepository;

    public ReporteController(ComprobantePagoRepository comprobanteRepository, SesionCajaRepository sesionRepository) {
        this.comprobanteRepository = comprobanteRepository;
        this.sesionRepository = sesionRepository;
    }

    @GetMapping
    public String reportes(Model model,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha inicial no puede ser posterior a la fecha final");
        }
        LocalDateTime inicio = desde == null ? null : desde.atStartOfDay();
        LocalDateTime fin = hasta == null ? null : hasta.plusDays(1).atStartOfDay().minusNanos(1);
        List<ComprobantePago> comprobantes = inicio != null && fin != null
                ? comprobanteRepository.findByFechaEmisionBetweenOrderByFechaEmisionDesc(inicio, fin)
                : inicio != null
                    ? comprobanteRepository.findByFechaEmisionGreaterThanEqualOrderByFechaEmisionDesc(inicio)
                    : fin != null
                        ? comprobanteRepository.findByFechaEmisionLessThanEqualOrderByFechaEmisionDesc(fin)
                        : comprobanteRepository.findAll();
        BigDecimal efectivo = sumarPorMetodo(comprobantes, "EFECTIVO");
        BigDecimal tarjeta = sumarPorMetodo(comprobantes, "TARJETA");
        BigDecimal yape = sumarPorMetodo(comprobantes, "YAPE");
        BigDecimal plin = sumarPorMetodo(comprobantes, "PLIN");
        BigDecimal total = efectivo.add(tarjeta).add(yape).add(plin);
        model.addAttribute("comprobantes", comprobantes);
        model.addAttribute("sesiones", sesionRepository.findAll());
        model.addAttribute("efectivo", efectivo);
        model.addAttribute("tarjeta", tarjeta);
        model.addAttribute("yape", yape);
        model.addAttribute("plin", plin);
        model.addAttribute("total", total);
        model.addAttribute("desde", desde);
        model.addAttribute("hasta", hasta);
        model.addAttribute("productosMasVendidos", productosMasVendidos(comprobantes));
        model.addAttribute("ventasPorCategoria", ventasPorCategoria(comprobantes));
        return "reportes/index";
    }

    private List<Map<String, Object>> productosMasVendidos(List<ComprobantePago> comprobantes) {
        Map<String, BigDecimal> acumulado = new HashMap<>();
        for (ComprobantePago comprobante : comprobantes) {
            if (comprobante.getDetallesFacturados() != null && !comprobante.getDetallesFacturados().isEmpty()) {
                for (ComprobanteDetalle facturado : comprobante.getDetallesFacturados()) {
                    acumulado.merge(facturado.getDetalle().getProducto().getNombreProducto(), facturado.getCantidad(), BigDecimal::add);
                }
            } else {
                for (var pedido : comprobante.getPedidosParaConsulta()) {
                    for (DetallePedido detalle : pedido.getDetalles()) {
                    acumulado.merge(detalle.getProducto().getNombreProducto(), detalle.getCantidad(), BigDecimal::add);
                    }
                }
            }
        }
        return acumulado.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .limit(10)
                .<Map<String, Object>>map(entry -> Map.of(
                        "producto", (Object) entry.getKey(),
                        "unidades", (Object) entry.getValue()))
                .toList();
    }

    private List<Map<String, Object>> ventasPorCategoria(List<ComprobantePago> comprobantes) {
        Map<String, BigDecimal> acumulado = new HashMap<>();
        for (ComprobantePago comprobante : comprobantes) {
            if (comprobante.getDetallesFacturados() != null && !comprobante.getDetallesFacturados().isEmpty()) {
                for (ComprobanteDetalle facturado : comprobante.getDetallesFacturados()) {
                    DetallePedido detalle = facturado.getDetalle();
                    String categoria = detalle.getProducto().getCategoria() == null
                            ? "Sin categoría" : detalle.getProducto().getCategoria().getNombreCategoria();
                    acumulado.merge(categoria, facturado.getSubtotal(), BigDecimal::add);
                }
            } else {
                for (var pedido : comprobante.getPedidosParaConsulta()) {
                    for (DetallePedido detalle : pedido.getDetalles()) {
                    String categoria = detalle.getProducto().getCategoria() == null
                            ? "Sin categoría" : detalle.getProducto().getCategoria().getNombreCategoria();
                    acumulado.merge(categoria, detalle.getSubtotal(), BigDecimal::add);
                    }
                }
            }
        }
        return acumulado.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .<Map<String, Object>>map(entry -> Map.of(
                        "categoria", (Object) entry.getKey(),
                        "total", (Object) entry.getValue()))
                .toList();
    }

    private BigDecimal sumarPorMetodo(List<ComprobantePago> comprobantes, String metodo) {
        return comprobantes.stream()
                .filter(c -> c.getMetodoPago() != null && metodo.equalsIgnoreCase(c.getMetodoPago().getNombreMetodo()))
                .map(ComprobantePago::getImporteTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
