# Fredy Queen Soccer

Sistema web para la gestión y reserva de canchas deportivas de Fredy Queen Soccer, Trujillo - Perú.

---

## 1. Descripción General

**Fredy Queen Soccer** es una plataforma integral desarrollada para la administración y reserva de espacios deportivos de fútbol sintético en la ciudad de Trujillo. El sistema ofrece una experiencia fluida tanto para el público usuario como para la administración del complejo:

- **Catálogo de 10 Canchas Fijas**: 8 canchas de formato Normal (Fútbol 6) y 2 canchas grandes (Fútbol 7) con grass sintético.
- **Disponibilidad en Tiempo Real**: Visualización interactiva de horarios libres y ocupados por fecha y cancha.
- **Reservas de Bloques Exactos de 60 Minutos**: Reglas de negocio con recargo automático de iluminación nocturna (+S/ 20 a partir de las 18:00 hrs). Horario de atención: **07:00 - 24:00** (la medianoche se representa internamente en el sistema como 00:00).
- **Módulo de Torneos y Copas**: Catálogo público de campeonatos (`/torneos`), guía explicativa (`/torneos/como-funciona`), detalle interactivo (`/torneos/{slug}`) e inscripción de equipos con control de unicidad.
- **Página Institucional**: Sección accesible (`/nosotros`) que expone la historia, misión, visión, valores, instalaciones y galería fotográfica real del complejo.
- **Registro Inclusivo con Asistente (Wizard)**: Registro de clientes en 3 pasos con validación de DNI peruano (8 dígitos), selector de los 25 departamentos del Perú y opciones inclusivas de género agrupadas en un `<fieldset>` accesible.
- **Perfil de Cliente Autogestionable**: Actualización de datos de contacto y preferencias desde `/cliente/perfil`.
- **Panel Administrativo Completo**: Dashboard con métricas visuales, gestión de reservas, administración de clientes, confirmación/cancelación de inscripciones a torneos, configuración de horarios de atención y bloqueos de canchas por mantenimiento.
- **Comprobantes Internos en PDF**: Generación de recibos digitales no tributarios con OpenPDF.
- **Reportes Gerenciales**: Exportación de reportes detallados en formatos Excel (`.xlsx` mediante Apache POI) y PDF, con gráficos dinámicos vía Chart.js.
- **Accesibilidad Orientada a WCAG 2.2 Nivel AA**: Atajo de salto al contenido principal (*Skip Link*), control play/pause accesible en carrusel de fotos, navegación completa por teclado con soporte para tecla `Escape` y marcado semántico accesible.

---

## 2. Tecnologías y Versiones

Las tecnologías y dependencias del sistema corresponden a las versiones oficiales declaradas en `pom.xml`:

| Componente | Tecnología | Versión Detectada |
| :--- | :--- | :--- |
| **Lenguaje** | Java (OpenJDK) | **25** (`<java.version>25</java.version>`) |
| **Framework Base** | Spring Boot | **4.1.0** |
| **Capa Web** | Spring MVC | **7.0.8** (Spring Framework) |
| **Seguridad** | Spring Security | **7.0.8** (Spring Security con BCrypt) |
| **Persistencia** | Spring Data JPA / Hibernate | **6.x** (compatible con Spring Boot 4.1.0) |
| **Motor de Vistas** | Thymeleaf + Extras Spring Security | **3.x** / `thymeleaf-extras-springsecurity6` |
| **Base de Datos** | MySQL Server / Connector/J | **8.0+** / `mysql-connector-j` |
| **Gestor de Construcción**| Apache Maven / Maven Wrapper | **3.9.16** / Wrapper **3.3.4** |
| **Reportes Excel** | Apache POI | **5.3.0** (`poi-ooxml`) |
| **Comprobantes PDF** | OpenPDF (LibrePDF) | **1.3.42** |
| **Librería de Íconos** | Bootstrap Icons | **1.11.3** |
| **Gráficos Estadísticos**| Chart.js | **4.4.4** |

---

## 3. Requisitos del Sistema

Para desplegar y ejecutar el proyecto en una computadora nueva se requiere:

1. **Java Development Kit (JDK) 25** instalado y accesible desde la variable de entorno `JAVA_HOME` o en el `PATH` del sistema.
2. **MySQL Server 8.0 o superior** en ejecución (puerto por defecto: `3306`).
3. **Maven Wrapper**: Incluido directamente en el repositorio (`mvnw` y `mvnw.cmd`), por lo que **no** es necesario tener Maven instalado de forma global.
4. **Navegador Web Moderno** (Chrome, Edge, Firefox o Safari) con soporte para HTML5 y JavaScript.

---

## 4. Estructura del Proyecto

```
AP2/
├── database/
│   └── canchas_web.sql          # Script SQL único con esquema y datos estructurales
└── web/
    ├── mvnw / mvnw.cmd          # Scripts de ejecución del Maven Wrapper
    ├── pom.xml                  # Configuración del proyecto y dependencias Maven
    └── src/
        ├── main/
        │   ├── java/            # Código fuente Java (Controllers, Services, Repositories, etc.)
        │   └── resources/
        │       ├── application.properties  # ÚNICO archivo de configuración de Spring Boot
        │       ├── static/      # Estilos CSS, scripts JS Vanilla e imágenes reales
        │       └── templates/   # Plantillas Thymeleaf (públicas, cliente y admin)
        └── test/
            └── java/            # Pruebas automatizadas (unitarias, integración y smoke)
```

---

## 5. Instalación y Puesta en Marcha (Windows)

### Paso 1: Descomprimir el Proyecto
Copia y descomprime el archivo ZIP del proyecto en la carpeta de tu preferencia (ejemplo: `D:\proyectos\AP2`).

### Paso 2: Importar la Base de Datos MySQL
El archivo `database/canchas_web.sql` es la **única fuente de verdad** de la base de datos. Crea la estructura completa con charset `utf8mb4`, las 10 canchas con grass sintético, la configuración inicial del negocio y los torneos oficiales.

> [!WARNING]
> El script `database/canchas_web.sql` inicia con la instrucción `DROP DATABASE IF EXISTS canchas_web;`. Al ejecutarlo, se eliminarán y recrearán todas las tablas y datos de dicha base de datos.

Puedes importarlo de dos maneras:

**Opción A — Desde la terminal (PowerShell o CMD):**
```powershell
mysql -u root -p < database/canchas_web.sql
```

**Opción B — Desde MySQL Workbench:**
1. Abre MySQL Workbench y conéctate a tu servidor local.
2. Ve a `File` > `Open SQL Script...` y selecciona `database/canchas_web.sql`.
3. Haz clic en el ícono de rayo (Execute) para ejecutar todo el script.

> [!NOTE]
> La tabla usuarios almacena ADMIN y CLIENTE, diferenciados por rol.
> Para facilitar consultas manuales en MySQL Workbench: w_clientes y w_administradores.

### Paso 3: Configurar Variables de Entorno

- **`FQS_DB_PASSWORD`**: Contraseña del servidor MySQL local (**OBLIGATORIA**, sin valor por defecto). Cada usuario/computadora puede tener una contraseña de MySQL distinta.
- **`FQS_ADMIN_PASSWORD`**: Contraseña para el administrador inicial de Fredy Queen Soccer. Para **demostración local/académica**, cuenta con fallback por defecto: `admin123`. Puede sobrescribirse opcionalmente con esta variable.

> [!IMPORTANT]
> `FQS_DB_PASSWORD` sigue siendo obligatoria para conectar con MySQL. NO asumir que `admin123` es la contraseña de MySQL.

#### Mercado Pago Checkout Pro Orders (solo pruebas)

Configura estas variables para habilitar el botón de pago de prueba. Sin `FQS_MP_MODE=test`, la aplicación no inicia pagos en línea. No se valida el prefijo de la credencial.

```powershell
$env:FQS_MP_MODE="test"
$env:FQS_MP_ACCESS_TOKEN="CREDENCIAL_DE_PRUEBA"
$env:FQS_PUBLIC_BASE_URL="https://tu-dominio-publico"
# Opcional: el tiempo vence junto con la reserva (por defecto 20 minutos)
$env:FQS_MP_PENDING_MINUTES="20"
```

`FQS_PUBLIC_BASE_URL` debe ser una URL pública accesible por el navegador al volver desde Mercado Pago; para desarrollo local usa un túnel HTTPS. Los pagos presenciales continúan disponibles. Las reservas pendientes de pago se cancelan al vencer y liberan el horario; si el pago aprobado llega tarde, la disponibilidad se valida de nuevo y, si el horario ya fue tomado, se conserva como pago recibido pendiente de revisión manual.

La referencia oficial de [Consultar order](https://www.mercadopago.com.pe/developers/es/reference/online-payments/checkout-pro/get-order/get) no documenta `live_mode` en la respuesta. El adaptador rechaza `live_mode=true` si el campo llega presente, pero acepta su ausencia para permitir la verificación normal; por ello, el control de modo en vivo es **parcial** y se apoya principalmente en el bloqueo local `FQS_MP_MODE=test` y en configurar credenciales de prueba.

#### En PowerShell:
```powershell
$env:FQS_DB_PASSWORD="TU_PASSWORD_MYSQL"
# Opcional (por defecto admin123 para demo local):
# $env:FQS_ADMIN_PASSWORD="mi_clave_admin"
```

*(Opcionales si usas valores diferentes al estándar)*:
```powershell
$env:FQS_DB_HOST="localhost"
$env:FQS_DB_PORT="3306"
$env:FQS_DB_NAME="canchas_web"
$env:FQS_DB_USERNAME="root"
$env:FQS_ADMIN_USERNAME="admin"
$env:FQS_ADMIN_EMAIL="admin@fredyqueensoccer.com"
```

> [!IMPORTANT]
> Las variables configuradas con `$env:` en PowerShell solo tienen vigencia en la ventana de terminal actual. Si abres una nueva ventana, deberás volver a asignarlas o configurarlas en las Variables de Entorno de Windows.

#### En CMD (Símbolo del sistema):
```cmd
set FQS_DB_PASSWORD=TU_PASSWORD_MYSQL
```

#### En Git Bash:
```bash
export FQS_DB_PASSWORD='TU_PASSWORD_MYSQL'
```

### Paso 4: Iniciar la Aplicación
Navega a la carpeta `web/` e inicia Spring Boot mediante el Maven Wrapper:

**En PowerShell:**
```powershell
cd web
.\mvnw.cmd spring-boot:run
```

**En CMD:**
```cmd
cd web
mvnw.cmd spring-boot:run
```

El servidor iniciará en el puerto `8080`.

---

## 6. URLs y Acceso al Sistema

Una vez que la consola muestre `Started WebApplication in ... seconds`:

- **Inicio / Portada**: [http://localhost:8080/inicio](http://localhost:8080/inicio)
- **Catálogo de Canchas**: [http://localhost:8080/canchas](http://localhost:8080/canchas)
- **Torneos y Copas**: [http://localhost:8080/torneos](http://localhost:8080/torneos)
- **¿Cómo Funcionan los Torneos?**: [http://localhost:8080/torneos/como-funciona](http://localhost:8080/torneos/como-funciona)
- **Nosotros**: [http://localhost:8080/nosotros](http://localhost:8080/nosotros)
- **Iniciar Sesión**: [http://localhost:8080/login](http://localhost:8080/login)
- **Registro de Clientes**: [http://localhost:8080/registro](http://localhost:8080/registro)
- **Panel Administrativo**: [http://localhost:8080/admin/dashboard](http://localhost:8080/admin/dashboard)

---

## 7. Cuentas y Roles

### Cuenta Administrador (Demostración Local)
- **Usuario por defecto**: `admin` (sobrescribible con `FQS_ADMIN_USERNAME`).
- **Contraseña por defecto**: `admin123` (sobrescribible con `FQS_ADMIN_PASSWORD`).
- **Correo por defecto**: `admin@fredyqueensoccer.com` (sobrescribible con `FQS_ADMIN_EMAIL`).
- **Inicialización**: El componente `DataInitializer` crea automáticamente la cuenta de administrador al primer arranque si no existe ningún usuario con rol `ADMIN`.

### Cuentas de Cliente
- No existen contraseñas predefinidas para clientes en el repositorio.
- Los clientes deben crearse desde el formulario público de registro: `/registro`.
- Tras registrarse exitosamente, el sistema redirige de forma controlada a /login?registroExitoso=true.

### Control de Acceso y Aislamiento de Roles (FASE 16.4)
- **ROLE_ADMIN**: Acceso exclusivo a /admin/** y navegación libre por páginas públicas. Redirección post-login por defecto hacia /admin/dashboard. Acceso a /cliente/** protegido con HTTP 403 Forbidden. Dropdown unificado con opciones: *Mi Panel* y *Cerrar Sesión*.
- **ROLE_CLIENTE**: Acceso exclusivo a /cliente/** (Mis Reservas, Mi Perfil) y páginas públicas. Acceso a /admin/** protegido con HTTP 403 Forbidden. Dropdown unificado con opciones: *Mi Perfil*, *Mis Reservas* y *Cerrar Sesión*.
- **Protección de Recursos Estáticos y SavedRequest**: /css/**, /js/**, /img/**, /images/**, /favicon.ico y APIs están excluidos del RequestCache para garantizar que peticiones a archivos estáticos nunca se conviertan en destino post-login.

---

## 8. Configuración Centralizada (application.properties)

El proyecto cuenta con **un único archivo de configuración**:
`web/src/main/resources/application.properties`

```properties
spring.application.name=web

# ==============================
# BASE DE DATOS
# ==============================
spring.datasource.url=jdbc:mysql://${FQS_DB_HOST:localhost}:${FQS_DB_PORT:3306}/${FQS_DB_NAME:canchas_web}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Lima&characterEncoding=UTF-8
spring.datasource.username=${FQS_DB_USERNAME:root}
spring.datasource.password=${FQS_DB_PASSWORD}
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

# ==============================
# JPA / HIBERNATE
# ==============================
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=false

# ==============================
# ENCODING & THYMELEAF
# ==============================
server.servlet.encoding.charset=UTF-8
server.servlet.encoding.enabled=true
server.servlet.encoding.force=true
spring.thymeleaf.prefix=classpath:/templates/
spring.thymeleaf.suffix=.html
spring.thymeleaf.encoding=UTF-8

# ==============================
# ACTUATOR
# ==============================
management.endpoints.web.exposure.include=health,info,metrics
management.endpoint.health.show-details=when-authorized
management.info.env.enabled=true
management.endpoint.health.roles=ADMIN

# ==============================
# ADMINISTRADOR INICIAL (DEMO LOCAL)
# ==============================
fqs.admin.username=${FQS_ADMIN_USERNAME:admin}
fqs.admin.password=${FQS_ADMIN_PASSWORD:admin123}
fqs.admin.email=${FQS_ADMIN_EMAIL:admin@fredyqueensoccer.com}
```

---

## 9. Datos Oficiales de Contacto y Atención

- **Complejo Deportivo**: Fredy Queen Soccer
- **Ubicación**: Trujillo, Perú (Google Maps interactivo disponible en `/canchas/{id}` e `/inicio`)
- **Teléfono de Contacto**: `949356493`
- **Correo Electrónico**: `freddyquinnsoccer@gmail.com`
- **Horario de Atención**: **07:00 - 24:00** (lunes a domingo)

---

## 10. Ejecución de Pruebas Automatizadas

Para ejecutar la suite de pruebas completa:

```powershell
cd web
$env:FQS_DB_PASSWORD="TU_PASSWORD_MYSQL"
.\mvnw.cmd clean test
```

---

## 11. Empaquetado para Producción

Para compilar y empaquetar la aplicación en un archivo `.jar` ejecutable:

```powershell
cd web
$env:FQS_DB_PASSWORD="TU_PASSWORD_MYSQL"
.\mvnw.cmd clean package
```

Artefacto generado:
`web/target/web-0.0.1-SNAPSHOT.jar`
