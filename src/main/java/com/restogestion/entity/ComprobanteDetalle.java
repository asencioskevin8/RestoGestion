package com.restogestion.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Entity
@Table(name = "comprobante_detalles",
        uniqueConstraints = @UniqueConstraint(name = "uq_comprobante_detalle", columnNames = {"id_comprobante", "id_detalle"}))
public class ComprobanteDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_comprobante_detalle")
    private Long idComprobanteDetalle;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_comprobante", nullable = false)
    private ComprobantePago comprobante;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "id_detalle", nullable = false)
    private DetallePedido detalle;

    @NotNull
    @DecimalMin(value = "0.01")
    @Column(name = "cantidad", nullable = false, precision = 10, scale = 2)
    private BigDecimal cantidad;

    public Long getIdComprobanteDetalle() { return idComprobanteDetalle; }
    public void setIdComprobanteDetalle(Long idComprobanteDetalle) { this.idComprobanteDetalle = idComprobanteDetalle; }

    public ComprobantePago getComprobante() { return comprobante; }
    public void setComprobante(ComprobantePago comprobante) { this.comprobante = comprobante; }

    public DetallePedido getDetalle() { return detalle; }
    public void setDetalle(DetallePedido detalle) { this.detalle = detalle; }

    public BigDecimal getCantidad() { return cantidad; }
    public void setCantidad(BigDecimal cantidad) { this.cantidad = cantidad; }

    @Transient
    public BigDecimal getSubtotal() {
        if (detalle == null || detalle.getPrecioUnitario() == null || cantidad == null) return BigDecimal.ZERO;
        return detalle.getPrecioUnitario().multiply(cantidad);
    }
}
