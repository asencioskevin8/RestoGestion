package com.restogestion.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import com.restogestion.util.TextoNormalizador;

@Entity
@Table(name = "configuracion_restaurante")
public class ConfiguracionRestaurante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_configuracion")
    private Long idConfiguracion;

    @NotBlank
    @Column(name = "nombre_negocio", nullable = false, length = 120)
    private String nombreNegocio;

    @Column(name = "ruc", length = 11)
    private String ruc;

    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @Column(name = "direccion", length = 180)
    private String direccion;

    @Column(name = "telefono_redes", length = 180)
    private String telefonoRedes;

    @Column(name = "color_principal", length = 20)
    private String colorPrincipal;

    @Column(name = "color_secundario", length = 20)
    private String colorSecundario;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    public ConfiguracionRestaurante() {}

    @PrePersist
    @PreUpdate
    public void normalizarTexto() {
        this.nombreNegocio = TextoNormalizador.corregir(this.nombreNegocio);
        this.descripcion = TextoNormalizador.corregir(this.descripcion);
        this.direccion = TextoNormalizador.corregir(this.direccion);
    }

    public Long getIdConfiguracion() { return idConfiguracion; }
    public String getNombreNegocio() { return TextoNormalizador.corregir(nombreNegocio); }
    public void setNombreNegocio(String nombreNegocio) { this.nombreNegocio = TextoNormalizador.corregir(nombreNegocio); }
    public String getRuc() { return ruc; }
    public void setRuc(String ruc) { this.ruc = ruc; }
    public String getDescripcion() { return TextoNormalizador.corregir(descripcion); }
    public void setDescripcion(String descripcion) { this.descripcion = TextoNormalizador.corregir(descripcion); }
    public String getDireccion() { return TextoNormalizador.corregir(direccion); }
    public void setDireccion(String direccion) { this.direccion = TextoNormalizador.corregir(direccion); }
    public String getTelefonoRedes() { return telefonoRedes; }
    public void setTelefonoRedes(String telefonoRedes) { this.telefonoRedes = telefonoRedes; }
    public String getColorPrincipal() { return colorPrincipal; }
    public void setColorPrincipal(String colorPrincipal) { this.colorPrincipal = colorPrincipal; }
    public String getColorSecundario() { return colorSecundario; }
    public void setColorSecundario(String colorSecundario) { this.colorSecundario = colorSecundario; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
}
