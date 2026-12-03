package com.restogestion.repository;

import com.restogestion.entity.ComprobantePago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

@Repository
public interface ComprobantePagoRepository extends JpaRepository<ComprobantePago, Long> {
    List<ComprobantePago> findAllByPedidoIdPedido(Long idPedido);
    boolean existsByPedidosIncluidosIdPedido(Long idPedido);
    List<ComprobantePago> findBySesionCajaIdSesion(Long idSesion);
    List<ComprobantePago> findByFechaEmisionBetweenOrderByFechaEmisionDesc(LocalDateTime desde, LocalDateTime hasta);
    List<ComprobantePago> findByFechaEmisionGreaterThanEqualOrderByFechaEmisionDesc(LocalDateTime desde);
    List<ComprobantePago> findByFechaEmisionLessThanEqualOrderByFechaEmisionDesc(LocalDateTime hasta);

    @Query("SELECT DISTINCT c FROM ComprobantePago c "
            + "JOIN FETCH c.pedido p "
            + "LEFT JOIN FETCH p.mesa "
            + "LEFT JOIN FETCH p.detalles d "
            + "LEFT JOIN FETCH d.producto "
            + "LEFT JOIN FETCH c.pedidosIncluidos "
            + "JOIN FETCH c.metodoPago "
            + "WHERE c.idComprobante = :id")
    Optional<ComprobantePago> findComprobanteParaImpresion(@Param("id") Long id);

    @Query("SELECT COALESCE(MAX(c.numero), 0) FROM ComprobantePago c WHERE c.serie = :serie AND c.tipoComprobante = :tipoComprobante")
    Integer findUltimoNumeroPorSerie(String serie, String tipoComprobante);
}
