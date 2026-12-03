# Scripts de base de datos

## Instalación limpia

Ejecutar los scripts en este orden sobre una base nueva:

1. `restogestion.sql`: crea la base, las tablas, restricciones, índices,
roles operativos, usuarios demo, métodos de pago, mesas, sesión demo,
promociones de ejemplo y la relación de comprobantes con varios pedidos.
2. `carta_completa_cevicheria.sql`: crea las 8 categorías oficiales y los 32
productos de la carta con stock inicial 20 y disponibilidad activa para la demo.

Desde MySQL se pueden ejecutar así:

```bash
mysql --default-character-set=utf8mb4 -uroot -p < restogestion.sql
mysql --default-character-set=utf8mb4 -uroot -p < carta_completa_cevicheria.sql
```

`restogestion.sql` reconstruye la base y elimina tablas existentes. No debe
ejecutarse sobre una base con datos reales.

Para una base existente que ya tiene datos, usar además
`migracion_cuentas_por_producto.sql`. Este script no borra información: elimina
la restricción que impedía emitir varias cuentas para un mismo pedido y crea la
relación de cantidades cobradas por comprobante.

## Reglas de ejecución

- Ejecutar primero `restogestion.sql`.
- Ejecutar después `carta_completa_cevicheria.sql`.
- Usar `--default-character-set=utf8mb4` al trabajar desde MySQL.
- Ajustar el stock real desde el módulo Inventario antes de operar.
- No ejecutar scripts de migración sobre la instalación limpia.
- Ejecutar `migracion_cuentas_por_producto.sql` una sola vez en Railway si la
  base fue creada antes de esta mejora.

La entrega universitaria utiliza una instalación limpia y no incluye
correcciones históricas, simulaciones ni scripts de datos anteriores.
