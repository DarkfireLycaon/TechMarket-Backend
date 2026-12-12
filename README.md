# TechMarket — Backend

API REST de **TechMarket**, una plataforma de comercio electrónico e inventario de productos tecnológicos. Da servicio al [frontend en Angular](https://github.com/DarkfireLycaon/TechMarket-FrontEnd) con catálogo público, cuentas de usuario, carrito, lista de deseos, pedidos con pago mediante Stripe, historial de visitas, recomendaciones personalizadas, panel de administración y un chatbot de consulta de productos.

## Características

- **Autenticación con JWT** (Spring Security, sesiones *stateless*): registro con confirmación de cuenta por correo, inicio de sesión, recuperación y restablecimiento de contraseña, y consulta/actualización del perfil.
- **Catálogo público**: listado de productos disponibles, filtro por categoría, detalle, búsqueda por nombre y productos en oferta.
- **Gestión de productos** para administradores (crear, actualizar y eliminar), con stock, marca, categoría, precio de compra/venta, oferta, calificación y destacado.
- **Carrito y lista de deseos** por usuario autenticado: agregar, actualizar cantidades, eliminar y vaciar.
- **Pedidos**: creación por usuarios autenticados y compra como invitado; consulta de pedidos propios, cancelación y cambio de estado (pendiente, pagado, enviado, entregado, cancelado).
- **Pagos con Stripe Checkout**: sesión de pago para un pedido o para la compra como invitado, y webhook con validación de firma que confirma el pago y actualiza el pedido. Los precios y el stock se validan en el servidor, no se aceptan totales del cliente.
- **Historial de visitas y recomendaciones**: registro de productos visitados y recomendación puntuada según categorías y marcas compradas/visitadas, similitud de precio y penalización de productos ya comprados o visitados recientemente.
- **Dashboard de administración** con resumen de ventas.
- **Chatbot** de consultas sobre el catálogo con patrón *Strategy* (comparador, envíos, stock) e integración con Google Gemini a través de LangChain4j.
- **Correo transaccional** con SendGrid (confirmación de cuenta y recuperación de contraseña) y configuración SMTP de Spring Mail.
- **CORS** configurado para el frontend local (`http://localhost:4200`) y el frontend desplegado.

## Stack tecnológico

| Área | Tecnología |
| --- | --- |
| Lenguaje / framework | Java 21, Spring Boot 3.2.4 |
| Web / seguridad | Spring Web, Spring Security, JWT (JJWT 0.11.5) |
| Persistencia | Spring Data JPA / Hibernate, MySQL 8 (local) y PostgreSQL (despliegue) |
| Pagos | Stripe Java SDK 26.12.0 |
| Correo | SendGrid 4.10.3, Spring Mail |
| IA | LangChain4j 0.35.0 con Google Gemini |
| Utilidades | Lombok |
| Build / contenedores | Maven Wrapper, Docker (Dockerfile multietapa) y Docker Compose |
| Tests | Spring Boot Test |

## Arquitectura y estructura

Aplicación monolítica en capas (controlador → servicio → repositorio) bajo el paquete `com.galvan.inventarios`:

```text
src/main/java/com/galvan/inventarios/
├── config/          # JWT (filtro y utilidades), CORS, correo e IA (Gemini)
├── controlador/     # Endpoints REST (auth, productos, carrito, pedidos, …)
├── dto/             # Objetos de transferencia de datos
├── estrategia/      # Estrategias del chatbot (comparador, envío, stock, IA)
├── exepcion/        # Excepciones propias
├── modelo/          # Entidades JPA
├── repositorio/     # Repositorios Spring Data JPA
├── router/          # Selección de estrategia del chatbot
├── servicio/        # Lógica de negocio e integraciones (Stripe, correo, …)
├── InventariosApplication.java
└── SecurityConfig.java
src/main/resources/application.properties
src/test/java/       # Tests
Dockerfile           # Imagen de la API (build con Maven + JRE 21)
docker-compose.yml   # Servicio MySQL 8 para desarrollo local
.env.example         # Plantilla de variables (sin valores secretos)
```

Entidades principales: `Usuario`, `Producto`, `Carrito`/`CarritoItem`, `Pedido`/`PedidoItem`, `Wishlist`, `Historial` (visitas), `Cliente`, `Proveedor`, `Venta`/`DetalleVenta`.

## Requisitos

- JDK 21
- Docker (opcional, para levantar MySQL con el `docker-compose.yml` incluido); alternativamente, una instancia de MySQL 8 o PostgreSQL accesible
- Acceso a internet la primera vez, para que Maven Wrapper descargue las dependencias

## Instalación y ejecución local

1. Clonar el repositorio y entrar en la carpeta:

   ```bash
   git clone https://github.com/DarkfireLycaon/TechMarket-Backend.git
   cd TechMarket-Backend
   ```

2. Crear el archivo `.env` a partir de la plantilla y definir una contraseña local de MySQL en `MYSQL_ROOT_PASSWORD`:

   ```bash
   cp .env.example .env
   ```

   > `.env` lo lee Docker Compose y está excluido de Git. Spring Boot **no** carga `.env` automáticamente: las variables de la aplicación deben definirse en el entorno de la terminal o del IDE.

3. Levantar MySQL (puerto `3306`, base `inventarios_db`, volumen `mysql_data`):

   ```bash
   docker compose up -d mysql
   ```

4. Definir las credenciales de conexión de la API en el entorno (ejemplo en bash; `SPRING_DATASOURCE_PASSWORD` debe coincidir con la contraseña local de MySQL):

   ```bash
   export SPRING_DATASOURCE_USERNAME=root
   export SPRING_DATASOURCE_PASSWORD="<tu-contraseña-local>"
   ```

5. Ejecutar la aplicación:

   ```bash
   ./mvnw spring-boot:run        # Linux/macOS
   .\mvnw.cmd spring-boot:run    # Windows (PowerShell)
   ```

   La API queda disponible en `http://localhost:8080` (el puerto se puede cambiar con la variable `PORT`).

Comandos útiles:

```bash
./mvnw compile   # Compilar
./mvnw test      # Ejecutar tests (el test de contexto puede requerir la base de datos)
./mvnw package   # Generar el JAR en target/
```

### Con Docker

El `Dockerfile` construye la imagen en dos etapas (Maven + Temurin 21, ejecución con JRE 21 Alpine):

```bash
docker build -t techmarket-backend .
docker run -p 8080:8080 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://host.docker.internal:3306/inventarios_db" \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD="<tu-contraseña-local>" \
  techmarket-backend
```

## Variables de entorno

La configuración por defecto está en `src/main/resources/application.properties` (MySQL local) y se sobrescribe con variables de entorno. Ningún secreto debe commitearse al repositorio.

| Variable | Uso |
| --- | --- |
| `MYSQL_ROOT_PASSWORD` | Contraseña root del MySQL de Docker Compose (solo en `.env` local) |
| `PORT` | Puerto HTTP de la aplicación (por defecto, 8080) |
| `SPRING_DATASOURCE_URL` | URL JDBC de la base de datos (MySQL o PostgreSQL) |
| `SPRING_DATASOURCE_DRIVER_CLASS_NAME` | Driver JDBC (`com.mysql.cj.jdbc.Driver` u `org.postgresql.Driver`) |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | Credenciales de la base de datos |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | Estrategia de esquema de Hibernate (p. ej. `update`) |
| `SPRING_JPA_SHOW_SQL` | Mostrar SQL en el log (`true`/`false`) |
| `MAIL_HOST` / `MAIL_PORT` / `MAIL_USER` / `MAIL_PASSWORD` | Servidor y credenciales SMTP |
| `SENDGRID_API_KEY` | Clave de SendGrid para el correo transaccional |
| `STRIPE_API_KEY` | Clave secreta de Stripe |
| `STRIPE_WEBHOOK_SECRET` | Secreto de firma del webhook de Stripe |
| `APP_FRONTEND_URL` / `APP_URL_BASE` | URL base del frontend para retornos de pago y enlaces de correo |
| `GOOGLE_AI_API_KEY` | Clave de Google Gemini para el chatbot |

Para usar PostgreSQL (por ejemplo, en el despliegue) basta con apuntar `SPRING_DATASOURCE_URL` a una URL `jdbc:postgresql://…` (con `sslmode=require` si el proveedor lo exige) y fijar el driver correspondiente; ambos drivers están incluidos en el proyecto.

> Nota: `ddl-auto` actualiza el esquema automáticamente. En producción conviene adoptar una estrategia de migraciones versionadas.

## Autenticación y permisos

Las rutas protegidas requieren un JWT obtenido en `POST /auth/login`, enviado como:

```http
Authorization: Bearer <token>
```

- **Públicas**: registro, login, confirmación de cuenta, recuperación de contraseña, catálogo público (`/api/public/**`), búsqueda y ofertas de productos, chatbot, compra como invitado y webhook de Stripe (protegido por firma).
- **Autenticadas**: perfil, carrito, wishlist, pedidos e historial.
- **Administrador** (autoridad `ADMIN`): crear/actualizar/eliminar productos y `/api/admin/**`.

## Endpoints principales

### Cuenta y perfil

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `POST` | `/auth/registrar` | Público | Registrar una cuenta (envía correo de confirmación) |
| `POST` | `/auth/login` | Público | Iniciar sesión y obtener el JWT |
| `GET` | `/auth/confirmar?token=…` | Público | Confirmar la cuenta |
| `POST` | `/auth/olvide-password` | Público | Solicitar recuperación de contraseña |
| `POST` | `/auth/reset-password` | Público | Restablecer la contraseña con el token |
| `GET` | `/auth/perfil` | Autenticado | Obtener el perfil actual |
| `PUT` | `/auth/perfil` | Autenticado | Actualizar el perfil |

### Catálogo y productos

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `GET` | `/api/public/productos` | Público | Listar productos disponibles |
| `GET` | `/api/public/productos/categoria/{categoria}` | Público | Productos por categoría |
| `GET` | `/api/public/productos/{id}` | Público | Detalle de un producto |
| `GET` | `/api/public/productos/ofertas` | Público | Productos en oferta |
| `GET` | `/api/productos` | Público | Listar productos |
| `GET` | `/api/productos/{id}` | Público | Detalle de un producto |
| `GET` | `/api/productos/search?q={texto}` | Público | Buscar por nombre |
| `GET` | `/api/productos/ofertas` | Público | Productos en oferta |
| `POST` | `/api/productos` | ADMIN | Crear un producto |
| `PUT` | `/api/productos/{id}` | ADMIN | Actualizar un producto |
| `DELETE` | `/api/productos/{id}` | ADMIN | Eliminar un producto |
| `PATCH` | `/api/{id}/toggle-oferta` | Autenticado | Activar/desactivar la oferta de un producto |

### Carrito y lista de deseos

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `GET` | `/api/carrito` | Autenticado | Consultar el carrito propio |
| `POST` | `/api/carrito/agregar` | Autenticado | Agregar un producto |
| `PUT` | `/api/carrito/actualizar/{productoId}` | Autenticado | Cambiar la cantidad |
| `DELETE` | `/api/carrito/eliminar/{productoId}` | Autenticado | Eliminar un producto |
| `DELETE` | `/api/carrito/vaciar` | Autenticado | Vaciar el carrito |
| `GET` | `/api/wishlist` | Autenticado | Consultar la lista de deseos |
| `POST` | `/api/wishlist` | Autenticado | Agregar un producto |
| `DELETE` | `/api/wishlist/{id}` | Autenticado | Eliminar una entrada |

### Pedidos y pagos

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `POST` | `/api/pedidos/crear` | Autenticado | Crear un pedido |
| `POST` | `/api/pedidos/crear-invitado` | Público | Crear pedido como invitado y sesión de Stripe Checkout |
| `GET` | `/api/pedidos/mis-pedidos` | Autenticado | Pedidos del usuario actual |
| `GET` | `/api/pedidos/{pedidoId}` | Autenticado | Detalle de un pedido |
| `PUT` | `/api/pedidos/cancelar/{pedidoId}` | Autenticado | Cancelar un pedido |
| `POST` | `/api/pedidos/{pedidoId}/pagar-stripe` | Autenticado | Crear sesión de Stripe Checkout (devuelve `redirectUrl`) |
| `POST` | `/api/pedidos/stripe/webhook` | Público (firma Stripe) | Confirmar el pago y actualizar el pedido |
| `GET` | `/api/pedidos/admin/todos` | Autenticado | Listar todos los pedidos |
| `PUT` | `/api/pedidos/admin/estado/{pedidoId}` | Autenticado | Cambiar el estado de un pedido |
| `GET` | `/api/pedidos/admin/estado/{estado}` | Autenticado | Filtrar pedidos por estado |

La compra como invitado recibe `nombre`, `email`, `telefono`, `direccionEnvio` e `items` (cada uno con `productoId` y `cantidad`) y devuelve la `redirectUrl` de Stripe Checkout. En Stripe debe configurarse el webhook `/api/pedidos/stripe/webhook` para los eventos `checkout.session.completed` y `checkout.session.async_payment_succeeded`.

### Historial, recomendaciones, dashboard y chatbot

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `POST` | `/api/historial/visita/{productoId}` | Autenticado | Registrar una visita a un producto |
| `GET` | `/api/historial/ultimos` | Autenticado | Últimos productos visitados |
| `GET` | `/api/historial` | Autenticado | Historial de visitas |
| `GET` | `/api/historial/recomendaciones` | Autenticado | Recomendaciones según el historial |
| `GET` | `/api/dashboard/recomendaciones/{usuarioId}` | Autenticado | Hasta seis productos recomendados |
| `GET` | `/api/admin/dashboard/resumen` | ADMIN | Resumen del dashboard de administración |
| `GET` | `/api/chatbot/consulta?pregunta={texto}` | Público | Consultar al chatbot (también acepta `nombre`) |

El proyecto no incluye especificación OpenAPI/Swagger; esta tabla se deriva de los controladores y de la configuración de seguridad actuales.

## Enlaces

- **Frontend**: https://github.com/DarkfireLycaon/TechMarket-FrontEnd
- **Demo** (URL referenciada en la configuración de CORS del proyecto): https://techmarket-frontend.onrender.com
- **API desplegada** (URL configurada en el frontend): https://techmarket-backend-1.onrender.com

## Autor

**Rafael Torretta** — Full Stack Developer

- Portafolio: https://torretta-portfolio.netlify.app/
- LinkedIn: https://www.linkedin.com/in/rafael-torretta/
- GitHub: https://github.com/DarkfireLycaon
