# TechMarket Backend

API REST para la plataforma de inventario y comercio electrónico TechMarket. Está desarrollada con Java y Spring Boot y entrega servicios de autenticación, catálogo, carrito, pedidos, historial de navegación y recomendaciones al frontend.

## Tecnologías

- Java 21 y Spring Boot 3.2.4
- Spring Web, Spring Security y Spring Data JPA
- MySQL 8 para desarrollo local y PostgreSQL para el servicio Aiven descrito abajo
- JWT para autenticación sin sesión de servidor
- Maven Wrapper para compilar, probar y ejecutar
- Integraciones opcionales presentes en el proyecto: correo, Stripe y Google Gemini

## Requisitos

- JDK 21
- Docker Desktop, para iniciar MySQL con el `docker-compose.yml` incluido
- Acceso a Maven Central la primera vez que se ejecuta Maven Wrapper

## Inicio local

1. Copia `.env.example` a `.env` y define `MYSQL_ROOT_PASSWORD` con una contraseña local. Ese archivo lo lee Docker Compose y está excluido de Git. Luego inicia la base:

   ```powershell
   docker compose up -d mysql
   ```

   El servicio de Compose publica MySQL en el puerto `3306` y crea la base `inventarios_db`. Para conectar la API local a ese contenedor, define `SPRING_DATASOURCE_USERNAME=root` y `SPRING_DATASOURCE_PASSWORD` con la misma contraseña local de MySQL en el entorno de ejecución del IDE o de la terminal.

2. Ejecuta la aplicación desde PowerShell:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   La API usa el puerto `8080` de forma predeterminada. Se puede cambiar con la propiedad `server.port` o la variable de entorno `PORT`.

3. La API queda disponible en `http://localhost:8080`.

Para compilar o ejecutar las pruebas:

```powershell
.\mvnw.cmd compile
.\mvnw.cmd test
```

El proyecto no incluye una especificación OpenAPI/Swagger; los endpoints documentados aquí se derivan de los controladores y la configuración de seguridad actuales.

## Configuración

La configuración predeterminada de Spring se encuentra en `src/main/resources/application.properties` y usa MySQL local. Los valores se pueden sobrescribir mediante variables de entorno, sin modificar ni subir credenciales al repositorio. Hibernate detecta el dialecto desde la base de datos.

### Usar PostgreSQL de Aiven

Configura estas variables en el entorno donde se ejecuta la aplicación. La URL JDBC de PostgreSQL requiere TLS:

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://pg-1b0a8d4a-rafatorretta-61b4.h.aivencloud.com:26102/defaultdb?sslmode=require
SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.postgresql.Driver
SPRING_DATASOURCE_USERNAME=avnadmin
SPRING_DATASOURCE_PASSWORD=<contraseña del servicio Aiven>
SPRING_JPA_HIBERNATE_DDL_AUTO=update
SPRING_JPA_SHOW_SQL=true
```

Configúralas en Render, en **Environment** del servicio backend. Reemplaza la URL MySQL anterior si quedó configurada. `SPRING_DATASOURCE_PASSWORD` es un secreto: no lo incluyas en este archivo, en `.env.example`, ni en un commit. GitHub Secrets solo está disponible para workflows de GitHub Actions; la aplicación desplegada necesita además que Render reciba las variables.

El archivo `.env.example` es una plantilla para copiar como `.env` cuando se use Docker Compose; Spring Boot no carga automáticamente `.env`. Las credenciales y claves de servicios externos deben mantenerse fuera del repositorio. Variables adicionales disponibles:

| Variable | Uso |
| --- | --- |
| `MAIL_USER` / `MAIL_PASSWORD` | Credenciales SMTP referenciadas por la configuración |
| `STRIPE_API_KEY` | Clave secreta de Stripe |
| `STRIPE_WEBHOOK_SECRET` | Secreto de firma del webhook de Stripe |
| `APP_FRONTEND_URL` | URL base del frontend para el retorno del Checkout |
| `SENDGRID_API_KEY` | Clave opcional de SendGrid |
| `GOOGLE_AI_API_KEY` | Clave opcional de Google Gemini |
| `PORT` | Puerto HTTP de la aplicación |

`spring.jpa.hibernate.ddl-auto` está configurado para actualizar el esquema automáticamente. En producción, define una estrategia de migraciones y evita depender de cambios automáticos del esquema.

## Estructura del código

```text
src/main/java/com/galvan/inventarios/
├── config/          # JWT, correo y otros componentes de configuración
├── controlador/     # Endpoints REST
├── dto/             # Objetos de transferencia de datos
├── estrategia/      # Estrategias para chatbot y funcionalidades relacionadas
├── modelo/          # Entidades JPA
├── repositorio/     # Acceso a datos con Spring Data JPA
├── router/          # Selección de estrategia para el chatbot
├── servicio/        # Lógica de negocio e integraciones
└── SecurityConfig.java
```

## Autenticación y permisos

Las rutas protegidas usan JWT. Inicia sesión en `POST /auth/login` y envía el token recibido en las solicitudes posteriores:

```http
Authorization: Bearer <token>
```

El backend es stateless: no mantiene una sesión HTTP para el usuario. Las rutas públicas incluyen registro, inicio de sesión, recuperación/confirmación de cuenta, catálogo público, búsqueda/ofertas de productos y chatbot. El perfil, historial, carrito, wishlist y pedidos requieren autenticación. Las operaciones de administración de productos y las rutas `/api/admin/**` están configuradas para requerir la autoridad `ADMIN`.

El CORS de Spring Security permite los orígenes configurados en `SecurityConfig`; actualízalos para los dominios del frontend al desplegar.

## API REST

Todas las rutas usan JSON, salvo los parámetros de consulta y las redirecciones documentadas por sus controladores.

### Cuenta y perfil

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `POST` | `/auth/registrar` | Público | Registrar una cuenta |
| `POST` | `/auth/login` | Público | Iniciar sesión y obtener un JWT |
| `GET` | `/auth/confirmar?token=...` | Público | Confirmar una cuenta |
| `POST` | `/auth/olvide-password` | Público | Solicitar recuperación de contraseña |
| `POST` | `/auth/reset-password` | Público | Establecer contraseña usando el token de recuperación |
| `GET` | `/auth/perfil` | Autenticado | Obtener el perfil del usuario actual |
| `PUT` | `/auth/perfil` | Autenticado | Actualizar datos del perfil |

### Catálogo y productos

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `GET` | `/api/public/productos` | Público | Listar productos disponibles |
| `GET` | `/api/public/productos/categoria/{categoria}` | Público | Listar productos disponibles por categoría |
| `GET` | `/api/public/productos/{id}` | Público | Consultar un producto |
| `GET` | `/api/public/productos/ofertas` | Público | Listar productos en oferta |
| `GET` | `/api/productos` | Público | Listar productos |
| `GET` | `/api/productos/{id}` | Público en `SecurityConfig`; sujeto a validación adicional del controlador | Consultar un producto |
| `GET` | `/api/productos/search?q={texto}` | Público | Buscar por nombre |
| `GET` | `/api/productos/ofertas` | Público | Listar productos en oferta |
| `POST` | `/api/productos` | ADMIN | Crear un producto |
| `PUT` | `/api/productos/{id}` | ADMIN | Actualizar un producto |
| `DELETE` | `/api/productos/{id}` | ADMIN | Eliminar un producto |
| `PATCH` | `/api/{id}/toggle-oferta` | Requiere autenticación | Actualizar el estado/precio de oferta |

### Carrito y lista de deseos

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `GET` | `/api/carrito` | Autenticado | Consultar el carrito propio |
| `POST` | `/api/carrito/agregar` | Autenticado | Añadir un producto y cantidad |
| `PUT` | `/api/carrito/actualizar/{productoId}` | Autenticado | Cambiar la cantidad |
| `DELETE` | `/api/carrito/eliminar/{productoId}` | Autenticado | Eliminar un producto |
| `DELETE` | `/api/carrito/vaciar` | Autenticado | Vaciar el carrito |
| `GET` | `/api/wishlist` | Autenticado | Consultar la lista de deseos |
| `POST` | `/api/wishlist` | Autenticado | Añadir un producto |
| `DELETE` | `/api/wishlist/{id}` | Autenticado | Eliminar una entrada |

### Pedidos y pagos

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `POST` | `/api/pedidos/crear` | Autenticado | Crear un pedido |
| `POST` | `/api/pedidos/crear-invitado` | Público | Crear pedido y sesión de Stripe Checkout para una compra como invitado |
| `GET` | `/api/pedidos/mis-pedidos` | Autenticado | Consultar los pedidos propios |
| `GET` | `/api/pedidos/{pedidoId}` | Autenticado | Consultar el detalle de un pedido |
| `PUT` | `/api/pedidos/cancelar/{pedidoId}` | Autenticado | Cancelar un pedido |
| `POST` | `/api/pedidos/{pedidoId}/pagar-stripe` | Autenticado | Crear una sesión de Stripe Checkout; redirigir el frontend a `redirectUrl` |
| `POST` | `/api/pedidos/stripe/webhook` | Público, firma Stripe requerida | Confirmar el pago y actualizar el pedido |
| `GET` | `/api/pedidos/admin/todos` | Autenticado | Listar pedidos |
| `PUT` | `/api/pedidos/admin/estado/{pedidoId}` | Autenticado | Cambiar el estado de un pedido |
| `GET` | `/api/pedidos/admin/estado/{estado}` | Autenticado | Filtrar pedidos por estado |

La configuración de seguridad protege `/api/pedidos/**` con autenticación, excepto el webhook de Stripe, cuya firma se valida con `STRIPE_WEBHOOK_SECRET`. En Stripe configura el endpoint `/api/pedidos/stripe/webhook` para los eventos `checkout.session.completed` y `checkout.session.async_payment_succeeded`. Las rutas con `/admin/` se presentan como operaciones administrativas en el controlador, pero `SecurityConfig` no les asigna una regla `ADMIN` específica actualmente.

El endpoint público de compra como invitado recibe `nombre`, `email`, `telefono`, `direccionEnvio` y `items` (cada artículo con `productoId` y `cantidad`). El servidor obtiene los precios y valida la disponibilidad/stock; no acepta precios ni totales del cliente. Devuelve `redirectUrl` para continuar el pago en Stripe:

```json
{
  "nombre": "Ana Pérez",
  "email": "ana@example.com",
  "telefono": "+34123456789",
  "direccionEnvio": "Calle Mayor 10, Madrid",
  "items": [
    { "productoId": 1, "cantidad": 2 }
  ]
}
```

### Historial, recomendaciones y dashboard

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `POST` | `/api/historial/visita/{productoId}` | Autenticado | Registrar una visita |
| `GET` | `/api/historial/ultimos` | Autenticado | Consultar los últimos productos visitados |
| `GET` | `/api/historial` | Autenticado | Consultar historial del usuario |
| `GET` | `/api/historial/recomendaciones` | Autenticado | Consultar recomendaciones del historial |
| `GET` | `/api/dashboard/recomendaciones/{usuarioId}` | Autenticado | Obtener hasta seis productos recomendados |
| `GET` | `/api/admin/dashboard/resumen` | ADMIN | Consultar el resumen del dashboard |

El servicio de recomendaciones puntúa productos según categorías y marcas de compras y visitas, precio similar a compras previas y penalizaciones para productos ya comprados o visitados recientemente.

### Chatbot

| Método | Ruta | Acceso | Descripción |
| --- | --- | --- | --- |
| `GET` | `/api/chatbot/consulta?pregunta={texto}` | Público | Enviar una pregunta al chatbot |

El controlador también admite el parámetro `nombre` como alternativa a `pregunta`. La respuesta requiere que la integración elegida por el router esté configurada.

## Pruebas

Las pruebas automatizadas están en `src/test/java`. Ejecuta `.\mvnw.cmd test`; las pruebas de contexto pueden requerir una base de datos accesible con la configuración activa.
