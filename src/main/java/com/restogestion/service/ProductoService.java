package com.restogestion.service;

import com.restogestion.entity.Producto;
import com.restogestion.repository.ProductoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class ProductoService {

    @Autowired
    private ProductoRepository productoRepository;

    public List<Producto> listarTodos() {
        return productoRepository.findAll();
    }

    public Producto obtenerPorId(Long id) {
        return productoRepository.findById(id).orElse(null);
    }

    @Transactional
    public Producto guardar(Producto producto) {
        return productoRepository.save(producto);
    }

    @Transactional
    public void eliminar(Long id) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + id));
        producto.setDisponible(false);
        productoRepository.save(producto);
    }

    @Transactional
    public void actualizarStock(Long idProducto, Integer cantidad) {
        if (cantidad == null || cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad a descontar debe ser mayor que cero");
        }
        ajustarStock(idProducto, BigDecimal.valueOf(-cantidad));
    }

    @Transactional
    public Producto ajustarStock(Long idProducto, BigDecimal delta) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException("El ajuste de stock no puede ser cero");
        }

        Producto producto = productoRepository.findById(idProducto)
                .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + idProducto));
        BigDecimal stockActual = Optional.ofNullable(producto.getStockActual()).orElse(BigDecimal.ZERO);
        BigDecimal nuevoStock = stockActual.add(delta);
        if (nuevoStock.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El stock no puede quedar negativo");
        }

        producto.setStockActual(nuevoStock);
        producto.setDisponible(nuevoStock.compareTo(BigDecimal.ZERO) > 0);
        return productoRepository.save(producto);
    }
}
