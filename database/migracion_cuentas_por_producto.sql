-- Ejecutar una sola vez sobre una base ya creada.
-- Permite varios comprobantes para el mismo pedido y registra el detalle cobrado.
SET @indice_unico_pedido = (
    SELECT MAX(index_name)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'comprobantes_pago'
      AND column_name = 'id_pedido'
      AND non_unique = 0
      AND index_name <> 'PRIMARY'
);
SET @sql_quitar_indice = IF(
    @indice_unico_pedido IS NULL,
    'SELECT 1',
    CONCAT('ALTER TABLE comprobantes_pago DROP INDEX `', @indice_unico_pedido, '`')
);
PREPARE sentencia_migracion FROM @sql_quitar_indice;
EXECUTE sentencia_migracion;
DEALLOCATE PREPARE sentencia_migracion;

CREATE TABLE IF NOT EXISTS comprobante_detalles (
    id_comprobante_detalle INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    id_comprobante INT UNSIGNED NOT NULL,
    id_detalle INT UNSIGNED NOT NULL,
    cantidad DECIMAL(10,2) NOT NULL,
    CONSTRAINT chk_comprobante_detalles_cantidad CHECK (cantidad > 0),
    CONSTRAINT uq_comprobante_detalle UNIQUE (id_comprobante, id_detalle),
    CONSTRAINT fk_comprobante_detalles_comprobante
        FOREIGN KEY (id_comprobante) REFERENCES comprobantes_pago (id_comprobante) ON DELETE CASCADE,
    CONSTRAINT fk_comprobante_detalles_detalle
        FOREIGN KEY (id_detalle) REFERENCES detalles_pedido (id_detalle),
    INDEX idx_comprobante_detalles_detalle (id_detalle)
) ENGINE = InnoDB;
