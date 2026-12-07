# Fredy Queen Soccer — Sistema Web de Gestión y Reserva de Canchas Sintéticas
 
> **Complejo Deportivo Fredy Queen Soccer — Trujillo, La Libertad, Perú**

---

## 1. Descripción General del Proyecto

**Fredy Queen Soccer** es una plataforma web integral diseñada para la gestión operativa, reserva de canchas de grass sintético, torneos deportivos y gobierno de usuarios con control de acceso basado en roles segregados (**RBAC**).

El complejo cuenta con **10 canchas sintéticas** (8 estándar y 2 grandes), iluminación nocturna, horarios de atención de lunes a domingo (07:00 a 24:00) y soporte para cobros en efectivo y medios de pago digitales (Yape, Plin, Transferencia y Tarjeta).

---

## 2. Tecnologías y Versiones Utilizadas

| Componente | Tecnología | Versión |
| :--- | :--- | :--- |
| **Lenguaje de Programación** | Java (OpenJDK) | **25.0.3** |
| **Framework Backend** | Spring Boot | **4.1.0** |
| **Seguridad y Criptografía** | Spring Security + BCrypt | Spring Security 6.x |
| **Persistencia de Datos** | Spring Data JPA + Hibernate | MySQL Connector/J 8.0 |
| **Motor de Base de Datos** | MySQL Server | **8.0.x** |
| **Motor de Vistas (Frontend)**| Thymeleaf + HTML5 + CSS3 modular | Thymeleaf 3.x |
| **Gestor de Construcción** | Apache Maven (Maven Wrapper) | 3.9.x (`mvnw.cmd`) |

---

## 3. Arquitectura del Sistema y Roles

El sistema implementa una arquitectura en capas **MVC (Model-View-Controller)** con estricta segregación de responsabilidades:

```
fredy_queen_soccer/
├── database/
│   └── canchas_web.sql              # Script DDL + DML oficial sincronizado
├── src/
│   ├── main/
│   │   ├── java/com/canchas/web/
│   │   │   ├── config/              # Seguridad, Inicializador, Propiedades tipadas
│   │   │   ├── controller/          # Controladores Públicos, Cliente, Admin y Developer
│   │   │   ├── dto/                 # Data Transfer Objects y validaciones
│   │   │   ├── exception/           # Excepciones de negocio personalizadas
│   │   │   ├── model/               # Entidades JPA (User, Court, Reservation, Cash, etc.)
│   │   │   ├── repository/          # Interfaces Spring Data JPA
│   │   │   ├── security/            # UserDetails, Session Helpers y Filtros
│   │   │   ├── service/             # Lógica de negocio e interfaces
│   │   │   │   └── impl/            # Implementaciones transaccionales (@Service)
│   │   │   └── util/                # Catálogo de ubicación (Perú), Horarios Lima, Paginación
│   │   └── resources/
│   │       ├── application.properties # Configuración de BD y Actuator
│   │       ├── static/              # CSS modular (/css), JS (/js), Imágenes (/images, /img)
│   │       └── templates/           # Vistas Thymeleaf (/auth, /courts, /admin, /developer, etc.)
│   └── test/                        # Pruebas unitarias y de integración (@SpringBootTest)
├── pom.xml                          # Dependencias Maven y plugins de compilación
└── mvnw.cmd                         # Ejecutable Maven Wrapper para Windows
```

### Roles Segregados en el Sistema:
1. **Administrador (`ROLE_ADMIN`)**:
   - Gestión y confirmación de reservas en tiempo real.
   - Control de ingresos en medios digitales y registro de egresos menores.
   - Panel de clientes, torneos, horarios excepcionales, comprobantes y reportes comerciales.

2. **Cliente (`ROLE_CLIENT`)**:
   - Catálogo interactivo de 10 canchas con filtrado por tipo (Normal / Grande) y precio.
   - Selección de horario y fecha para reserva con cálculo automático de importe.
   - Menú de usuario contextual: "Mi Perfil", "Mis Reservas", "Cambiar de rol" y "Cerrar Sesión".
   - Recuperación de contraseña por código OTP simulado por correo electrónico).

---

## 4. Requisitos Previos para la Ejecución

Antes de iniciar, asegúrate de tener instalado en tu equipo:
- **Java Development Kit (JDK) 25** instalado. Verifica en la terminal con:
  ```powershell
  java -version
  ```
- **MySQL Server 8.0** en ejecución en el puerto `3306`.
- **MySQL Workbench** o acceso por consola a MySQL con el usuario `root`.
- Conexión a internet únicamente para la descarga inicial de librerías vía CDN.

---

## 5. Configuración de la Base de Datos (Paso a Paso)

El archivo SQL oficial con la estructura completa, restricciones, vistas y datos iniciales de canchas y torneos se encuentra en:
`database/canchas_web.sql`.

### Opción A: Importar mediante MySQL Workbench
1. Abre **MySQL Workbench** y conéctate a tu instancia local (`localhost:3306`).
2. En el menú superior, selecciona **File** $\rightarrow$ **Open SQL Script...**.
3. Selecciona el archivo `database/canchas_web.sql` de la carpeta del proyecto.
4. Presiona el botón del rayo (**Execute**) o `Ctrl + Shift + Enter`.
5. En el panel lateral de Schemas, haz clic derecho y selecciona **Refresh All**. Verás la base de datos `canchas_web` creada con todas sus tablas, restricciones y vistas.

### Opción B: Importar mediante Consola de Windows (PowerShell)
Ejecuta el siguiente comando (ingresa tu contraseña de MySQL cuando lo solicite):
```powershell
mysql -u root -p < "database/canchas_web.sql"
```

---

## 6. Configuración de Credenciales (`application.properties`)

El archivo de configuración principal se encuentra en:
`src/main/resources/application.properties`

```properties
spring.application.name=fredy_queen_soccer

# CONFIGURACIÓN DE BASE DE DATOS (MySQL 8.0)
spring.datasource.url=jdbc:mysql://${FQS_DB_HOST:localhost}:${FQS_DB_PORT:3306}/${FQS_DB_NAME:canchas_web}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Lima&characterEncoding=UTF-8
spring.datasource.username=${FQS_DB_USERNAME:}
spring.datasource.password=${FQS_DB_PASSWORD:}
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

# JPA / HIBERNATE
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=false

# CONFIGURACIÓN DE CODIFICACIÓN UTF-8 (CERO MOJIBAKE)
server.servlet.encoding.charset=UTF-8
server.servlet.encoding.enabled=true
server.servlet.encoding.force=true

# ACTUATOR & MONITOREO TÉCNICO
management.endpoints.web.exposure.include=health,info,metrics
management.endpoint.health.show-details=when-authorized

```

> [!NOTE]
> Por seguridad, la contraseña en texto plano no está quemada en el archivo. La clave activa se encuentra encriptada con algoritmo **BCrypt** dentro de la tabla `canchas_web.usuarios`.

---

## 7. Credenciales de Acceso al Sistema

Para el acceso con privilegios totales (**Administrador + Cliente**):

| Campo | Credencial |
| :--- | :--- |
| **Usuario / Apodo** | `` |
| **Contraseña** | `` |
| **Nombres y Apellidos** | Marlon Quipuzco |
| **Documento (DNI)** | `66518274` |
| **Roles Habilitados** | Administrador, Cliente |

---

## 8. Cómo Levantar el Sistema Localmente

1. Abre una terminal de **PowerShell** en la carpeta raíz del proyecto (`fredy_queen_soccer`):
   ```powershell
   cd "fredy_queen_soccer"
   ```

2. *(Opcional)* Ejecutar la batería completa de 39 pruebas automáticas:
   ```powershell
   .\mvnw.cmd test
   ```
   *Debe arrojar `BUILD SUCCESS` (0 failures, 0 errors).*

3. **Iniciar el Servidor Spring Boot:**
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. Espera unos segundos hasta observar el mensaje de confirmación en consola:
   ```text
   Started FredyQueenSoccerApplication in X.XXX seconds (process running for ...)
   ```

5. Abre tu navegador web favorito e ingresa a:
   - **Página de Inicio (Pública):** [http://localhost:8081](http://localhost:8081)
   - **Iniciar Sesión:** [http://localhost:8081/login](http://localhost:8081/login)
   - **Catálogo de Canchas:** [http://localhost:8081/courts](http://localhost:8081/courts)

---

## 9. Reglas de Negocio Implementadas

- **Validación Estricta de Documento y Teléfono:**
  - El DNI exige exactamente 8 dígitos numéricos sin letras ni caracteres especiales (`^\d{8}$`).
  - El número de celular peruano exige 9 dígitos que comiencen obligatoriamente con el número 9 (`^9\d{8}$`).
  - Nombres y Apellidos solo admiten letras, tildes, diéresis y espacios (`^[A-Za-zÁÉÍÓÚáéíóúÑñÜü\s]+$`).
  - El Apodo (Username) admite entre 4 y 30 caracteres alfanuméricos, puntos y guiones sin espacios.
- **Ciclo de Vida de Reservas:**
  - `PENDIENTE` $\rightarrow$ `CONFIRMADO` $\rightarrow$ o `CANCELADO`.
- **Menú de Usuario Contextual y Seguro:**
  - En selección de rol (`/select-role`): solo muestra **Cerrar Sesión**.
  - En entorno Desarrollador: solo muestra **Cambiar de rol** y **Cerrar Sesión**.
  - En entorno Administrador: muestra **Cambiar de rol** y **Cerrar Sesión**.
  - En entorno Cliente: muestra **Mi Perfil**, **Mis Reservas**, **Cambiar de rol** y **Cerrar Sesión**.
