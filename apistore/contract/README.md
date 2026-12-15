# Contrato OpenAPI

Springdoc publica la especificación JSON en `http://127.0.0.1:8088/api/api-docs` y Swagger UI en
`http://127.0.0.1:8088/api/docs`. La documentación se puede consultar sin iniciar sesión; las
operaciones de negocio siguen requiriendo un token Bearer con rol `ADMIN` o `SELLER`.

## Búsqueda dinámica de productos

`GET /api/product/search` admite `text`, `category`, `minPrice`, `maxPrice`, `inStock`, `page` y
`size`. Por ejemplo:

```text
/api/product/search?text=arroz&category=Abarrotes&minPrice=1&maxPrice=20&inStock=true&page=0&size=20
```

La respuesta envuelve una página con `items`, `page`, `size`, `totalElements` y `totalPages`.
Angular genera sus tipos desde la especificación con `npm run openapi:types` y consume el contrato
tipado mediante `StoreApiService.searchProducts`. El generador requiere que el backend esté activo
en `127.0.0.1:8088`.

La consulta se implementa en `ProductSearchRepositoryImpl`: Criteria API construye la consulta y
los `Predicate` añaden solo los filtros recibidos. El controller delega al servicio de productos y
el servicio solicita la página al repositorio JPA.

## Demostración para la exposición

1. Explicar las capas con el flujo `ProductController` → `BusinessStore` → `ProductService` →
   `RepositoryProduct` → MariaDB.
2. Abrir Swagger UI, autorizarse con un token Bearer y ejecutar `GET /product/search` primero sin
   filtros y luego combinando texto, categoría, precio y stock.
3. Mostrar que la respuesta incluye la página y el total de coincidencias; indicar que `page`
   empieza en cero y `size` está limitado a 100.
4. Abrir Productos en Angular, repetir los filtros y explicar que el tipo de la consulta se genera
   desde OpenAPI con `npm run openapi:types`.
5. Señalar `ProductSearchRepositoryImpl` y explicar que Criteria crea la consulta, mientras que
   cada `Predicate` representa una condición opcional combinada con las demás.
