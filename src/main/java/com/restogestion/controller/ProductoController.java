package com.restogestion.controller;

import com.restogestion.entity.Producto;
import com.restogestion.repository.CategoriaRepository;
import com.restogestion.service.ProductoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/menu")
public class ProductoController {

    @Autowired
    private ProductoService productoService;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @GetMapping
    public String listarMenu(@RequestParam(required = false) String q,
                             @RequestParam(required = false) Long categoriaId,
                             @RequestParam(defaultValue = "TODOS") String stock,
                             Model model) {
        String termino = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String filtroStock = stock == null ? "TODOS" : stock.trim().toUpperCase(Locale.ROOT);
        List<Producto> productos = productoService.listarTodos().stream()
                .filter(producto -> termino.isBlank()
                        || producto.getNombreProducto().toLowerCase(Locale.ROOT).contains(termino)
                        || (producto.getDescripcion() != null
                            && producto.getDescripcion().toLowerCase(Locale.ROOT).contains(termino)))
                .filter(producto -> categoriaId == null
                        || (producto.getCategoria() != null
                            && categoriaId.equals(producto.getCategoria().getIdCategoria())))
                .filter(producto -> switch (filtroStock) {
                    case "DISPONIBLE" -> producto.getStockActual() != null
                            && producto.getStockActual().compareTo(java.math.BigDecimal.ZERO) > 0;
                    case "AGOTADO" -> producto.getStockActual() == null
                            || producto.getStockActual().compareTo(java.math.BigDecimal.ZERO) <= 0;
                    default -> true;
                })
                .toList();
        model.addAttribute("productos", productos);
        model.addAttribute("categorias", categoriaRepository.findByActivoTrueOrderByOrdenMenuAsc());
        model.addAttribute("filtroNombre", q == null ? "" : q);
        model.addAttribute("filtroCategoria", categoriaId);
        model.addAttribute("filtroStock", filtroStock);
        return "menu/index";
    }

    @GetMapping("/nuevo")
    public String mostrarFormularioNuevo(Model model) {
        model.addAttribute("producto", new Producto());
        model.addAttribute("categorias", categoriaRepository.findByActivoTrueOrderByOrdenMenuAsc());
        return "menu/form";
    }

    @GetMapping("/editar/{id}")
    public String mostrarFormularioEditar(@PathVariable("id") Long id, Model model) {
        Producto producto = productoService.obtenerPorId(id);
        if (producto == null) {
            return "redirect:/menu";
        }
        model.addAttribute("producto", producto);
        model.addAttribute("categorias", categoriaRepository.findByActivoTrueOrderByOrdenMenuAsc());
        return "menu/form";
    }

    @PostMapping("/guardar")
    public String guardarProducto(@Valid @ModelAttribute("producto") Producto producto,
                                  BindingResult resultado,
                                  @RequestParam("categoriaId") Long categoriaId,
                                  Model model) {
        if (categoriaId != null) {
            categoriaRepository.findById(categoriaId).ifPresent(producto::setCategoria);
        }
        if (producto.getCategoria() == null) {
            resultado.rejectValue("categoria", "producto.categoria", "La categoría es obligatoria");
        }
        // @Valid valida la relación categoria antes de que el controlador la asigne
        // desde categoriaId. Ese error aislado no debe impedir el guardado.
        boolean hayErroresReales = !resultado.getGlobalErrors().isEmpty()
                || resultado.getFieldErrors().stream()
                .anyMatch(error -> !"categoria".equals(error.getField()));
        if (hayErroresReales || producto.getCategoria() == null) {
            model.addAttribute("categorias", categoriaRepository.findByActivoTrueOrderByOrdenMenuAsc());
            return "menu/form";
        }
        if (producto.getControlaStock() == null) producto.setControlaStock(true);
        if (producto.getDisponible() == null) producto.setDisponible(true);
        productoService.guardar(producto);
        return "redirect:/menu";
    }

    @PostMapping("/eliminar/{id}")
    public String eliminarProducto(@PathVariable("id") Long id) {
        productoService.eliminar(id);
        return "redirect:/menu";
    }
}
