-- Corrección de textos para la base existente.
-- Ejecutar conectado a la base de datos de Railway (o a la base local elegida).
-- No crea tablas nuevas ni elimina información.

SET NAMES utf8mb4;

UPDATE configuracion_restaurante
SET nombre_negocio = 'Mar y Limon Cevicheria',
    ruc = COALESCE(NULLIF(ruc, ''), '20601234567'),
    direccion = COALESCE(NULLIF(direccion, ''), 'Av. La Marina 1234, San Miguel, Lima'),
    telefono_redes = COALESCE(NULLIF(telefono_redes, ''), '912268166'),
    descripcion = COALESCE(NULLIF(descripcion, ''), 'Sabores marinos preparados al momento')
WHERE id_configuracion = (
    SELECT id_configuracion
    FROM (SELECT id_configuracion
          FROM configuracion_restaurante
          ORDER BY id_configuracion
          LIMIT 1) AS primera_configuracion
);

UPDATE productos
SET nombre_producto = CASE nombre_producto
    WHEN 'Ceviche clsico de pescado' THEN 'Ceviche clasico de pescado'
    WHEN 'Ceviche de pescado familiar' THEN 'Ceviche de pescado familiar'
    WHEN 'Ceviche de mariscos' THEN 'Ceviche de mariscos'
    WHEN 'Ceviche de conchas negras' THEN 'Ceviche de conchas negras'
    WHEN 'Tiradito clsico' THEN 'Tiradito clasico'
    WHEN 'Chicharrn de pescado' THEN 'Chicharron de pescado'
    WHEN 'Chicharrn de calamar' THEN 'Chicharron de calamar'
    WHEN 'Chicharrn de calamar familiar' THEN 'Chicharron de calamar familiar'
    WHEN 'Chicharrn de pescado familiar' THEN 'Chicharron de pescado familiar'
    WHEN 'Porcin de arroz blanco' THEN 'Porcion de arroz blanco'
    WHEN 'Porcin de yuca frita' THEN 'Porcion de yuca frita'
    WHEN 'Porcin de cancha' THEN 'Porcion de cancha'
    WHEN 'Do: ceviche y chicharrn' THEN 'Duo: ceviche y chicharron'
    WHEN 'Tro: ceviche, arroz y chicharrn' THEN 'Trio: ceviche, arroz y chicharron'
    ELSE nombre_producto
END;

UPDATE productos
SET descripcion = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
    descripcion,
    'limn', 'limon'),
    'Limn', 'Limon'),
    'clsico', 'clasico'),
    'Chicharrn', 'Chicharron'),
    'Porcin', 'Porcion'),
    'Presentacin', 'Presentacion'),
    'acompaado', 'acompanado')
WHERE descripcion IS NOT NULL;

UPDATE promociones
SET nombre = CASE nombre
    WHEN 'utp power' THEN 'UTP Power'
    ELSE nombre
END
WHERE nombre IS NOT NULL;

-- Conserva los pedidos históricos para las estadísticas, pero elimina la
-- etiqueta técnica que identificaba los registros usados en la demostración.
UPDATE pedidos
SET observaciones = NULL
WHERE observaciones LIKE 'Datos demo #%';

-- Verificación rápida de los datos corregidos.
SELECT nombre_negocio, ruc, direccion, telefono_redes
FROM configuracion_restaurante
ORDER BY id_configuracion
LIMIT 1;

SELECT id_producto, nombre_producto, descripcion
FROM productos
ORDER BY id_producto;
