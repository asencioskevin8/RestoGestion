# Scripts de base de datos

## Flujo recomendado

### Instalación limpia

Ejecutar una sola vez `restogestion.sql`. Este script crea la base, las 10
tablas, índices, restricciones, datos demo y la vista `vista_carta`. Es un
script de reconstrucción: elimina las tablas existentes antes de crearlas, por
lo que no debe ejecutarse sobre una base con datos reales.

### Catálogo de cevichería en una base existente

Ejecutar únicamente `carta_completa_cevicheria.sql`. La carga es idempotente
por nombre normalizado, no elimina datos y conserva stock, disponibilidad y
precios de productos existentes. Las nuevas presentaciones se crean con stock
cero y no disponibles hasta confirmar el inventario.

### Corrección de codificación

`corregir_textos_cevicheria.sql` es una migración puntual para bases antiguas
que contienen textos como `CevicherÃ­a`. Ejecutarla solo si esos valores aún
existen.

## Script retirado

`seed_cevicheria.sql` se conserva por compatibilidad con referencias antiguas,
pero ya no debe ejecutarse: cargaba un catálogo diferente al de la carta
vigente y podía producir nombres, precios y stock distintos según el orden.

## Reglas para futuras cargas

- No usar `DROP TABLE` en scripts de datos o migraciones.
- No asumir IDs fijos de categorías, roles, usuarios o productos.
- Usar `INSERT ... SELECT ... WHERE NOT EXISTS` o claves únicas para cargas repetibles.
- Mantener nombres y precios del catálogo en un solo script fuente.
- Toda modificación estructural debe ser una migración versionada y revisada con las entidades JPA.

## Estado de migraciones

Actualmente el proyecto usa scripts SQL controlados manualmente y `ddl-auto=update`
para facilitar la demostración universitaria. No se deben agregar cambios
estructurales directamente a `restogestion.sql` sin actualizar también las
entidades JPA y documentar la modificación. Para un entorno real, el siguiente
paso recomendado es incorporar Flyway con archivos `V__descripcion.sql`,
manteniendo `restogestion.sql` únicamente para instalaciones limpias.
