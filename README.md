# Sistema de Gestión de Tienda Multiproducto — MVP 0.1

Proyecto académico y prototipo de implementación local. Referencia: `Desarrollo de Software 2.rar` (Angular 21.2 / PrimeNG 21.1.7, Java 25 / Spring Boot 4.0.5, MariaDB 11.8, Keycloak 26.4.2, Docker y Nginx). Código nuevo para la tienda, no copia de denuncias. Conserva separación controller/business/dto/entity/repository/security y respuestas type/listMessage/data. Se usa JPA para lectura de productos/clientes y JdbcTemplate para operaciones transaccionales y reportes. El frontend usa componentes standalone, PrimeNG y CSS responsive; no es una copia visual ni una generación OpenAPI completa.

## Arquitectura del backend

Consulta el [mapa de arquitectura, integraciones y configuración](docs/ARQUITECTURA.md) para seguir una operación desde Angular hasta MariaDB.

Las rutas REST y permisos están en `controller/`; `BusinessStore` conserva una fachada compatible con los controladores y delega los casos de uso a servicios de productos, clientes, ventas, créditos e inventario/caja en `business/`. `StoreSupport` concentra validaciones y operaciones transaccionales compartidas. Las consultas y escrituras SQL usan operaciones con nombre en `repository/`; las lecturas del catálogo usan JPA. `dto/request/` y `dto/response/` definen los contratos de entrada y salida, incluidos historiales y reportes, conservando el JSON existente para no alterar los consumidores. La autenticación y autorización de roles se aplica mediante Spring Security y Keycloak.

El frontend organiza cada función en una página standalone (`pages/`) y usa Angular Router para las rutas `/sale`, `/product`, `/purchase`, `/credit`, `/inventory`, `/cash` y `/seller`. El componente raíz conserva la sesión y el estado compartido de las operaciones; los formularios y acciones de cada sección están aislados en su página.

## 1. Arrancar en Windows 11 (pruebas en laptop)

Requisitos: Docker Desktop con WSL2, virtualización habilitada y Compose moderno. Primera construcción requiere internet para imágenes y dependencias; luego se puede operar localmente sin internet con imágenes ya construidas. No usar datos reales todavía.

Descomprime el ZIP, abre PowerShell dentro de `SistemaTienda` y ejecuta:

```powershell
powershell -ExecutionPolicy Bypass -File .\setup.ps1
docker compose up -d --build
docker compose ps
docker compose logs -f keycloak backend
```

Cuando los servicios estén listos, abre `http://127.0.0.1:8088/auth/admin/` y entra con `storeadmin` y la clave `KC_ADMIN_PASSWORD` de `.env`. En la consola, selecciona **store-realm** (no master), Users > Create new user, crea `propietario`, verifica que Enabled esté activo, configura contraseña en Credentials (Temporary: Off), y asigna el rol **ADMIN** en Role mapping > Assign role > Filter by realm roles. Abre `http://127.0.0.1:8088/` y pulsa **Ingresar** para entrar.

La portada es pública; la aplicación y el alta de usuarios requieren autenticación. El panel se identifica como **Huachito**. Para crear vendedores, entra como administrador y usa **Vendedores**. Ingresa nombre, usuario, correo y una contraseña temporal de al menos 12 caracteres; el vendedor deberá cambiarla en su primer ingreso. El usuario nuevo recibe únicamente el rol **SELLER**. Para cambiar de vendedor, usa **Cambiar vendedor** y luego ingresa con la otra cuenta; por seguridad, cada vendedor conserva su propia sesión.

En ventas fiadas y en **Clientes y fiados**, busca por nombre o teléfono. Las sugerencias muestran un conjunto acotado de resultados; escribe más caracteres para precisar la búsqueda cuando haya muchos clientes.

En **Productos**, selecciona **Editar** para actualizar el precio y fijar el stock final. Si cambia el stock, indica el motivo: el backend registra la diferencia como un movimiento de inventario.

En **Productos**, al crear o editar un producto puedes cargar una imagen PNG/JPG de hasta 5 MB. Las fotos se guardan en el volumen persistente `product_images`; el catálogo de venta y la sección de más vendidos muestran miniaturas. El ranking suma las cantidades vendidas durante los últimos 30 días y solo muestra productos activos con stock disponible.

Para una base ya existente, realiza primero un respaldo y ejecuta una vez `apistore/dbscript/03-product-images.sql` sobre la base `store`. Las instalaciones nuevas ya crean la columna desde `db.sql`. `backup.ps1` respalda la base y también las imágenes del volumen.

El rol **ADMIN** incluye los permisos de Keycloak `manage-users`, `view-users`, `query-users` y `view-realm` del cliente integrado `realm-management`, necesarios para provisionar vendedores desde el backend. Se configuran como roles compuestos al importar un realm nuevo. Keycloak no actualiza automáticamente un realm que ya existía: en ese caso, agrega esos cuatro roles de cliente como roles asociados/compuestos del rol de realm **ADMIN** desde la consola de Keycloak antes de usar **Vendedores**.

Si la sesión no inicia, comprobar que el navegador usa exactamente `http://127.0.0.1:8088` y que Keycloak arrancó. El primer arranque puede tardar. `docker compose down` detiene sin borrar los datos. NO ejecutar `down -v` con datos reales. No subir `.env` ni certificados a Git. Los puertos de MariaDB, API y Keycloak no se publican directamente.

## 2. Acceso móvil local HTTPS (antes de datos reales)

1. Conectar laptop y Android a la misma red privada, p. ej. punto de acceso Android. Verificar IP con `ipconfig` y comunicación; si el hotspot no funciona sin datos móviles, usar router local. Reservar IP estable. Para pruebas desde móvil usar HTTPS: Keycloak JS con PKCE necesita un contexto seguro; HTTP sobre IP LAN no basta.
2. Generar una CA local y certificado para la IP real mediante mkcert (instalarlo de una fuente confiable); ejemplo IP `192.168.1.100`. `mkdir certs`; `mkcert -install`; `mkcert -cert-file certs/store.pem -key-file certs/store-key.pem 192.168.1.100`. Instalar **solo el certificado público de CA** en Android como certificado de confianza; jamás copiar la clave privada de la CA. Verificar que el navegador confía en el certificado. Sustituir IP de ejemplo por la real.
3. En Keycloak, desde `http://127.0.0.1:8088/auth/admin/`, cliente `store-angular`: agregar `https://192.168.1.100/` a Valid redirect URIs y Valid post logout redirect URIs, `https://192.168.1.100` a Web origins. Si todavía no se importó el realm, cambiar esos valores en `keycloak/store-realm-realm.json` antes del primer arranque. El realm ya importado no se sobrescribe automáticamente. Ajustar `.env`: `PUBLIC_URL=https://192.168.1.100`, `BIND_IP=192.168.1.100`. Detener y arrancar con el archivo adicional:

```powershell
docker compose down
docker compose -f docker-compose.yml -f docker-compose.lan.yml up -d --build
```

4. Permitir TCP 443 únicamente en el perfil privado y la subred local de la tienda en Firewall de Windows (no desactivar firewall). No publicar puertos en internet, ni UPnP/reenvío de puertos. Abrir `https://192.168.1.100/` tanto en laptop como celular. Si cambia la IP habrá que actualizar certificado, configuración y redirecciones. No aceptar advertencias de certificado. El modo LAN requiere Docker Compose 2.24.4+ para `!override`.
5. Desactivar datos móviles conservando Wi-Fi y verificar ventas/fiados; si falla, no declarar el modo sin internet validado. La laptop debe permanecer encendida y sin suspensión durante atención.

## 3. Prueba funcional con datos ficticios

Para presentar el proyecto, sigue el [recorrido de demostración](docs/DEMOSTRACION.md) con una instancia separada, cuentas ficticias y reportes preparados.

- Registrar producto Galleta, unidad, precio S/1, costo S/0.60, stock 50; Gaseosa S/3, costo S/2, stock 50.
- Registrar cliente de prueba y un producto con precio S/70, stock 2. Vender una unidad fiada; la deuda debe ser S/70 y el stock 1, sin ingreso en caja. En el celular registrar abono S/30 efectivo; saldo S/40, ingreso S/30, ventas del día S/70, sin cambio de stock. Probar otro pago de S/50: debe rechazar. Reintentar misma operación con identificador idéntico: no duplicar. Probar dos ventas concurrentes con stock 1. Probar desconexión y reintento.
- Registrar compra de productos y comprobar costo promedio ponderado, movimiento y egreso. Registrar venta por peso (0.833 kg a S/12 = S/10 redondeado), y comprobar stock. Registrar ajuste por merma. Consultar resumen de caja, separado por efectivo y transferencia.

## 4. Respaldo y límites

El [procedimiento de respaldo y recuperación](docs/RESPALDO.md) describe los archivos que se deben conservar y cómo verificar una restauración aislada.

`powershell -ExecutionPolicy Bypass -File .\backup.ps1` crea copia de ambas bases. Programar una tarea diaria y copiarla a medio externo cifrado, probar restauración en entorno separado. Configurar inicio automático de Docker Desktop, verificar arranque y disponibilidad al reiniciar Windows. Estos pasos no están automatizados ni verificados. Mantener credenciales protegidas. Para cambios de esquema futuros usar migraciones; el SQL inicial se ejecuta solo con volumen vacío.

MVP: catálogo, edición de precio y stock, compras al contado (proveedor como texto), ventas al contado/transferencia/fiado, clientes, abonos, historial, caja por día y utilidad bruta estimada. Variantes se registran como productos distintos; paquete/caja no tienen conversión automática; peso ingresado manualmente. No hay facturación SUNAT, balanza integrada, desactivación de productos desde UI, anulaciones contables, conciliación de caja inicial/final, importación de deuda anterior, ni manejo de compras a crédito. No hay modo offline del celular cuando se desconecta de la LAN. Son tareas pendientes antes del uso definitivo. Se debe validar precisión, seguridad, permisos, rendimiento y reglas con el propietario. No es software certificado para producción.

## 5. Pruebas y revisión

`docker compose build` compila ambos módulos. La [guía de verificación](docs/VERIFICACION.md) indica cómo ejecutar Vitest, JUnit y SonarQube y cómo separar las pruebas de carga de lectura de los escenarios de concurrencia con datos ficticios.
