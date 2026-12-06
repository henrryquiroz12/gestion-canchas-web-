# Carga de un millón de registros de prueba en Railway

`SeedRailway.ps1` carga en la base MySQL de Railway:

| Datos | Cantidad | Generador | Identificador |
| --- | ---: | --- | --- |
| Clientes inventados (`personas` + `usuarios` + `usuario_roles` con `ROLE_CLIENTE`) | 100.000 (10 %) | `SeedClients.java` | `rwcli100` |
| Reservas pasadas inventadas (`alquileres`) | 900.000 (90 %) | `SeedReservations.java` | `rwres900k` |

Nada se borra ni se reemplaza: solo se insertan filas nuevas.

## Qué generan

**Clientes**

- DNI únicos y consecutivos del rango `10000000`–`10099999`. Antes de cargar,
  el script comprueba que nadie más use ese rango.
- Teléfono = `9` + DNI (por ejemplo, `910000123`): son únicos y cumplen
  `^9[0-9]{8}$`. También se comprueba antes que ese rango esté libre.
- Correo `c<n>@seed-rwcli100.example.invalid`. `.invalid` es un dominio
  reservado que nunca recibe correo, así que la recuperación de contraseña
  no puede escribir a nadie real. Por eso no se usan correos de gmail o hotmail.
- Usuario `<nombre>.<n>_rwcli100` (como mucho 24 caracteres). Cumple la regla
  de la aplicación `^[a-zA-Z0-9._]{4,30}$`.
- Contraseña: un hash BCrypt (`$2a$10$…`) de un valor aleatorio que se
  descarta. Nunca se guarda en texto plano y nadie puede iniciar sesión con
  estas cuentas.
- `fecha_registro` se ajusta al día en que el cliente creó su primera reserva.

**Reservas**

- Todas tienen `fecha_alquiler` anterior a hoy y terminan antes de la reserva
  más antigua que ya exista. Así no se cruzan con reservas reales.
- Cada cancha, fecha y hora se usa una sola vez: no hay solapamientos.
- Estado: 80 % `COMPLETADO` y 20 % `CANCELADO`. Los métodos de pago se reparten
  entre `EFECTIVO`, `YAPE`, `PLIN`, `TRANSFERENCIA` y `TARJETA`.
- Turnos de una hora dentro del horario de `configuracion_negocio`.
  `precio_base_aplicado` es el precio de la cancha y el recargo se aplica
  cuando `hora_inicio >= hora_inicio_iluminacion`, igual que en
  `BusinessConfigurationServiceImpl`.
- Con 10 canchas y 17 turnos al día, 900.000 reservas ocupan unos 14,5 años
  hacia atrás.
- Solo se asignan a clientes de prueba (correo `.example.invalid`).

**Seguridad y rendimiento**

- Lotes de 2.000 filas con `COMMIT` por lote: usa poca memoria y no mantiene
  bloqueos largos, así que la aplicación sigue funcionando durante la carga.
- Se puede reanudar: si se corta, repetir el comando continúa desde el último
  lote confirmado sin duplicar nada. Las reservas guardan su avance en
  `fqs_seed_reservation_runs` y `fqs_seed_reservation_batches`.
- Un bloqueo con nombre (`GET_LOCK`) impide que se ejecuten dos cargas a la vez.
- La conexión va cifrada (`sslMode=REQUIRED`) y la sesión no escribe el log
  binario, para no duplicar unos 275 MB en el volumen.
- Al terminar, cada generador verifica cantidades, unicidad, formatos y
  relaciones, y falla si algo no cuadra.

## Requisitos

- Java 25 (el script lo busca en `JAVA_HOME` y en `C:\Program Files`).
- Dependencias Maven del proyecto `web` ya descargadas (`mvn -f web/pom.xml dependency:resolve`).
- *TCP Proxy* activo en el servicio MySQL de Railway (*Settings → Networking*).
- Al menos 400 MB libres en el volumen de MySQL.

## Ejecución (desde la raíz del proyecto)

```powershell
# 1. Solo consulta: muestra cantidades, tamaño y configuración. No escribe nada.
.\database\SeedRailway.ps1

# 2. Carga (o reanudación). Tarda varios minutos según la conexión.
.\database\SeedRailway.ps1 -Execute
```

El script pide `MYSQL_PUBLIC_URL` (pestaña *Variables* del servicio MySQL en
Railway) sin mostrarla. No la guarda en disco y la borra del proceso al terminar.

La aplicación desplegada usa esa misma base, así que los datos aparecen en el
sitio en cuanto termina la carga; no hace falta volver a desplegar.

## Verificación

Ejecuta [`verificar-carga-railway.sql`](verificar-carga-railway.sql) en la base
de Railway (pestaña *Data* → *Query*, o con MySQL Workbench usando el TCP Proxy).
Cada consulta indica el resultado esperado: cantidades (100.000 / 900.000 /
1.000.000), unicidad, hash BCrypt, fechas pasadas, precios, estados,
relaciones y solapamientos (0).

## Parámetros opcionales

```powershell
.\database\SeedRailway.ps1 -Execute -ClientCount 100000 -ReservationCount 900000 `
    -ClientRunId rwcli100 -ReservationRunId rwres900k -DniStart 10000000
```

Los generadores también se pueden usar en local:
`SeedClients.java --execute <run> <dni inicial> [cantidad]` y
`SeedReservations.java --execute <run> [cantidad]`.
