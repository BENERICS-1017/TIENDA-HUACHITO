# Arquitectura de HUACHITO

```mermaid
flowchart LR
    B["Navegador · Angular"] --> N["Nginx :8088"]
    N -->|"/api/"| A["API Spring Boot"]
    N -->|"/auth/"| K["Keycloak · store-realm"]
    A -->|"Valida JWT mediante JWKS"| K
    A -->|"JPA y JDBC"| M[("MariaDB · store")]
    K --> M2[("MariaDB · keycloak")]
    A --> I[("Volumen product_images")]
```

## Dónde seguir una operación

- **Frontend:** [rutas](../appstore/src/app/app.routes.ts) y [páginas](../appstore/src/app/pages/) para cada módulo; [estado compartido](../appstore/src/app/app.ts) para sesión, carrito, cuenta de fiado y reintentos. El [servicio HTTP](../appstore/src/app/service/store-api.service.ts) consume respuestas `type/listMessage/data` a través de `/api/`. El [interceptor](../appstore/src/app/service/auth.interceptor.ts) adjunta el JWT. Los [formatos de presentación](../appstore/src/app/shared/) no cambian los valores enviados a la API.
- **Backend:** bajo [com.epiis.apistore](../apistore/src/main/java/com/epiis/apistore/), `controller/` publica rutas; `dto/` define entradas y respuestas; `business/` valida y coordina los casos de uso, y `repository/` encapsula las lecturas y escrituras. `entity/` representa los modelos JPA de lectura y `security/` protege la API. El [esquema SQL](../apistore/dbscript/db.sql) se usa al inicializar un volumen vacío.

## Límites que se verifican durante la exposición

1. **Autenticación y roles.** [Keycloak](../keycloak/store-realm-realm.json) autentica con el cliente público `store-angular` y PKCE. La API comprueba el emisor y el JWT, y aplica permisos de `ADMIN` y `SELLER`. Ocultar una opción en Angular no sustituye el control del servidor.
2. **Confirmación y reintento.** Angular guarda una operación pendiente por vendedor y reenvía el mismo `operationId` cuando no recibió confirmación. En el backend, la transacción registra el identificador junto con los efectos de la operación. Un reintento confirmado no debe duplicar existencias, deuda ni caja.
3. **Fiados y caja.** La venta fiada registra deuda y baja existencias sin cobrar. El abono registra el ingreso en caja y disminuye la deuda, sin crear otra venta. La utilidad bruta estimada no equivale a ganancia neta.

## Configuración local

Para ejecutar el código y las pruebas: Java 25, Maven, Node 24 y npm. Para levantar la aplicación completa: Docker con Compose; en Windows, Docker Desktop con WSL2. Usa el [procedimiento de arranque](../README.md#1-arrancar-en-windows-11-pruebas-en-laptop).

Los nombres de variables están en [`.env.example`](../.env.example). `PUBLIC_URL` es el origen visible para el navegador y determina el emisor de Keycloak; `BIND_IP` limita la interfaz publicada. `DB_PASSWORD`, `DB_ROOT_PASSWORD` y `KC_DB_PASSWORD` corresponden a usuarios de base distintos; `KC_ADMIN_USERNAME` y `KC_ADMIN_PASSWORD` son del administrador de arranque de Keycloak. Conserva los valores reales en el entorno local, no en el repositorio. El modo LAN debe mantener el origen, el certificado y las redirecciones de Keycloak alineados.
