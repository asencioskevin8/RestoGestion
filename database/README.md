# Scripts de base de datos

## Instalación limpia

Ejecutar los scripts en este orden sobre una base nueva:

1. `restogestion.sql`: crea la base, las 10 tablas, restricciones, índices,
roles, usuarios, métodos de pago, mesas, sesión demo y la vista `vista_carta`.
2. `carta_completa_cevicheria.sql`: crea las 8 categorías oficiales y los 27
productos de la carta con stock inicial cero.

Desde MySQL se pueden ejecutar así:

```bash
mysql --default-character-set=utf8mb4 -uroot -p < restogestion.sql
mysql --default-character-set=utf8mb4 -uroot -p < carta_completa_cevicheria.sql
```

`restogestion.sql` reconstruye la base y elimina tablas existentes. No debe
ejecutarse sobre una base con datos reales.

Estos dos archivos son los únicos scripts SQL incluidos en la entrega final.

## Reglas de ejecución

- Ejecutar primero `restogestion.sql`.
- Ejecutar después `carta_completa_cevicheria.sql`.
- Usar `--default-character-set=utf8mb4` al trabajar desde MySQL.
- Registrar el stock real desde el módulo Inventario.
- No ejecutar scripts de migración sobre la instalación limpia.

La entrega universitaria utiliza una instalación limpia y no incluye
correcciones históricas, simulaciones ni scripts de datos anteriores.
