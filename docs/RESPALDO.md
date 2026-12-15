# Respaldo y recuperación

## Qué se debe conservar

- El volcado SQL de `store` (operaciones de tienda) y `keycloak` (realm y usuarios).
- Las imágenes de productos del volumen `product_images`. La base guarda rutas, no los archivos de las fotos.
- Por separado, los valores de configuración y los materiales TLS necesarios para levantar el entorno. Guarda estas copias cifradas y con acceso restringido. No las adjuntes a evidencias ni commits.

El [script de respaldo](../backup.ps1) copia SQL e imágenes a `backups/` con la misma marca de tiempo. Ejecútalo desde el checkout que controla el despliegue y comprueba primero que `docker compose ps` apunta a la instancia esperada:

```powershell
.\backup.ps1
```

Comprueba que el SQL no esté vacío y que estén presentes las fotos si el catálogo ya las usa. Evita cambiar el catálogo o subir imágenes mientras se copia: el SQL y los archivos no se capturan en una sola transacción. Guarda una copia cifrada fuera del equipo. Una copia no se considera verificada hasta que se haya restaurado y comprobado.

## Ensayo de recuperación (solo en una instancia aislada)

1. Prepara otra máquina o VM con Docker, configuración propia y volúmenes nuevos. No montes volúmenes del sistema operativo de la tienda ni uses su misma base. Verifica el proyecto Compose, los contenedores y sus montajes antes de importar.
2. Levanta solo MariaDB **de la instancia de recuperación**. Copia el archivo SQL al contenedor aislado (por ejemplo, con `docker compose cp`) e impórtalo con el cliente `mariadb` dentro del contenedor y su credencial de restauración. El volcado selecciona las bases `store` y `keycloak`, no `store_test`; por eso no se debe importar en el Compose de concurrencia ni en el operativo.
3. Copia el contenido del respaldo de imágenes al volumen aislado con el directorio y permisos que espera el backend. Conserva nombres y subrutas. Usa un origen de prueba y verifica las redirecciones del cliente de Keycloak restaurado antes de abrir el frontend.
4. Arranca los servicios aislados. Comprueba inicio de sesión con los roles previstos, lectura de productos y fotos, existencias, una cuenta de fiado y el historial de caja. Compara con los valores esperados de la copia. Registra la fecha del respaldo, el resultado y el tiempo de recuperación, sin guardar datos personales.

Esto es un procedimiento de ensayo, no una autorización para reemplazar la base operativa. Si falla un paso, conserva la copia original y vuelve a ensayar con volúmenes aislados nuevos.
