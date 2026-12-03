package com.restogestion.repository;

import com.restogestion.entity.ComprobanteDetalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ComprobanteDetalleRepository extends JpaRepository<ComprobanteDetalle, Long> {
    List<ComprobanteDetalle> findByDetallePedidoIdPedido(Long idPedido);
}
