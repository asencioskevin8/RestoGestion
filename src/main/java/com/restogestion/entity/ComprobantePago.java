package com.restogestion.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "comprobantes_pago")
public class ComprobantePago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_comprobante")
    private Long idComprobante;

    @NotNull
    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_pedido", nullable = false)
    private Pedido pedido;

    /** Todos los pedidos incluidos en la cuenta. El campo pedido conserva compatibilidad histórica. */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "comprobante_pedidos",
            joinColumns = @JoinColumn(name = "id_comprobante"),
            inverseJoinColumns = @JoinColumn(name = "id_pedido"))
    private Set<Pedido> pedidosIncluidos = new LinkedHashSet<>();

    @OneToMany(mappedBy = "comprobante", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ComprobanteDetalle> detallesFacturados = new ArrayList<>();

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_sesion", nullable = false)
    private SesionCaja sesionCaja;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_metodo", nullable = false)
    private MetodoPago metodoPago;

    @NotBlank
    @Column(name = "tipo_comprobante", nullable = false, length = 20)
    private String tipoComprobante = "BOLETA";

    @Column(name = "serie", nullable = false, length = 10)
    private String serie = "B001";

    @NotNull
    @Column(name = "numero", nullable = false)
    private Integer numero;

    @NotNull
    @DecimalMin("0.0")
    @Column(name = "subtotal", nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;

    @NotNull
    @DecimalMin("0.0")
    @Column(name = "igv", nullable = false, precision = 10, scale = 2)
    private BigDecimal igv;

    @NotNull
    @DecimalMin("0.0")
    @Column(name = "importe_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal importeTotal;

    @NotNull
    @DecimalMin("0.0")
    @Column(name = "monto_recibido", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoRecibido;

    @Column(name = "vuelto_entregado", nullable = false, precision = 10, scale = 2)
    private BigDecimal vueltoEntregado = BigDecimal.ZERO;

    @Column(name = "tipo_documento_cliente", length = 10)
    private String tipoDocumentoCliente;

    @Column(name = "numero_documento_cliente", length = 20)
    private String numeroDocumentoCliente;

    @Column(name = "nombre_cliente", length = 150)
    private String nombreCliente;

    @Column(name = "direccion_cliente", length = 255)
    private String direccionCliente;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime fechaEmision;

    @PrePersist
    public void prePersist() {
        this.fechaEmision = LocalDateTime.now();
    }

    public ComprobantePago() {}

    public Long getIdComprobante() { return idComprobante; }
    public void setIdComprobante(Long idComprobante) { this.idComprobante = idComprobante; }

    public Pedido getPedido() { return pedido; }
    public void setPedido(Pedido pedido) { this.pedido = pedido; }

    public Set<Pedido> getPedidosIncluidos() { return pedidosIncluidos; }
    public void setPedidosIncluidos(Set<Pedido> pedidosIncluidos) {
        this.pedidosIncluidos = pedidosIncluidos == null ? new LinkedHashSet<>() : pedidosIncluidos;
    }

    public List<ComprobanteDetalle> getDetallesFacturados() { return detallesFacturados; }
    public void setDetallesFacturados(List<ComprobanteDetalle> detallesFacturados) {
        this.detallesFacturados = detallesFacturados == null ? new ArrayList<>() : detallesFacturados;
    }

    public void addDetalleFacturado(ComprobanteDetalle detalle) {
        detallesFacturados.add(detalle);
        detalle.setComprobante(this);
    }

    /** Devuelve la relación nueva o, para comprobantes antiguos, el pedido histórico único. */
    @Transient
    public Set<Pedido> getPedidosParaConsulta() {
        if (pedidosIncluidos != null && !pedidosIncluidos.isEmpty()) return pedidosIncluidos;
        return pedido == null ? Set.of() : Set.of(pedido);
    }

    public SesionCaja getSesionCaja() { return sesionCaja; }
    public void setSesionCaja(SesionCaja sesionCaja) { this.sesionCaja = sesionCaja; }

    public MetodoPago getMetodoPago() { return metodoPago; }
    public void setMetodoPago(MetodoPago metodoPago) { this.metodoPago = metodoPago; }

    public String getTipoComprobante() { return tipoComprobante; }
    public void setTipoComprobante(String tipoComprobante) { this.tipoComprobante = tipoComprobante; }

    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }

    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }

    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }

    public BigDecimal getIgv() { return igv; }
    public void setIgv(BigDecimal igv) { this.igv = igv; }

    public BigDecimal getImporteTotal() { return importeTotal; }
    public void setImporteTotal(BigDecimal importeTotal) { this.importeTotal = importeTotal; }

    public BigDecimal getMontoRecibido() { return montoRecibido; }
    public void setMontoRecibido(BigDecimal montoRecibido) { this.montoRecibido = montoRecibido; }

    public BigDecimal getVueltoEntregado() { return vueltoEntregado; }
    public void setVueltoEntregado(BigDecimal vueltoEntregado) { this.vueltoEntregado = vueltoEntregado; }

    public String getTipoDocumentoCliente() { return tipoDocumentoCliente; }
    public void setTipoDocumentoCliente(String tipoDocumentoCliente) { this.tipoDocumentoCliente = tipoDocumentoCliente; }

    public String getNumeroDocumentoCliente() { return numeroDocumentoCliente; }
    public void setNumeroDocumentoCliente(String numeroDocumentoCliente) { this.numeroDocumentoCliente = numeroDocumentoCliente; }

    public String getNombreCliente() { return nombreCliente; }
    public void setNombreCliente(String nombreCliente) { this.nombreCliente = nombreCliente; }

    public String getDireccionCliente() { return direccionCliente; }
    public void setDireccionCliente(String direccionCliente) { this.direccionCliente = direccionCliente; }

    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDateTime fechaEmision) { this.fechaEmision = fechaEmision; }
}
