-- ============================================================
-- 100 reservas PENDIENTE de prueba (turnos futuros)
-- Requiere los clientes de prueba de la corrida rwcli100 (SeedRailway.ps1).
--   - Fechas: de mañana a +10 días (hora de Lima), 10 turnos por día.
--   - Cada turno usa una cancha distinta; horas entre 09:00 y 22:00.
--   - Precio = precio de la cancha + recargo si hora_inicio >= hora_inicio_iluminacion.
--   - Se omiten turnos ya ocupados (PENDIENTE/CONFIRMADO), bloqueados,
--     de canchas no disponibles o de días cerrados / fuera de horario.
--   - Solo inserta si aún no existen reservas pendientes futuras de clientes de prueba
--     (repetirlo no duplica).
-- ============================================================

SET @hoy_lima := DATE(CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '-05:00'));
SET @ahora_lima := CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '-05:00');

START TRANSACTION;

INSERT INTO alquileres (cliente_id, cancha_id, fecha_alquiler, hora_inicio, hora_fin, estado, metodo_pago,
                        precio_base_aplicado, recargo_iluminacion_aplicado, monto_total, fecha_creacion)
WITH RECURSIVE seq (n) AS (
    SELECT 0 UNION ALL SELECT n + 1 FROM seq WHERE n < 99
),
clientes AS (
    SELECT u.id, ROW_NUMBER() OVER (ORDER BY u.id) AS rn
    FROM usuarios u JOIN personas p ON p.id = u.persona_id
    WHERE p.email LIKE '%@seed-rwcli100.example.invalid'
),
total AS (SELECT COUNT(*) AS c FROM clientes),
turnos AS (
    SELECT s.n,
           DATE_ADD(@hoy_lima, INTERVAL (s.n DIV 10) + 1 DAY)  AS fecha,
           (s.n MOD 10) + 1                                     AS cancha_id,
           MAKETIME(9 + ((s.n * 7) MOD 14), 0, 0)               AS inicio,
           ELT((s.n MOD 5) + 1, 'YAPE', 'EFECTIVO', 'PLIN', 'TARJETA', 'TRANSFERENCIA') AS pago
    FROM seq s
)
SELECT cl.id, t.cancha_id, t.fecha, t.inicio, ADDTIME(t.inicio, '01:00:00'), 'PENDIENTE', t.pago,
       c.precio_hora,
       IF(t.inicio >= cfg.hora_inicio_iluminacion, cfg.recargo_iluminacion, 0),
       c.precio_hora + IF(t.inicio >= cfg.hora_inicio_iluminacion, cfg.recargo_iluminacion, 0),
       DATE_SUB(@ahora_lima, INTERVAL (t.n MOD 48) HOUR)
FROM turnos t
CROSS JOIN total tt
JOIN clientes cl ON cl.rn = ((t.n * 997) MOD tt.c) + 1
JOIN canchas c   ON c.id = t.cancha_id AND c.disponible = 1
CROSS JOIN configuracion_negocio cfg
LEFT JOIN horario_operacion_dia h ON h.fecha = t.fecha
WHERE tt.c > 0
  -- horario del día (excepción o valores por defecto; cierre 00:00 = medianoche)
  AND COALESCE(h.cerrado, 0) = 0
  AND t.inicio >= COALESCE(h.hora_apertura, cfg.hora_apertura_default)
  AND (COALESCE(h.hora_cierre, cfg.hora_cierre_default) = '00:00:00'
       OR ADDTIME(t.inicio, '01:00:00') <= COALESCE(h.hora_cierre, cfg.hora_cierre_default))
  AND NOT EXISTS (SELECT 1 FROM alquileres a
                  WHERE a.cancha_id = t.cancha_id AND a.fecha_alquiler = t.fecha AND a.hora_inicio = t.inicio
                    AND a.estado IN ('PENDIENTE', 'CONFIRMADO'))
  AND NOT EXISTS (SELECT 1 FROM bloqueo_cancha b
                  WHERE b.cancha_id = t.cancha_id AND b.fecha = t.fecha AND b.hora_inicio = t.inicio AND b.activo = 1)
  AND NOT EXISTS (SELECT 1 FROM alquileres a
                  JOIN usuarios u ON u.id = a.cliente_id JOIN personas p ON p.id = u.persona_id
                  WHERE a.estado = 'PENDIENTE' AND a.fecha_alquiler > @hoy_lima
                    AND p.email LIKE '%.example.invalid');

SELECT ROW_COUNT() AS reservas_pendientes_insertadas;

COMMIT;

-- Verificación: ~100 filas, todas futuras, sin solapamientos
SELECT COUNT(*) AS pendientes_prueba, MIN(a.fecha_alquiler) AS desde, MAX(a.fecha_alquiler) AS hasta,
       SUM(a.monto_total = a.precio_base_aplicado + a.recargo_iluminacion_aplicado) AS montos_ok
FROM alquileres a
JOIN usuarios u ON u.id = a.cliente_id JOIN personas p ON p.id = u.persona_id
WHERE a.estado = 'PENDIENTE' AND a.fecha_alquiler > @hoy_lima AND p.email LIKE '%.example.invalid';
