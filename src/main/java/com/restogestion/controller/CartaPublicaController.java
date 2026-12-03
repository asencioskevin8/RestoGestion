package com.restogestion.controller;

import com.restogestion.repository.CategoriaRepository;
import com.restogestion.repository.ConfiguracionRestauranteRepository;
import com.restogestion.repository.ProductoRepository;
import com.restogestion.repository.PromocionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;

import java.time.LocalDate;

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
        model.addAttribute("promociones", promocionRepository
                .findByActivoTrueAndFechaInicioLessThanEqualAndFechaFinGreaterThanEqualOrderByFechaInicioAsc(
                        LocalDate.now(), LocalDate.now()));
        return "carta-publica";
    }
}
