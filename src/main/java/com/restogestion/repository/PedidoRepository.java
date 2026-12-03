package com.restogestion.repository;

import com.restogestion.entity.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    List<Pedido> findByEstadoPedido(String estadoPedido);
    List<Pedido> findByEstadoPedidoIn(List<String> estadosPedido);
    List<Pedido> findByFechaHoraBetweenOrderByFechaHoraDesc(LocalDateTime inicio, LocalDateTime fin);
    List<Pedido> findByEstadoPedidoAndFechaHoraBetweenOrderByFechaHoraDesc(String estadoPedido, LocalDateTime inicio, LocalDateTime fin);
    List<Pedido> findByUsuarioMeseroUsernameAndFechaHoraBetweenOrderByFechaHoraDesc(String username, LocalDateTime inicio, LocalDateTime fin);
    List<Pedido> findByUsuarioMeseroUsernameAndEstadoPedidoAndFechaHoraBetweenOrderByFechaHoraDesc(String username, String estadoPedido, LocalDateTime inicio, LocalDateTime fin);
    List<Pedido> findByMesaIdMesaAndEstadoPedidoNot(Long idMesa, String estadoCancelado);
    Optional<Pedido> findFirstByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraDesc(Long idMesa, List<String> estados);
    List<Pedido> findByMesaIdMesaAndEstadoPedidoInOrderByFechaHoraAsc(Long idMesa, List<String> estados);

    @Query("SELECT p FROM Pedido p WHERE p.estadoPedido IN :estados "
            + "AND NOT EXISTS (SELECT c.idComprobante FROM ComprobantePago c WHERE c.pedido = p OR p MEMBER OF c.pedidosIncluidos)")
    List<Pedido> findPendientesDeCobro(@Param("estados") List<String> estados);
}
