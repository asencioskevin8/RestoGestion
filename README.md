# RestoGestión Web - Sistema Integral de Gestión para Restaurantes

Sistema web para la gestión integral de restaurantes.

---

## 🛠️ Stack Tecnológico
* **Lenguaje:** Java 21 LTS
* **Framework Back-end:** Spring Boot 3.5.6 (Spring Web, Spring Data JPA, Hibernate, Bean Validation)
* **Base de Datos:** MySQL 8.x (InnoDB, utf8mb4)
* **Front-end:** HTML5, CSS3 modular, Bootstrap Icons 1.11.3
* **Gestor de dependencias:** Maven

---

## 👥 Reparto Modular del Equipo 

| Integrante | 
| :--- | 
| **Kevin Asencios** | 
| **Andriv Lavado** | 
| **Edilson Magallanes** |
| **Piero Paucar** | 
| **Jean Carlos Rojas** | 
| **Brayan Uriarte** | 

---

## 🚀 Puesta en Marcha Rápida

### 1. Base de Datos MySQL
1. Abre MySQL Workbench o phpMyAdmin.
2. Abre y ejecuta el archivo:
   `database/restogestion.sql`
   *(Crea la base de datos `restogestion` con el esquema completo y datos demo).*


### Scripts de base de datos

El detalle del orden de ejecución y de las reglas para evitar conflictos está
en `database/README.md`.

Para una base nueva ejecuta `database/restogestion.sql` una sola vez. Es un
script de reconstrucción y elimina las tablas existentes; no lo ejecutes sobre
una base con datos reales.

### Carta completa de la cevichería (base existente)

El archivo `database/carta_completa_cevicheria.sql` añade 32 productos en
8 categorías: Ceviches, Entradas, Arroces, Frituras, Especiales, Combinados,
Adicionales y Bebidas. Incluye nombres, descripciones y precios de la carta
acordada, sin imágenes ni cambios en las pantallas.

Selecciona primero la base de datos de la aplicación (`railway` en el
despliegue actual) y ejecuta el contenido del archivo en el cliente MySQL:

```sql
USE railway;
-- Pegar aquí el contenido de database/carta_completa_cevicheria.sql.
```

Si usas MySQL desde una computadora con el repositorio, también puedes ejecutar
`SOURCE C:/MarcosWeb/RestoGestion/database/carta_completa_cevicheria.sql;`
después de seleccionar la base. Esa ruta local no existe en la consola de Railway.

El script de carta está pensado para ejecutarse después de una instalación limpia.
En una base existente, ejecútalo solo si antes verificaste que el catálogo no
contiene esos nombres, para evitar duplicados. Los productos se cargan con stock
20, stock mínimo 5 y disponibilidad activa para permitir la validación del flujo.
Las presentaciones
personal, familiar, dúo y trío tienen stock propio por producto; este archivo
no configura descuentos compartidos entre combinados y platos individuales.

El script termina mostrando el catálogo cargado para verificarlo. Subirlo a
GitHub no lo ejecuta automáticamente en la base de datos. Para una base existente,
utiliza este archivo; `restogestion.sql` es para inicialización y borra tablas.
La carta se carga con `database/carta_completa_cevicheria.sql` después de crear el esquema.

### 2. Configuración mediante variables de entorno
La aplicación no incluye contraseñas ni secretos JWT por defecto. Configura las variables
antes de iniciar Spring Boot. Puedes tomar `.env.example` como referencia:

```powershell
$env:MYSQLHOST = "localhost"
$env:MYSQLPORT = "3306"
$env:MYSQLDATABASE = "restogestion"
$env:MYSQLUSER = "resto_app"
$env:MYSQLPASSWORD = "tu-contraseña-local"
$env:JWT_SECRET = "tu-clave-base64-de-al-menos-256-bits"
$env:JWT_EXPIRATION_MS = "3600000"
```

En Railway, configura estas mismas variables en **Variables**. `JWT_SECRET` debe ser
una clave Base64 de al menos 256 bits; no la subas al repositorio ni la compartas.

### 3. Ejecutar la Aplicación
* **Desde VS Code:** Presiona `F5` o haz clic en *"Run"* sobre `RestoGestionApplication.java`.
* **Desde terminal:**
  ```bash
  mvn clean compile
  mvn spring-boot:run
  ```
* Abre tu navegador en: **`http://localhost:8080`**

### 4. Acceso al sistema
La aplicación solicita autenticación y restringe las vistas según el rol. Para la demostración se incluyen cuentas ficticias con la contraseña `1234`; no deben reutilizarse en producción:

| Usuario | Rol | Acceso inicial |
| :--- | :--- | :--- |
| `admin` | Administrador | Todas las vistas |
| `cajero` | Cajero | Caja |
| `cocinero` | Cocinero | Cocina |
| `mesero1`, `mesero2` | Mesero | Mesas y pedidos |

Las contraseñas se almacenan como hashes BCrypt. En un despliegue real, reemplaza estas cuentas y contraseñas desde **Usuarios y roles**.

El administrador puede registrar y editar productos desde **Menú**. Los productos se guardan mediante JPA en la tabla `productos` de MySQL.

### 5. Autenticación JWT para la API

La API REST también permite autenticación mediante JWT. Primero solicita un token:

```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "1234"
}
```

La respuesta contiene un token Bearer. Utilízalo en las siguientes solicitudes:

```http
Authorization: Bearer <token>
```

El token incluye el usuario, sus roles y una vigencia de una hora. El login web con Thymeleaf mantiene la autenticación por sesión para no afectar las vistas existentes.

---

## 📁 Estructura del Código
```
RestoGestion/
├── database/
│   └── restogestion.sql        # Script MySQL de esquema + datos demo
├── src/main/java/com/restogestion/
│   ├── controller/             # Controladores MVC y REST API
│   ├── entity/                 # 10 Entidades JPA mapeadas
│   ├── repository/             # 10 Repositorios Spring Data JPA
│   ├── service/                # Lógica de negocio transaccional (@Service)
│   └── RestoGestionApplication.java
└── src/main/resources/
    ├── static/css/             # Estilos limpios y consistentes
    ├── templates/              # Vistas Thymeleaf
    └── application.properties  # Conexión MySQL y puertos
```
