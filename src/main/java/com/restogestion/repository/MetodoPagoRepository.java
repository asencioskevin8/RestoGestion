package com.restogestion.repository;

import com.restogestion.entity.MetodoPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface MetodoPagoRepository extends JpaRepository<MetodoPago, Long> {
    @Query("SELECT m FROM MetodoPago m WHERE UPPER(TRIM(m.nombreMetodo)) = UPPER(TRIM(:nombreMetodo))")
    Optional<MetodoPago> findByNombreMetodo(@Param("nombreMetodo") String nombreMetodo);
    List<MetodoPago> findByActivoTrue();
}
