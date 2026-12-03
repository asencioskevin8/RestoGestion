package com.restogestion.controller;

import com.restogestion.repository.CategoriaRepository;
import com.restogestion.repository.ConfiguracionRestauranteRepository;
import com.restogestion.repository.ProductoRepository;
import com.restogestion.repository.PromocionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;

@Controller
public class CartaPublicaController {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ConfiguracionRestauranteRepository configuracionRepository;
    private final PromocionRepository promocionRepository;

    public CartaPublicaController(ProductoRepository productoRepository,
                                  CategoriaRepository categoriaRepository,
                                  ConfiguracionRestauranteRepository configuracionRepository,
                                  PromocionRepository promocionRepository) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
        this.configuracionRepository = configuracionRepository;
        this.promocionRepository = promocionRepository;
    }

    @org.springframework.web.bind.annotation.GetMapping("/carta")
    public String carta(Model model) {
        model.addAttribute("productos", productoRepository.findByDisponibleTrueOrderByNombreProductoAsc());
        model.addAttribute("categorias", categoriaRepository.findByActivoTrueOrderByOrdenMenuAsc());
        model.addAttribute("configuracion", configuracionRepository.findFirstByOrderByIdConfiguracionAsc()
                .orElse(null));
        LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
        var promociones = promocionRepository
                .findByActivoTrueAndFechaInicioLessThanEqualAndFechaFinGreaterThanEqualOrderByFechaInicioAsc(hoy, hoy);
        promociones.forEach(promocion -> promocion.setProductos(new LinkedHashSet<>(promocion.getProductos().stream()
                .filter(producto -> Boolean.TRUE.equals(producto.getDisponible())
                        && producto.getStockActual() != null
                        && producto.getStockActual().signum() > 0)
                .toList())));
        model.addAttribute("promociones", promociones);
        return "carta-publica";
    }
}
