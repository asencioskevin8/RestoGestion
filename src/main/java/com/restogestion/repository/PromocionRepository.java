package com.restogestion.repository;

import com.restogestion.entity.Promocion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface PromocionRepository extends JpaRepository<Promocion, Long> {
    List<Promocion> findByActivoTrueAndFechaInicioLessThanEqualAndFechaFinGreaterThanEqualOrderByFechaInicioAsc(LocalDate desde, LocalDate hasta);
    List<Promocion> findAllByOrderByFechaInicioDesc();
}
