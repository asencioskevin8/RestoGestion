-- Carta acordada de RestoGestión: 27 productos en 8 categorías.
-- Ejecutar con la base de datos de la aplicación seleccionada.
-- En Railway: USE railway;
-- No modifica mesas, usuarios, pedidos ni productos existentes.
-- Los precios son referenciales. Cada presentación controla su propio stock
-- de platos/porciones o bebidas. No se descuentan ingredientes.
-- Stock inicial 0: registrar disponibilidad real desde Inventario.
-- Repetir el script no duplica productos por nombre (ignora mayúsculas).
-- Conserva precios, categorías y cantidades de productos ya registrados.

SET NAMES utf8mb4;
-- Hibernate/MySQL 8 puede crear tablas con utf8mb4_0900_ai_ci.
-- Las comparaciones usan una collation explícita común para admitir también
-- tablas creadas con utf8mb4_unicode_ci, sin alterar su estructura.

DROP TEMPORARY TABLE IF EXISTS carta_cevicheria_carga;
CREATE TEMPORARY TABLE carta_cevicheria_carga (
    categoria VARCHAR(60) NOT NULL,
    orden_menu INT NOT NULL,
    nombre VARCHAR(120) NOT NULL,
    nombre_anterior VARCHAR(120),
    descripcion VARCHAR(255) NOT NULL,
    precio DECIMAL(10,2) NOT NULL
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

INSERT INTO carta_cevicheria_carga
    (categoria, orden_menu, nombre, nombre_anterior, descripcion, precio)
VALUES
('Ceviches', 1, 'Ceviche clásico de pescado', 'Ceviche Clásico',
 'Pescado marinado con limón, cebolla y ají, acompañado de guarniciones tradicionales.', 28.00),
('Ceviches', 1, 'Ceviche mixto', NULL,
 'Pescado y mariscos marinados con limón, cebolla y ají.', 35.00),
('Ceviches', 1, 'Ceviche de mariscos', NULL,
 'Selección de mariscos marinados con limón y guarniciones tradicionales.', 38.00),
('Ceviches', 1, 'Ceviche de conchas negras', NULL,
 'Conchas negras marinadas con limón, cebolla y ají.', 40.00),
('Entradas', 2, 'Leche de tigre clásica', 'Leche de Tigre',
 'Leche de tigre con trozos de pescado y acompañamientos.', 15.00),
('Entradas', 2, 'Leche de tigre especial', NULL,
 'Leche de tigre con pescado y mariscos.', 20.00),
('Entradas', 2, 'Causa de langostinos', NULL,
 'Causa de papa amarilla con langostinos.', 22.00),
('Entradas', 2, 'Choritos a la chalaca (6 unidades)', NULL,
 'Seis choritos con cebolla, tomate, choclo y limón.', 18.00),
('Arroces', 3, 'Arroz con mariscos', NULL,
 'Arroz sazonado con una selección de mariscos.', 32.00),
('Arroces', 3, 'Chaufa de pescado', NULL,
 'Arroz salteado al wok con pescado, huevo y cebolla china.', 27.00),
('Arroces', 3, 'Chaufa de mariscos', NULL,
 'Arroz salteado al wok con mariscos, huevo y cebolla china.', 32.00),
('Frituras', 4, 'Chicharrón de pescado', NULL,
 'Trozos de pescado crocante con yuca y salsa criolla.', 28.00),
('Frituras', 4, 'Chicharrón de calamar', NULL,
 'Calamar crocante con guarniciones y salsa criolla.', 30.00),
('Frituras', 4, 'Jalea mixta personal', NULL,
 'Porción personal de pescado y mariscos crocantes con yuca.', 35.00),
('Frituras', 4, 'Jalea mixta familiar', NULL,
 'Presentación familiar de pescado y mariscos crocantes con yuca.', 65.00),
('Especiales', 5, 'Pescado a lo macho', NULL,
 'Filete de pescado con salsa de mariscos.', 38.00),
('Especiales', 5, 'Sudado de pescado', NULL,
 'Pescado cocido en su jugo con tomate, cebolla y especias.', 32.00),
('Combinados', 6, 'Dúo: ceviche y chicharrón', NULL,
 'Una presentación combinada de ceviche y chicharrón.', 35.00),
('Combinados', 6, 'Trío: ceviche, arroz y chicharrón', NULL,
 'Una presentación combinada de ceviche, arroz y chicharrón.', 42.00),
('Adicionales', 7, 'Porción de arroz blanco', NULL,
 'Porción adicional de arroz blanco.', 5.00),
('Adicionales', 7, 'Porción de yuca frita', NULL,
 'Porción adicional de yuca frita.', 7.00),
('Adicionales', 7, 'Porción de cancha', NULL,
 'Porción adicional de cancha tostada.', 4.00),
('Bebidas', 8, 'Chicha morada (vaso)', NULL,
 'Chicha morada en presentación de vaso.', 5.00),
('Bebidas', 8, 'Chicha morada (jarra de 1 litro)', NULL,
 'Jarra de un litro de chicha morada.', 14.00),
('Bebidas', 8, 'Limonada (jarra de 1 litro)', NULL,
 'Jarra de un litro de limonada.', 12.00),
('Bebidas', 8, 'Gaseosa personal', NULL,
 'Gaseosa en presentación personal.', 5.00),
('Bebidas', 8, 'Agua mineral', NULL,
 'Agua mineral en presentación individual.', 4.00);

START TRANSACTION;

INSERT INTO categorias (nombre_categoria, orden_menu, activo)
SELECT DISTINCT x.categoria, x.orden_menu, b'1'
FROM carta_cevicheria_carga x
WHERE NOT EXISTS (
    SELECT 1 FROM categorias c
    WHERE LOWER(TRIM(c.nombre_categoria)) COLLATE utf8mb4_unicode_ci
        = LOWER(x.categoria) COLLATE utf8mb4_unicode_ci
);

INSERT INTO productos
    (id_categoria, nombre_producto, descripcion, precio_unitario,
     stock_actual, stock_minimo, controla_stock, disponible,
     creado_en, actualizado_en)
SELECT c.id_categoria, x.nombre, x.descripcion, x.precio,
       0.00, 5.00, b'1', b'0', NOW(), NOW()
FROM carta_cevicheria_carga x
JOIN categorias c ON LOWER(TRIM(c.nombre_categoria)) COLLATE utf8mb4_unicode_ci
    = LOWER(x.categoria) COLLATE utf8mb4_unicode_ci
WHERE NOT EXISTS (
    SELECT 1 FROM productos p
    WHERE LOWER(TRIM(p.nombre_producto)) COLLATE utf8mb4_unicode_ci
        = LOWER(x.nombre) COLLATE utf8mb4_unicode_ci
       OR (x.nombre_anterior IS NOT NULL
           AND LOWER(TRIM(p.nombre_producto)) COLLATE utf8mb4_unicode_ci
               = LOWER(x.nombre_anterior) COLLATE utf8mb4_unicode_ci)
);

COMMIT;

-- Verificación: devuelve los 27 platos/presentaciones de la carta,
-- incluyendo equivalencias de nombres del script antiguo.
SELECT c.nombre_categoria AS categoria, p.nombre_producto,
       p.precio_unitario, p.stock_actual, p.disponible
FROM carta_cevicheria_carga x
JOIN productos p ON LOWER(TRIM(p.nombre_producto)) COLLATE utf8mb4_unicode_ci
    = LOWER(x.nombre) COLLATE utf8mb4_unicode_ci
    OR (x.nombre_anterior IS NOT NULL
        AND LOWER(TRIM(p.nombre_producto)) COLLATE utf8mb4_unicode_ci
            = LOWER(x.nombre_anterior) COLLATE utf8mb4_unicode_ci)
JOIN categorias c ON c.id_categoria = p.id_categoria
ORDER BY x.orden_menu, x.nombre;

DROP TEMPORARY TABLE carta_cevicheria_carga;
