# Verificación técnica de HUACHITO

## Compilación y pruebas automatizadas

Ejecuta cada bloque desde su módulo. No hace falta levantar Keycloak ni MariaDB para estas suites.

| Módulo | Comandos | Evidencias generadas |
| --- | --- | --- |
| [Angular](../appstore/) | `npm ci`, `npm run test:coverage`, `npm run build` | Vitest en consola, `coverage/appstore/lcov.info` y `dist/appstore/` |
| [Spring Boot](../apistore/) | `mvn clean verify` con Java 25 | JUnit en `target/surefire-reports/`, JaCoCo en `target/site/jacoco/jacoco.xml` y JAR empaquetado en `target/` |

En PowerShell, si no puedes ejecutar el atajo `npm.ps1`, usa `npm.cmd` con los mismos argumentos. Las pruebas HTTP usan MockMvc con dependencias simuladas; las pruebas de persistencia verifican la URL de una base en memoria H2 antes de reinicializar su esquema. No redirijas ese perfil de prueba a MariaDB.

Para comprobar SonarQube local, genera primero estos reportes en el mismo checkout. Proporciona un `SONAR_TOKEN` válido con permiso de análisis para los proyectos, solo en el entorno del proceso. Desde [Angular](../appstore/), ejecuta `npm run sonar`; desde [Spring Boot](../apistore/), ejecuta `mvn org.sonarsource.scanner.maven:sonar-maven-plugin:sonar` después de `verify`. Consulta [frontend-appstore](http://localhost:9000/dashboard?id=frontend-appstore) y [backend-apistore](http://localhost:9000/dashboard?id=backend-apistore): espera a que se procese el análisis y revisa el Quality Gate, su condición exacta si falla y la cobertura global y de código nuevo por separado. La cobertura local de líneas no equivale a la métrica de SonarQube. No copies el token a comandos que queden en el historial ni a archivos del repositorio.

## k6: salud frente a catálogo autenticado

- [Salud](../performance/smoke-test.js) consulta `GET /api/health` sin JWT. Comprueba disponibilidad de la ruta, no permisos ni acceso al catálogo.
- [Productos](../performance/products-test.js) consulta `GET /api/product/search?page=0&size=10` con el JWT de un usuario de pruebas en `ACCESS_TOKEN`. Comprueba HTTP 200, respuesta exitosa, cero errores y un máximo de **3.000 ms** por solicitud. La configuración del archivo usa 10 VUs y 30 s; para un ensayo autorizado de 200 VUs, especifica `--vus 200` y registra la duración real, el equipo y el commit. Ejecuta la carga en una instancia de ensayo, no durante atención de tienda.

En la ejecución histórica comunicada para la exposición se reportaron **200 VUs, 5.895 solicitudes, máximo de 647,07 ms y cero errores HTTP**. El máximo reportado está por debajo de 3.000 ms. No se incluyó el reporte original de esa ejecución; no equivale a una repetición en este checkout ni a evidencia de ventas concurrentes.

## Concurrencia con escritura

1. Usa [docker-compose.test.yml](../docker-compose.test.yml), que expone solo el backend de pruebas en `127.0.0.1:8089`, con base `store_test` y sus propios volúmenes. La red externa permite consultar el Keycloak del despliegue local: para un ensayo usa una instancia de demostración y cuentas ficticias. Comprueba el Compose activo, el puerto y el origen del JWT antes de ejecutar. No apuntes los scripts al puerto 8088.
2. Prepara fixtures en `store_test`: los scripts requieren los identificadores fijos de producto y cliente que figuran en sus fuentes; los identificadores de operación también son fijos. Usa una base aislada nueva para repetir un escenario con esos identificadores y evitar que se trate como reintento. No borres datos de la tienda.
3. [Ventas](../performance/sales-concurrency-test.js): crea el producto con 10 unidades; dos solicitudes piden 7 cada una. Comprueba una venta aceptada, otra rechazada por stock y 3 unidades restantes. El script verifica respuesta y latencia, pero no declara por sí solo que los estados HTTP ni el stock final sean correctos.
4. [Abonos](../performance/payments-concurrency-test.js): simula una deuda inicial de S/ 70,00 para el cliente del fixture. Con dos abonos de S/ 30,00, comprueba ambos HTTP 200 y saldo S/ 10,00, con dos movimientos de caja. La comprobación del saldo y de los movimientos se hace aparte del umbral k6.

Guarda en evidencia el comando sin secretos, el commit, las métricas, los estados HTTP y el estado final comprobado. Las pruebas H2 validan las invariantes transaccionales; no sustituyen una medición concurrente contra MariaDB. Los escenarios de escritura de k6 no se ejecutan como parte de `mvn clean verify`.
