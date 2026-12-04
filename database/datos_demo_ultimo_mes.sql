-- DATOS DEMO PARA PRESENTACIÓN
-- Inserta 200 pedidos cobrados directamente en las tablas reales del sistema.
-- No crea tablas auxiliares ni tablas ficticias.
-- Ejecutar después de restogestion.sql y carta_completa_cevicheria.sql.
-- Selecciona previamente la base: USE restogestion; o USE railway;
-- Requiere usuarios reales con username cajero, mesero1 y mesero2.
-- No crea usuarios ni almacena contraseñas o hashes.

SET NAMES utf8mb4;
START TRANSACTION;

SET @cajero = (SELECT id_usuario FROM usuarios WHERE username = 'cajero' LIMIT 1);
SET @mesero1 = (SELECT id_usuario FROM usuarios WHERE username = 'mesero1' LIMIT 1);
SET @mesero2 = (SELECT id_usuario FROM usuarios WHERE username = 'mesero2' LIMIT 1);
SET @efectivo = (SELECT id_metodo FROM metodos_pago WHERE nombre_metodo = 'EFECTIVO');
SET @tarjeta = (SELECT id_metodo FROM metodos_pago WHERE nombre_metodo = 'TARJETA');
SET @yape = (SELECT id_metodo FROM metodos_pago WHERE nombre_metodo = 'YAPE');
SET @plin = (SELECT id_metodo FROM metodos_pago WHERE nombre_metodo = 'PLIN');

UPDATE productos SET stock_actual = 100.00, disponible = TRUE;
UPDATE mesas SET estado = 'LIBRE', comensales_actuales = 0, fecha_apertura = NULL;

INSERT INTO sesiones_caja
    (id_usuario_cajero, fecha_apertura, fecha_cierre, monto_inicial, total_ventas,
     saldo_final_fisico, descuadre, estado)
VALUES
    (@cajero, DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_SUB(NOW(), INTERVAL 30 DAY) + INTERVAL 10 HOUR,
     200.00, 0.00, 0.00, 0.00, 'CERRADA');
SET @sesion_demo = LAST_INSERT_ID();

-- 200 pedidos reales en la tabla pedidos. Todos quedan entregados y cobrados.
INSERT INTO pedidos
    (id_mesa, id_usuario_mesero, origen, estado_pedido, fecha_hora, total_calculado, observaciones)
WITH RECURSIVE secuencia AS (
    SELECT 1 AS referencia
    UNION ALL
    SELECT referencia + 1 FROM secuencia WHERE referencia < 200
), catalogo AS (
    SELECT id_producto, precio_unitario,
           ROW_NUMBER() OVER (ORDER BY id_producto) AS numero_producto
    FROM productos
    WHERE disponible = TRUE
)
SELECT m.id_mesa,
       CASE WHEN MOD(s.referencia, 2) = 0 THEN @mesero2 ELSE @mesero1 END,
       'SALON', 'ENTREGADO',
       DATE_SUB(DATE_SUB(NOW(), INTERVAL MOD(s.referencia - 1, 30) DAY), INTERVAL MOD(s.referencia, 10) HOUR),
       (1 + MOD(s.referencia, 3)) * c.precio_unitario,
       CONCAT('Datos demo #', LPAD(s.referencia, 3, '0'))
FROM secuencia s
JOIN mesas m ON m.numero_mesa = CONCAT('M', LPAD(MOD(s.referencia - 1, 8) + 1, 2, '0'))
JOIN catalogo c ON c.numero_producto = MOD(s.referencia - 1, (SELECT COUNT(*) FROM productos WHERE disponible = TRUE)) + 1;

-- Un detalle real por cada pedido generado.
INSERT INTO detalles_pedido
    (id_pedido, id_producto, cantidad, precio_unitario, subtotal, estado_cocina, observaciones)
SELECT p.id_pedido,
       c.id_producto,
       1 + MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 3),
       c.precio_unitario,
       (1 + MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 3)) * c.precio_unitario,
       'ENTREGADO',
       'Detalle generado para demostración'
FROM pedidos p
JOIN (
    SELECT id_producto, precio_unitario,
           ROW_NUMBER() OVER (ORDER BY id_producto) AS numero_producto
    FROM productos
    WHERE disponible = TRUE
) c ON c.numero_producto = MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED) - 1,
                               (SELECT COUNT(*) FROM productos WHERE disponible = TRUE)) + 1
WHERE p.observaciones LIKE 'Datos demo #%';

-- Un comprobante real por cada pedido.
INSERT INTO comprobantes_pago
    (id_pedido, id_sesion, id_metodo, tipo_comprobante, serie, numero, subtotal, igv,
     importe_total, monto_recibido, vuelto_entregado, tipo_documento_cliente,
     numero_documento_cliente, nombre_cliente, direccion_cliente, fecha_emision)
SELECT p.id_pedido,
       @sesion_demo,
       CASE MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 4)
           WHEN 0 THEN @efectivo WHEN 1 THEN @tarjeta WHEN 2 THEN @yape ELSE @plin END,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 20) = 0
            THEN 'FACTURA' ELSE 'BOLETA' END,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 20) = 0
            THEN 'F001' ELSE 'B001' END,
       910000 + CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED),
       p.total_calculado, 0.00, p.total_calculado,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 4) = 0
            THEN p.total_calculado + 20.00 ELSE p.total_calculado END,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 4) = 0
            THEN 20.00 ELSE 0.00 END,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 20) = 0
            THEN 'RUC' ELSE NULL END,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 20) = 0
            THEN '20601234567' ELSE NULL END,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 20) = 0
            THEN 'Empresa Demo S.A.C.' ELSE 'Público en general' END,
       CASE WHEN MOD(CAST(SUBSTRING_INDEX(p.observaciones, '#', -1) AS UNSIGNED), 20) = 0
            THEN 'Av. La Marina 1234, Lima' ELSE NULL END,
       p.fecha_hora
FROM pedidos p
WHERE p.observaciones LIKE 'Datos demo #%';

INSERT INTO comprobante_pedidos (id_comprobante, id_pedido)
SELECT c.id_comprobante, c.id_pedido
FROM comprobantes_pago c
JOIN pedidos p ON p.id_pedido = c.id_pedido
WHERE p.observaciones LIKE 'Datos demo #%';

UPDATE sesiones_caja s
SET s.total_ventas = (SELECT COALESCE(SUM(c.importe_total), 0) FROM comprobantes_pago c WHERE c.id_sesion = @sesion_demo),
    s.saldo_final_fisico = s.monto_inicial + (SELECT COALESCE(SUM(c.importe_total), 0)
                                              FROM comprobantes_pago c
                                              JOIN metodos_pago mp ON mp.id_metodo = c.id_metodo
                                              WHERE c.id_sesion = @sesion_demo AND mp.nombre_metodo = 'EFECTIVO')
WHERE s.id_sesion = @sesion_demo;

COMMIT;

SELECT COUNT(*) AS pedidos_demo
FROM pedidos
WHERE observaciones LIKE 'Datos demo #%';

SELECT COUNT(*) AS comprobantes_demo, COALESCE(SUM(importe_total), 0) AS ventas_demo
FROM comprobantes_pago c
JOIN pedidos p ON p.id_pedido = c.id_pedido
WHERE p.observaciones LIKE 'Datos demo #%';
