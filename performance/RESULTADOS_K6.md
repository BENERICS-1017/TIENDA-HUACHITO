# HUACHITO | Disponibilidad con Grafana k6

El laboratorio ejecuta el método real de [GeneralController](../apistore/src/main/java/com/epiis/apistore/controller/GeneralController.java) en un servidor HTTP del JDK con hilos virtuales, en la misma máquina que k6. El adaptador proporciona la ruta y serializa el estado. **No mide la aplicación completa**: no arranca Spring Boot, proxy, autenticación, MariaDB ni Docker. UP no comprueba dependencias ni demuestra capacidad para 250 ventas simultáneas.

## Ejecuciones reales

Hora de finalización UTC. Cada fila corresponde a un [resumen JSON](./resultados/). Duración efectiva en segundos, latencias en milisegundos.

<!-- filas-k6 -->

| Fecha UTC | Escenario | Endpoint | VUs | s | Solicitudes | Solicitudes/s | Media ms | p95 ms | Errores | Checks aprobados | Thresholds |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---|
| 2026-12-22 23:11:49 | salud_10 | GET /api/health | 10 | 15.61 | 150 | 9.61 | 9.927 | 33.426 | 0.0000% | 100.0000% | PASA |
| 2026-12-22 23:13:59 | salud_50 | GET /api/health | 50 | 15.07 | 750 | 49.78 | 2.625 | 10.612 | 0.0000% | 100.0000% | PASA |
| 2026-12-22 23:14:15 | salud_100 | GET /api/health | 100 | 15.09 | 1500 | 99.39 | 2.764 | 17.403 | 0.0000% | 100.0000% | PASA |
| 2026-12-22 23:14:30 | salud_150 | GET /api/health | 150 | 15.08 | 2250 | 149.21 | 2.363 | 21.117 | 0.0000% | 100.0000% | PASA |
| 2026-12-22 23:14:46 | salud_200 | GET /api/health | 200 | 15.10 | 3000 | 198.69 | 1.139 | 3.701 | 0.0000% | 100.0000% | PASA |
| 2026-12-22 23:15:02 | salud_250 | GET /api/health | 250 | 15.38 | 3750 | 243.85 | 5.105 | 39.660 | 0.0000% | 100.0000% | PASA |
| 2026-12-22 23:18:57 | salud_250 | GET /api/health | 250 | 15.12 | 3750 | 248.03 | 2.673 | 23.144 | 0.0000% | 100.0000% | PASA |
| 2026-12-22 23:21:50 | salud_250 | GET /api/health | 250 | 15.19 | 3750 | 246.81 | 1.078 | 3.141 | 0.0000% | 100.0000% | PASA |

<!-- filas-k6 -->

## Reproducción desde PowerShell

Desde la raíz del repositorio, con JDK 25 (java y javac), k6 2.4.0 y spring-web 7.0.6 en el repositorio Maven local. Si falta el JAR, ejecutar `mvn dependency:get "-Dartifact=org.springframework:spring-web:7.0.6"` antes de la prueba.

```powershell
# Solo la demostración final
$env:BASE_URL = 'http://127.0.0.1:51876'
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\performance\ejecutar-k6.ps1 -Vus 250

# Serie completa, en orden y sin solapamiento
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\performance\ejecutar-k6.ps1

# Regenerar la tabla sin repetir la carga
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\performance\actualizar-tabla.ps1
```

Usar solo el lanzador: acepta 127.0.0.1 y puertos 50000–59999. Compila únicamente el controlador y el adaptador, inicia un proceso temporal y verifica HTTP 200, UP e identificador de instancia antes de cada nivel. El sondeo no cuenta en k6. No sigue redirecciones. Al terminar cierra su servidor. Cada ejecución imprime las métricas y guarda un archivo nuevo sin cabeceras ni credenciales.

## Cómo explicar la prueba

- Cada nivel mantiene VUs constantes durante 15 s, con hasta 4 s para terminar iteraciones. Cada VU hace un GET, espera la respuesta (máximo 2 s) y descansa 1 s. VUs no equivale a solicitudes por segundo.
- Comparar solicitudes/s y p95 al subir la concurrencia. El p95 indica el tiempo que no supera el 95 % de las solicitudes; la media puede ocultar respuestas lentas. El tiempo HTTP de k6 no incluye establecer la conexión.
- PASA exige p95 ≤ 500 ms, cero errores HTTP, 100 % de checks (200 y cuerpo UP del laboratorio) y al menos tantas solicitudes como VUs. Son criterios de esta práctica, no un SLA de producción. El JSON conserva los valores sin redondear y el estado de cada regla. Un fallo de umbral deja evidencia y el lanzador devuelve error.
- Son muestras breves con recursos compartidos entre cliente y servidor. Repetir en condiciones comparables antes de inferir tendencias.

## Revisión de pruebas anteriores (sin ejecutar)

Smoke usa GET de salud con 10 VUs durante 30 s; productos busca con token, 10 VUs y 30 s. Ventas y pagos hacen POST autenticados con dos VUs y una iteración por usuario. Ventas comprueba respuesta y tiempo, no que exactamente una venta sea aceptada. Ninguna de esas pruebas forma parte de esta serie.
