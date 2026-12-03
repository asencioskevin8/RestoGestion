-- CARTA OFICIAL DE RESTOGESTIÓN
-- Ejecutar después de restogestion.sql en una base recién creada.
-- Crea 8 categorías y 32 productos con stock inicial disponible para la demo.

SET NAMES utf8mb4;
USE restogestion;
START TRANSACTION;

-- La identidad se crea en restogestion.sql y queda lista para editarse desde el panel.

INSERT INTO categorias (nombre_categoria, orden_menu, activo) VALUES
    ('Ceviches', 1, TRUE), ('Entradas', 2, TRUE), ('Arroces', 3, TRUE),
    ('Frituras', 4, TRUE), ('Especiales', 5, TRUE), ('Combinados', 6, TRUE),
    ('Adicionales', 7, TRUE), ('Bebidas', 8, TRUE);

INSERT INTO productos
    (id_categoria, nombre_producto, descripcion, precio_unitario,
     stock_actual, stock_minimo, controla_stock, disponible)
SELECT c.id_categoria, x.nombre, x.descripcion, x.precio,
       20.00, 5.00, TRUE, TRUE
FROM (
    SELECT 'Ceviches' AS categoria, 'Ceviche clásico de pescado' AS nombre, 'Pescado marinado con limón, cebolla y ají, acompañado de guarniciones tradicionales.' AS descripcion, 28.00 AS precio
    UNION ALL SELECT 'Ceviches', 'Ceviche mixto', 'Pescado y mariscos marinados con limón, cebolla y ají.', 35.00
    UNION ALL SELECT 'Ceviches', 'Ceviche de mariscos', 'Selección de mariscos marinados con limón y guarniciones tradicionales.', 38.00
    UNION ALL SELECT 'Ceviches', 'Ceviche de conchas negras', 'Conchas negras marinadas con limón, cebolla y ají.', 40.00
    UNION ALL SELECT 'Ceviches', 'Tiradito clásico', 'Láminas de pescado bañadas en crema de ají amarillo y limón.', 30.00
    UNION ALL SELECT 'Ceviches', 'Ceviche carretillero', 'Ceviche de pescado con chicharrón y guarniciones.', 35.00
    UNION ALL SELECT 'Ceviches', 'Ceviche de pescado familiar', 'Presentación familiar de ceviche de pescado con guarniciones.', 55.00
    UNION ALL SELECT 'Entradas', 'Leche de tigre clásica', 'Leche de tigre con trozos de pescado y acompañamientos.', 15.00
    UNION ALL SELECT 'Entradas', 'Leche de tigre especial', 'Leche de tigre con pescado y mariscos.', 20.00
    UNION ALL SELECT 'Entradas', 'Causa de langostinos', 'Causa de papa amarilla con langostinos.', 22.00
    UNION ALL SELECT 'Entradas', 'Choritos a la chalaca (6 unidades)', 'Seis choritos con cebolla, tomate, choclo y limón.', 18.00
    UNION ALL SELECT 'Arroces', 'Arroz con mariscos', 'Arroz sazonado con una selección de mariscos.', 32.00
    UNION ALL SELECT 'Arroces', 'Chaufa de pescado', 'Arroz salteado al wok con pescado, huevo y cebolla china.', 27.00
    UNION ALL SELECT 'Arroces', 'Chaufa de mariscos', 'Arroz salteado al wok con mariscos, huevo y cebolla china.', 32.00
    UNION ALL SELECT 'Frituras', 'Chicharrón de pescado', 'Trozos de pescado crocante con yuca y salsa criolla.', 28.00
    UNION ALL SELECT 'Frituras', 'Chicharrón de calamar', 'Calamar crocante con guarniciones y salsa criolla.', 30.00
    UNION ALL SELECT 'Frituras', 'Jalea mixta personal', 'Porción personal de pescado y mariscos crocantes con yuca.', 35.00
    UNION ALL SELECT 'Frituras', 'Jalea mixta familiar', 'Presentación familiar de pescado y mariscos crocantes con yuca.', 65.00
    UNION ALL SELECT 'Frituras', 'Chicharrón de calamar familiar', 'Porción familiar de calamar crocante con yuca.', 55.00
    UNION ALL SELECT 'Especiales', 'Pescado a lo macho', 'Filete de pescado con salsa de mariscos.', 38.00
    UNION ALL SELECT 'Especiales', 'Sudado de pescado', 'Pescado cocido en su jugo con tomate, cebolla y especias.', 32.00
    UNION ALL SELECT 'Combinados', 'Dúo: ceviche y chicharrón', 'Una presentación combinada de ceviche y chicharrón.', 35.00
    UNION ALL SELECT 'Combinados', 'Trío: ceviche, arroz y chicharrón', 'Una presentación combinada de ceviche, arroz y chicharrón.', 42.00
    UNION ALL SELECT 'Adicionales', 'Porción de arroz blanco', 'Porción adicional de arroz blanco.', 5.00
    UNION ALL SELECT 'Adicionales', 'Porción de yuca frita', 'Porción adicional de yuca frita.', 7.00
    UNION ALL SELECT 'Adicionales', 'Porción de cancha', 'Porción adicional de cancha tostada.', 4.00
    UNION ALL SELECT 'Bebidas', 'Chicha morada (vaso)', 'Chicha morada en presentación de vaso.', 5.00
    UNION ALL SELECT 'Bebidas', 'Chicha morada (jarra de 1 litro)', 'Jarra de un litro de chicha morada.', 14.00
    UNION ALL SELECT 'Bebidas', 'Limonada (jarra de 1 litro)', 'Jarra de un litro de limonada.', 12.00
    UNION ALL SELECT 'Bebidas', 'Gaseosa personal', 'Gaseosa en presentación personal.', 5.00
    UNION ALL SELECT 'Bebidas', 'Agua mineral', 'Agua mineral en presentación individual.', 4.00
    UNION ALL SELECT 'Bebidas', 'Inca Kola personal', 'Gaseosa personal bien fría.', 5.00
) x
JOIN categorias c ON c.nombre_categoria = x.categoria;

-- Asociaciones de las dos promociones iniciales para probar su gestión desde el panel.
INSERT INTO promocion_productos (id_promocion, id_producto)
SELECT pr.id_promocion, p.id_producto
FROM promociones pr
JOIN productos p ON p.nombre_producto IN ('Ceviche clásico de pescado', 'Chicharrón de pescado')
WHERE pr.nombre = 'Combo cevichero';

INSERT INTO promocion_productos (id_promocion, id_producto)
SELECT pr.id_promocion, p.id_producto
FROM promociones pr
JOIN productos p ON p.nombre_producto = 'Jalea mixta familiar'
WHERE pr.nombre = 'Jalea familiar especial';

COMMIT;

-- Verificación: deben aparecer 8 filas y 32 productos en total.
SELECT c.nombre_categoria, COUNT(p.id_producto) AS productos
FROM categorias c
LEFT JOIN productos p ON p.id_categoria = c.id_categoria
WHERE c.activo = TRUE
GROUP BY c.id_categoria, c.nombre_categoria, c.orden_menu
ORDER BY c.orden_menu;

SELECT COUNT(*) AS total_productos FROM productos;
