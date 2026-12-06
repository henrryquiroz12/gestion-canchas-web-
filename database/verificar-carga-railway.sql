-- ============================================================
-- Verificación de la carga de prueba (SeedRailway.ps1)
--   Clientes: corrida rwcli100 -> correos c<n>@seed-rwcli100.example.invalid
--   Reservas: corrida rwres900k -> rangos de id en fqs_seed_reservation_batches
-- Solo lectura. Ejecutar en la base de Railway (o local) después de la carga.
-- Valor esperado al final de cada línea.
-- ============================================================

SET @dominio := '%@seed-rwcli100.example.invalid';
SET @corrida := 'rwres900k';

-- ------------------------------------------------------------
-- 1. CANTIDADES
-- ------------------------------------------------------------
SELECT COUNT(*) AS personas_prueba                                    -- 100000
FROM personas WHERE email LIKE @dominio;

SELECT COUNT(*) AS usuarios_prueba                                    -- 100000
FROM usuarios u JOIN personas p ON p.id = u.persona_id
WHERE p.email LIKE @dominio;

SELECT COUNT(*) AS roles_cliente_prueba                               -- 100000
FROM usuario_roles ur
JOIN roles r     ON r.id = ur.rol_id AND r.nombre = 'ROLE_CLIENTE'
JOIN usuarios u  ON u.id = ur.usuario_id
JOIN personas p  ON p.id = u.persona_id
WHERE p.email LIKE @dominio;

SELECT target_count, completed, first_date, end_exclusive, finished_at -- 900000 / 900000
FROM fqs_seed_reservation_runs WHERE run_id = @corrida;

SELECT COUNT(*) AS reservas_prueba                                    -- 900000
FROM fqs_seed_reservation_batches b
JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
WHERE b.run_id = @corrida;

-- Total de registros principales: 100000 + 900000 = 1000000
SELECT (SELECT COUNT(*) FROM personas WHERE email LIKE @dominio)
     + (SELECT COALESCE(SUM(row_count), 0) FROM fqs_seed_reservation_batches WHERE run_id = @corrida)
       AS registros_principales;

-- ------------------------------------------------------------
-- 2. UNICIDAD Y FORMATOS DE CLIENTES (cada columna = 100000)
-- ------------------------------------------------------------
SELECT COUNT(*)                   AS total,
       COUNT(DISTINCT p.dni)      AS dni_unicos,
       COUNT(DISTINCT p.email)    AS correos_unicos,
       COUNT(DISTINCT p.telefono) AS telefonos_unicos,
       COUNT(DISTINCT u.usuario)  AS usuarios_unicos,
       SUM(p.dni REGEXP '^[0-9]{8}$')                    AS dni_validos,
       SUM(p.telefono REGEXP '^9[0-9]{8}$')              AS telefonos_validos,
       SUM(u.usuario REGEXP '^[a-zA-Z0-9._]{4,30}$')     AS usuarios_validos,
       SUM(u.password LIKE '$2a$10$%' AND CHAR_LENGTH(u.password) = 60) AS hash_bcrypt,
       SUM(u.activo = 1)                                 AS activos
FROM personas p JOIN usuarios u ON u.persona_id = p.id
WHERE p.email LIKE @dominio;

-- Teléfonos de prueba que coinciden con personas reales            -- 0
SELECT COUNT(*) AS telefonos_compartidos
FROM personas s JOIN personas o ON o.telefono = s.telefono AND o.id <> s.id
WHERE s.email LIKE @dominio;

-- Clientes de prueba con un rol distinto de ROLE_CLIENTE           -- 0
SELECT COUNT(*) AS roles_extra
FROM usuario_roles ur
JOIN roles r    ON r.id = ur.rol_id AND r.nombre <> 'ROLE_CLIENTE'
JOIN usuarios u ON u.id = ur.usuario_id
JOIN personas p ON p.id = u.persona_id
WHERE p.email LIKE @dominio;

-- ------------------------------------------------------------
-- 3. FECHAS
-- ------------------------------------------------------------
-- Rango histórico; max_fecha debe ser anterior a hoy
SELECT MIN(a.fecha_alquiler) AS min_fecha, MAX(a.fecha_alquiler) AS max_fecha,
       SUM(a.fecha_alquiler >= CURDATE()) AS reservas_no_pasadas        -- 0
FROM fqs_seed_reservation_batches b
JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
WHERE b.run_id = @corrida;

-- Reservas creadas después de jugarse                               -- 0
SELECT COUNT(*) AS creacion_incoherente
FROM fqs_seed_reservation_batches b
JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
WHERE b.run_id = @corrida AND DATE(a.fecha_creacion) >= a.fecha_alquiler;

-- Clientes registrados después de su primera reserva                -- 0
SELECT COUNT(*) AS registro_posterior
FROM personas p
JOIN usuarios u ON u.persona_id = p.id
JOIN (SELECT cliente_id, DATE(MIN(fecha_creacion)) primera FROM alquileres GROUP BY cliente_id) f
  ON f.cliente_id = u.id
WHERE p.email LIKE @dominio AND p.fecha_registro > f.primera;

-- ------------------------------------------------------------
-- 4. ESTADOS, PAGOS, HORAS Y PRECIOS
-- ------------------------------------------------------------
-- Aproximadamente 80 % COMPLETADO y 20 % CANCELADO
SELECT a.estado, COUNT(*) AS cantidad,
       ROUND(100 * COUNT(*) / SUM(COUNT(*)) OVER (), 1) AS porcentaje
FROM fqs_seed_reservation_batches b
JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
WHERE b.run_id = @corrida
GROUP BY a.estado;

SELECT a.metodo_pago, COUNT(*) AS cantidad
FROM fqs_seed_reservation_batches b
JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
WHERE b.run_id = @corrida
GROUP BY a.metodo_pago;

-- Reservas que no cumplen horario, duración o precio                -- 0
SELECT COUNT(*) AS reservas_invalidas
FROM fqs_seed_reservation_batches b
JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
JOIN canchas c    ON c.id = a.cancha_id
CROSS JOIN configuracion_negocio cfg
WHERE b.run_id = @corrida AND NOT (
      a.hora_inicio >= cfg.hora_apertura_default
  AND MOD(TIME_TO_SEC(a.hora_fin) - TIME_TO_SEC(a.hora_inicio) + 86400, 86400) = 3600
  AND a.precio_base_aplicado = c.precio_hora
  AND a.recargo_iluminacion_aplicado = IF(a.hora_inicio >= cfg.hora_inicio_iluminacion, cfg.recargo_iluminacion, 0)
  AND a.monto_total = a.precio_base_aplicado + a.recargo_iluminacion_aplicado
  AND a.estado IN ('COMPLETADO', 'CANCELADO')
);

-- ------------------------------------------------------------
-- 5. RELACIONES Y SOLAPAMIENTOS
-- ------------------------------------------------------------
-- Reservas de prueba sobre cuentas que no son de prueba             -- 0
SELECT COUNT(*) AS en_cuentas_reales
FROM fqs_seed_reservation_batches b
JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
JOIN usuarios u   ON u.id = a.cliente_id
JOIN personas p   ON p.id = u.persona_id
WHERE b.run_id = @corrida AND p.email NOT LIKE '%.example.invalid';

-- Misma cancha, fecha y hora ocupada dos veces (toda la tabla,
-- solo estados que ocupan la cancha)                                -- 0
SELECT COUNT(*) AS solapamientos
FROM (SELECT cancha_id, fecha_alquiler, hora_inicio
      FROM alquileres
      WHERE estado IN ('PENDIENTE', 'CONFIRMADO', 'COMPLETADO')
      GROUP BY cancha_id, fecha_alquiler, hora_inicio
      HAVING COUNT(*) > 1) d;

-- Reservas por cliente (todos los clientes de prueba tienen alguna)
SELECT MIN(n) AS min_por_cliente, MAX(n) AS max_por_cliente, COUNT(*) AS clientes_con_reservas
FROM (SELECT a.cliente_id, COUNT(*) n
      FROM fqs_seed_reservation_batches b
      JOIN alquileres a ON a.id BETWEEN b.first_id AND b.last_id
      WHERE b.run_id = @corrida
      GROUP BY a.cliente_id) t;
