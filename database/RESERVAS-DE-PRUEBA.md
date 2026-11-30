# Carga de 500.000 reservas históricas

Identificador de carga: `rs500k01`. Base de datos: `canchas_web`.

Se generan **500.000 reservas nuevas** usando 500.000 clientes existentes y las 10 canchas actuales. Se conservan las 8 reservas anteriores. La distribución es 400.000 `COMPLETADO` y 100.000 `CANCELADO`; no se crean reservas pendientes o confirmadas ni se ocupan horarios futuros.

La carga abarca del **22 de octubre de 2018 al 10 de noviembre de 2026**, con turnos de una hora entre las 07:00 y las 00:00. Cada combinación de cancha, fecha y hora es distinta. Los precios base y recargos se toman de la configuración al preparar la carga y se conservan como valores aplicados en cada reserva. Estos registros son datos sintéticos de prueba, no transacciones reales ni comprobantes de pago.

El generador `SeedReservations.java` utiliza JDBC, lotes de 2.000 registros y transacciones con puntos de reanudación. No se ejecuta al arrancar la aplicación. No desactiva las claves foráneas ni las restricciones de la tabla.

Desde la raíz del proyecto:

```powershell
# Consultar la base sin insertar datos
.\database\SeedReservations.ps1

# Reanudar esta carga o verificarla si ya terminó; no genera otras 500.000
.\database\SeedReservations.ps1 -Execute -RunId rs500k01

# Solo verificar esta carga
.\database\SeedReservations.ps1 -Verify -RunId rs500k01
```

Usa las variables de conexión existentes `FQS_DB_HOST`, `FQS_DB_PORT`, `FQS_DB_NAME`, `FQS_DB_USERNAME` y `FQS_DB_PASSWORD`.

Las tablas auxiliares `fqs_seed_reservation_runs` y `fqs_seed_reservation_batches` identifican los lotes insertados y su avance. El identificador de ejecución evita duplicar la carga al repetir el comando. Usar otro identificador crea deliberadamente otra carga independiente.

La verificación comprueba la cantidad registrada, los estados históricos, la relación con cuentas de cliente, los importes, la duración de los turnos, la ausencia de horarios duplicados y la conservación de las reservas originales. El registro de esta ejecución está en `seed-reservations-rs500k01.log`.
