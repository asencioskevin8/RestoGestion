package com.restogestion.controller;

import com.restogestion.entity.Usuario;
import com.restogestion.repository.RolRepository;
import com.restogestion.repository.UsuarioRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class UsuarioApiController {
    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UsuarioApiController(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    public UsuarioApiController(UsuarioRepository usuarios, RolRepository roles) {
        this(usuarios, roles, null);
    }

    // La respuesta omite deliberadamente contraseñas y hashes.
    public record UsuarioVista(Long id, String nombre, String username, String rol, String estado) {}
    public record RolVista(Long id, String nombre, String descripcion, List<String> permisos) {}

    @GetMapping("/usuarios")
    @Transactional(readOnly = true)
    public List<UsuarioVista> activos() {
        return usuarios.findAll().stream()
                .sorted(Comparator.comparing(Usuario::getNombreCompleto, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new UsuarioVista(u.getIdUsuario(), u.getNombreCompleto(), u.getUsername(),
                        u.getRol() == null ? "Sin rol" : u.getRol().getNombre(), u.getEstado()))
                .toList();
    }

    public record UsuarioEdicion(String nombre, String username, String password, Long rolId, String estado) {}

    @PostMapping("/usuarios")
    public UsuarioVista crear(@RequestBody UsuarioEdicion datos) {
        if (datos.nombre() == null || datos.nombre().isBlank() || datos.username() == null || datos.username().isBlank()
                || datos.password() == null || datos.password().isBlank() || datos.rolId() == null) {
            throw new IllegalArgumentException("Nombre, usuario, contraseña y rol son obligatorios.");
        }
        if (usuarios.findByUsername(datos.username().trim()).isPresent()) {
            throw new IllegalArgumentException("El nombre de usuario ya existe.");
        }
        Usuario usuario = new Usuario();
        usuario.setNombreCompleto(datos.nombre().trim());
        usuario.setUsername(datos.username().trim());
        usuario.setPasswordHash(passwordEncoder.encode(datos.password()));
        usuario.setRol(roles.findById(datos.rolId()).orElseThrow(() -> new IllegalArgumentException("Rol no válido.")));
        usuario.setEstado("INACTIVO".equalsIgnoreCase(datos.estado()) ? "INACTIVO" : "ACTIVO");
        Usuario saved = usuarios.save(usuario);
        return new UsuarioVista(saved.getIdUsuario(), saved.getNombreCompleto(), saved.getUsername(), saved.getRol().getNombre(), saved.getEstado());
    }

    @PutMapping("/usuarios/{id}")
    public UsuarioVista actualizar(@PathVariable Long id, @RequestBody UsuarioEdicion datos) {
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado."));
        if (datos.nombre() == null || datos.nombre().isBlank() || datos.username() == null || datos.username().isBlank()) {
            throw new IllegalArgumentException("Nombre y usuario son obligatorios.");
        }
        usuarios.findByUsername(datos.username().trim()).ifPresent(otro -> {
            if (!otro.getIdUsuario().equals(id)) throw new IllegalArgumentException("El nombre de usuario ya existe.");
        });
        usuario.setNombreCompleto(datos.nombre().trim());
        usuario.setUsername(datos.username().trim());
        if (datos.rolId() != null) usuario.setRol(roles.findById(datos.rolId()).orElseThrow(() -> new IllegalArgumentException("Rol no válido.")));
        if (datos.estado() != null) usuario.setEstado("ACTIVO".equalsIgnoreCase(datos.estado()) ? "ACTIVO" : "INACTIVO");
        if (datos.password() != null && !datos.password().isBlank()) usuario.setPasswordHash(passwordEncoder.encode(datos.password()));
        Usuario saved = usuarios.save(usuario);
        return new UsuarioVista(saved.getIdUsuario(), saved.getNombreCompleto(), saved.getUsername(), saved.getRol().getNombre(), saved.getEstado());
    }

    @GetMapping("/roles")
    @Transactional(readOnly = true)
    public List<RolVista> rolesActivos() {
        return roles.findAll().stream()
                .filter(r -> Boolean.TRUE.equals(r.getActivo()))
                .map(r -> new RolVista(r.getIdRol(), r.getNombre(), r.getDescripcion(), permisosPara(r.getNombre())))
                .sorted(Comparator.comparing(RolVista::nombre))
                .toList();
    }

    private List<String> permisosPara(String nombre) {
        return switch (nombre == null ? "" : nombre.toUpperCase()) {
            case "ADMINISTRADOR" -> List.of("Dashboard", "Mesas y pedidos", "Cocina", "Caja y cobros", "Inventario", "Usuarios y roles", "Reportes");
            case "CAJERO" -> List.of("Mesas y pedidos", "Caja y cobros");
            case "MESERO" -> List.of("Mesas y pedidos");
            case "COCINERO" -> List.of("Cocina");
            default -> List.of();
        };
    }
}
