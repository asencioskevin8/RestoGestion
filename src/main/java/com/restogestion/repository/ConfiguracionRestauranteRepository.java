package com.restogestion.repository;

import com.restogestion.entity.ConfiguracionRestaurante;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ConfiguracionRestauranteRepository extends JpaRepository<ConfiguracionRestaurante, Long> {
    Optional<ConfiguracionRestaurante> findFirstByOrderByIdConfiguracionAsc();
}
