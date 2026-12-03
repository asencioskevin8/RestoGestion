package com.restogestion.controller;

import com.restogestion.repository.ComprobantePagoRepository;
import com.restogestion.repository.ConfiguracionRestauranteRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/comprobantes")
public class ComprobanteController {

    private final ComprobantePagoRepository comprobanteRepository;
    private final ConfiguracionRestauranteRepository configuracionRepository;

    public ComprobanteController(ComprobantePagoRepository comprobanteRepository,
                                 ConfiguracionRestauranteRepository configuracionRepository) {
        this.comprobanteRepository = comprobanteRepository;
        this.configuracionRepository = configuracionRepository;
    }

    @GetMapping("/verificar/{id}")
    public String verificar(@PathVariable Long id, Model model) {
        return comprobanteRepository.findComprobanteParaImpresion(id).map(comprobante -> {
            model.addAttribute("comprobante", comprobante);
            model.addAttribute("configuracion", configuracionRepository.findFirstByOrderByIdConfiguracionAsc().orElse(null));
            model.addAttribute("verificacionPublica", true);
            return "caja/comprobante";
        }).orElse("error");
    }
}
