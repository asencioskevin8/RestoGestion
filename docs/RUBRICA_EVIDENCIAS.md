# Evidencias para la presentación de RestoGestión

Este documento organiza qué debe demostrarse y dónde se encuentra cada evidencia.

## 1. Problema y objetivo

- Problema: pedidos, cocina, mesas, caja e inventario se registran de forma dispersa.
- Objetivo: centralizar el flujo del restaurante y reducir errores de disponibilidad,
  cobro y seguimiento de comandas.
- Usuarios: administrador, mesero, cocinero y cajero. Los comensales consultan
  la carta pública mediante un enlace/QR, sin crear una cuenta.

## 2. Evidencia funcional

1. Iniciar sesión con un usuario y mostrar el acceso según su rol.
2. Mostrar mesas disponibles y ocupadas.
3. Registrar un pedido seleccionando una categoría real de la carta.
4. Verificar que el pedido aparezca en cocina.
5. Avanzar el pedido por los estados pendiente, preparación, listo y entregado.
6. Mostrar la disminución de stock y el bloqueo cuando el plato se agota.
7. Registrar el cobro, emitir comprobante y liberar la mesa para limpieza.
8. Cerrar caja mostrando saldo esperado y descuadre.
9. Consultar reportes por fechas, método de pago, categoría y productos vendidos.

## 3. Evidencia técnica

- Spring Boot, MVC, REST, Thymeleaf, JPA y MySQL.
- Entidades, repositorios y servicios separados por responsabilidad.
- Validaciones de negocio en servicios transaccionales.
- Autenticación de sesión para vistas y JWT para la API.
- Scripts de base de datos organizados en `database/README.md`.
- Pruebas automatizadas en `src/test/java` para pedidos, inventario y caja.

## 4. Decisión de alcance del inventario

El inventario controla platos terminados que pueden producirse durante el día.
No modela ingredientes ni recetas porque ese alcance se dejó fuera para mantener
la solución práctica y demostrable en el proyecto universitario.

## 5. Limitaciones declaradas

- El número de comprobante está protegido dentro de la instancia de la aplicación
  y por la restricción única de MySQL; un entorno multiinstancia requiere una
  secuencia o tabla de numeración transaccional.
- `restogestion.sql` es un script de instalación limpia y no debe ejecutarse sobre
  datos existentes.
- El dashboard avanzado se deja para una etapa posterior; primero se valida el
  flujo operativo principal.
