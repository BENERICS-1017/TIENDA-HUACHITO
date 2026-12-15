# Verificación de la entrega

- Se inspeccionó el RAR de referencia: estructura y archivos fuente/configuración seleccionados.
- Se comprobó sintaxis mediante transpilación TypeScript (no compilación Angular ni comprobación de tipos con dependencias).
- Se compiló con Java 21 el helper AppTime y ResponseGeneric, independientes de Spring.
- Se comprobó sintaxis del script de inicialización SQL, JSON de configuración, POM XML, YAML principal y coherencia de dependencias con package-lock.
- NO se ejecutó el build completo, Docker, Keycloak, MariaDB ni pruebas de integración: faltan Docker, JDK 25 y acceso a dependencias en este entorno.
- La instalación es una propuesta MVP que debe validarse en Windows antes de registrar datos reales.
