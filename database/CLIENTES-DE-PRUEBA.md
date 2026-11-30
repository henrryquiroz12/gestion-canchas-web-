# Carga de un millón de clientes

Carga ejecutada y verificada el 11 de noviembre de 2026 en `canchas_web`:

| Comprobación | Resultado |
| --- | ---: |
| Clientes nuevos | 1.000.000 |
| DNI únicos | 1.000.000 |
| Correos únicos | 1.000.000 |
| Usuarios únicos | 1.000.000 |
| Apodos únicos | 1.000.000 |
| Registros con campos validados | 1.000.000 |
| Cuentas con exclusivamente rol Cliente | 1.000.000 |

Se conservó la cuenta administradora existente. La inserción tomó aproximadamente
84 segundos, más la verificación final. Las dos pruebas del proyecto para conteo,
consulta y visualización paginada de un millón de clientes finalizaron correctamente.

`SeedClients.java` carga explícitamente 1.000.000 de cuentas sintéticas mediante
JDBC, en transacciones de 2.000 clientes. No se ejecuta al arrancar la aplicación.
Conserva las cuentas existentes y registra cada persona, su usuario y exclusivamente
el rol `ROLE_CLIENTE` dentro de la misma transacción.

Cada persona tiene un nombre, apellido paterno, apellido materno, DNI único de ocho
dígitos, correo único de prueba, celular de nueve dígitos iniciado en 9, dirección,
género, departamento, provincia y fecha de registro. Los usuarios y apodos mezclan
letras, números y símbolos `_` o `.`, con un sufijo único para evitar colisiones.
Los teléfonos y DNI son datos sintéticos con formato válido; no se verifica su
correspondencia con identidades reales. Los correos terminan en `.example.invalid`.

Las cuentas están activas y tienen contraseña BCrypt. La contraseña se genera
aleatoriamente durante la carga y se descarta; no existe una contraseña de prueba
pública compartida para iniciar sesión con estas cuentas.

## Ejecución desde la raíz del proyecto

Requiere Java 25, MySQL y las dependencias Maven indicadas en `SeedClients.ps1`.
Usa las variables `FQS_DB_HOST`, `FQS_DB_PORT`, `FQS_DB_NAME`, `FQS_DB_USERNAME` y
`FQS_DB_PASSWORD`, con los mismos valores predeterminados de la aplicación.

Consultar cantidades sin modificar datos:

```powershell
.\database\SeedClients.ps1
```

Ejecutar o reanudar la carga registrada:

```powershell
.\database\SeedClients.ps1 -Execute -RunId b7k9m2x4 -DniStart 10000000
```

Identificador de carga: `b7k9m2x4`. Rango de DNI: `10000000`–`10999999`.
Dominio de correo: `seed-b7k9m2x4.example.invalid`.

Repetir el mismo comando reanuda los lotes pendientes o verifica la carga completa;
no agrega otro millón. Para crear una carga independiente se debe elegir otro
identificador de ocho letras/números y otro rango de DNI libre. Se rechaza el rango
si ya contiene personas ajenas a esa carga.

Al finalizar se comprueban las cantidades, la unicidad de DNI, correos, usuarios y
apodos, los campos requeridos y que las nuevas cuentas tengan solo el rol Cliente.
