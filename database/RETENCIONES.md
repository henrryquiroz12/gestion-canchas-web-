# Retención temporal de horarios

Al continuar desde un horario disponible sin iniciar sesión, el servidor retiene ese turno antes de abrir el registro. La selección pertenece a la sesión y sobrevive al cambio de identificador de sesión durante el login. Registro e inicio de sesión conservan el plazo original.

El plazo inicial es **15 minutos**. Se configura con `FQS_RESERVATION_HOLD_MINUTES` o `fqs.reservation-hold.minutes` en `web/src/main/resources/application.properties`. El valor debe ser mayor que cero. Si el turno empieza antes, la retención vence al empezar el turno.

`retenciones_horario` conserva una fila por sesión. El script aditivo `web/src/main/resources/db/retenciones-horario.sql` se ejecuta antes de la validación del esquema de Hibernate y utiliza `CREATE TABLE IF NOT EXISTS`. Requiere el esquema original y permiso para crear esa tabla. Si las migraciones se administran externamente, ejecutar ese script antes de desplegar y configurar `spring.sql.init.mode=never`.

La expiración se aplica en cada consulta y escritura usando el reloj del servidor; no depende de tener abierta la página ni de ejecutar una tarea periódica. El contador se sincroniza con el servidor. Recargar o repetir el inicio del mismo flujo no amplía el plazo.

Retenciones, reservas y bloqueos administrativos toman el mismo bloqueo de fila de cancha. Las escrituras de disponibilidad usan lecturas confirmadas para ver al ganador de una solicitud simultánea. Una sesión tiene como máximo una retención activa. La confirmación consume la retención y crea una reserva `PENDIENTE` en una sola transacción; repetirla con el mismo token y cuenta devuelve esa misma reserva. Si falla la validación, la transacción no consume la retención.

La cancelación libera solo la retención de esa sesión. Una reserva ya creada se cancela mediante el flujo de reservas existente. No se eliminan ni modifican las reservas históricas.

Pruebas principales desde `web`:

```text
mvnw.cmd -Dtest=ReservationHoldFlowTest,BusinessRulesTest,ReservationServiceIntegrationTest test
node --test src/test/js/reservation-hold.test.cjs src/test/js/registro-wizard.test.cjs
```

`ReservationHoldFlowTest` utiliza dos sesiones HTTP independientes y una base de datos MySQL real. Verifica registro, login con cambio de ID de sesión, cancelación, expiración, recarga sin renovación, confirmación simultánea, competencia con reservas directas, límite por sesión y bloqueos administrativos. Sus registros de prueba se eliminan al finalizar.
