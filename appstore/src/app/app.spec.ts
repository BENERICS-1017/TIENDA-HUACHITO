import { TestBed } from "@angular/core/testing";
import { HttpErrorResponse } from "@angular/common/http";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "./app";
import { CreditAccount, Customer, Product } from "./api/models";
import { KeycloakService } from "./service/keycloak.service";
import { StoreApiService } from "./service/store-api.service";
import { provideRouter } from "@angular/router";
import { appRoutes } from "./app.routes";

describe("App", () => {
  let app: App;
  let fixture: ReturnType<typeof TestBed.createComponent<App>>;
  let auth: {
    admin: boolean;
    name: string;
    init: ReturnType<typeof vi.fn>;
    logout: ReturnType<typeof vi.fn>;
  };
  let api: {
    get: ReturnType<typeof vi.fn>;
    post: ReturnType<typeof vi.fn>;
    uploadProductImage: ReturnType<typeof vi.fn>;
    searchProducts: ReturnType<typeof vi.fn>;
  };

  const product = (overrides: Partial<Product> = {}): Product => ({
    id: "p1",
    name: "Arroz",
    category: "Abarrotes",
    unit: "UNIT",
    barcode: "123",
    price: 4.25,
    cost: 3,
    stock: 10,
    active: true,
    imageUrl: null,
    ...overrides,
  });

  const customer = (overrides: Partial<Customer> = {}): Customer => ({
    id: "c1",
    name: "Ana",
    phone: null,
    balance: 0,
    active: true,
    ...overrides,
  });

  beforeEach(() => {
    localStorage.clear();
    auth = {
      admin: true,
      name: "test-user",
      init: vi.fn().mockResolvedValue(true),
      logout: vi.fn().mockResolvedValue(undefined),
    };
    api = {
      get: vi.fn().mockResolvedValue([]),
      post: vi.fn().mockResolvedValue(undefined),
      uploadProductImage: vi.fn().mockResolvedValue(undefined),
      searchProducts: vi.fn().mockResolvedValue({
        items: [],
        page: 0,
        size: 20,
        totalElements: 0,
        totalPages: 0,
      }),
    };
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter(appRoutes),
        { provide: KeycloakService, useValue: auth },
        { provide: StoreApiService, useValue: api },
      ],
    });
    fixture = TestBed.createComponent(App);
    app = fixture.componentInstance;
  });

  it("muestra el menú según el rol y filtra productos sin distinguir mayúsculas", () => {
    app.products = [
      product(),
      product({ id: "p2", name: "Leche", category: "Lácteos", barcode: null }),
    ];
    expect(app.menu.map(([key]) => key)).toEqual([
      "sale",
      "product",
      "purchase",
      "credit",
      "inventory",
      "cash",
      "seller",
    ]);

    app.query = "  LÁCT ";
    expect(app.visible.map((item) => item.name)).toEqual(["Leche"]);
    auth.admin = false;
    expect(app.menu.map(([key]) => key)).toEqual(["sale", "credit"]);
  });

  it("envía filtros de búsqueda dinámicos y muestra los resultados paginados", async () => {
    const resultPage = {
      items: [product()],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    };
    api.searchProducts.mockResolvedValue(resultPage);
    app.productSearchText = " arroz ";
    app.productSearchCategory = " Abarrotes ";
    app.productSearchMinPrice = 1;
    app.productSearchMaxPrice = 10;
    app.productSearchInStock = true;

    await app.searchProductCatalog();

    expect(api.searchProducts).toHaveBeenCalledWith({
      text: "arroz",
      category: "Abarrotes",
      minPrice: 1,
      maxPrice: 10,
      inStock: true,
      page: 0,
      size: 20,
    });
    expect(app.productSearchItems).toEqual(resultPage.items);
    expect(app.productSearchTotalElements).toBe(1);
    expect(app.productSearchTotalPages).toBe(1);
  });

  it("rechaza el rango de precios inválido sin consultar ni cambiar la página y acepta cero", async () => {
    app.productSearchPage = 1;
    app.productSearchTotalPages = 3;
    app.productSearchMinPrice = 10;
    app.productSearchMaxPrice = 5;
    await app.searchProductCatalog();
    await app.changeProductSearchPage(1);

    expect(app.productPriceRangeError).toContain("no puede superar");
    expect(app.productSearchPage).toBe(1);
    expect(api.searchProducts).not.toHaveBeenCalled();

    app.productSearchMinPrice = -1;
    await app.searchProductCatalog();
    expect(api.searchProducts).not.toHaveBeenCalled();

    app.productSearchMinPrice = 0;
    await app.searchProductCatalog();
    expect(api.searchProducts).toHaveBeenCalledWith(expect.objectContaining({
      minPrice: 0, maxPrice: 5, page: 0,
    }));
    expect(app.productPriceRangeError).toBe("");
  });

  it("busca clientes por nombre o teléfono y limita las sugerencias para el punto de venta", () => {
    app.customers = Array.from({ length: 40 }, (_, index) =>
      customer({
        id: `c${index}`,
        name: `Cliente ${index}`,
        phone: `987654${String(index).padStart(3, "0")}`,
      }),
    );
    app.customers[39].active = false;

    expect(app.saleCustomerMatches).toHaveLength(0);
    app.saleCustomerQuery = "987654";
    expect(app.saleCustomerMatches).toHaveLength(8);
    expect(app.saleCustomerMatches[0].name).toBe("Cliente 0");

    app.setCreditCustomerView("all");
    app.creditCustomerQuery = "CLIENTE";
    expect(app.creditCustomerMatches).toHaveLength(30);
    expect(app.creditCustomerMatches.some((item) => item.id === "c39")).toBe(
      false,
    );

    app.customerId = "c1";
    app.searchSaleCustomers("Cliente 2");
    expect(app.customerId).toBe("");

    app.customers = [
      customer({ id: "c41", name: "María Núñez", phone: "(987) 654-321" }),
    ];
    app.setCreditCustomerView("all");
    app.saleCustomerQuery = "maria";
    expect(app.saleCustomerMatches[0].name).toBe("María Núñez");
    app.creditCustomerQuery = "987654321";
    expect(app.creditCustomerMatches[0].id).toBe("c41");
  });

  it("muestra deudores por saldo y calcula el total pendiente", () => {
    app.customers = [
      customer({ id: "c1", name: "Sin deuda", balance: 0 }),
      customer({ id: "c2", name: "Ana", balance: 12.5 }),
      customer({ id: "c3", name: "Luis", balance: 4, active: false }),
      customer({ id: "c4", name: "María", balance: 7 }),
    ];

    expect(app.debtors.map((item) => item.id)).toEqual(["c2", "c4"]);
    expect(app.debtorsTotal).toBe(19.5);
    expect(app.creditCustomerMatches.map((item) => item.id)).toEqual([
      "c2",
      "c4",
    ]);

    app.creditCustomerQuery = "maria";
    expect(app.creditCustomerMatches.map((item) => item.id)).toEqual(["c4"]);
  });

  it("asigna abonos FIFO y prorratea el saldo de la compra parcialmente pagada", () => {
    app.credit = {
      customer: customer({ balance: 5 }),
      sales: [
        {
          id: "s1",
          customer_id: "c1",
          method: "CREDIT",
          total: 10,
          actor: "vendedor",
          created_at: "2026-12-01T10:00:00",
        },
        {
          id: "s2",
          customer_id: "c1",
          method: "CREDIT",
          total: 7,
          actor: "vendedor",
          created_at: "2026-12-02T10:00:00",
        },
      ],
      details: [
        {
          id: "d1",
          sale_id: "s1",
          product_id: "p1",
          name: "Arroz",
          unit: "KG",
          imageUrl: null,
          quantity: 1,
          price: 6,
          cost: 4,
          subtotal: 6,
        },
        {
          id: "d2",
          sale_id: "s1",
          product_id: "p2",
          name: "Leche",
          unit: "UNIT",
          imageUrl: null,
          quantity: 1,
          price: 4,
          cost: 3,
          subtotal: 4,
        },
        {
          id: "d3",
          sale_id: "s2",
          product_id: "p3",
          name: "Pan",
          unit: "UNIT",
          imageUrl: "/api/product-images/pan.png",
          quantity: 1,
          price: 7,
          cost: 5,
          subtotal: 7,
        },
      ],
      payments: [
        {
          id: "pay1",
          customer_id: "c1",
          amount: 12,
          method: "CASH",
          remaining: 5,
          actor: "vendedor",
          created_at: "2026-12-03T10:00:00",
        },
      ],
    };

    expect(app.pendingCreditPurchases).toHaveLength(1);
    expect(app.pendingCreditPurchases[0].sale.id).toBe("s2");
    expect(app.pendingCreditPurchases[0].due).toBe(5);
    expect(app.pendingCreditPurchases[0].items).toEqual([
      { detail: app.credit.details[2], due: 5 },
    ]);
    expect(app.creditAllocationMatchesBalance).toBe(true);
  });

  it("no aplica un abono a una compra registrada después de ese pago", () => {
    app.credit = {
      customer: customer({ balance: 9 }),
      sales: [
        {
          id: "s1",
          customer_id: "c1",
          method: "CREDIT",
          total: 5,
          actor: "vendedor",
          created_at: "2026-12-02T10:00:00",
        },
        {
          id: "s2",
          customer_id: "c1",
          method: "CREDIT",
          total: 4,
          actor: "vendedor",
          created_at: "2026-12-03T10:00:00",
        },
      ],
      details: [],
      payments: [
        {
          id: "pay1",
          customer_id: "c1",
          amount: 5,
          method: "CASH",
          remaining: 0,
          actor: "vendedor",
          created_at: "2026-12-01T10:00:00",
        },
      ],
    };

    expect(app.pendingCreditPurchases.map((purchase) => purchase.due)).toEqual([
      4, 5,
    ]);
    expect(app.creditAllocationMatchesBalance).toBe(true);
  });

  it("permite saltar al contenido principal de la portada y del módulo activo", async () => {
    fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;
    const shortcut = host.querySelector<HTMLAnchorElement>(".skip-link")!;
    expect(host.firstElementChild).toBe(shortcut);
    shortcut.focus();
    expect(document.activeElement).toBe(shortcut);
    shortcut.click();
    expect(document.activeElement).toBe(host.querySelector("#main-content"));

    await app.enter();
    await app.switch("credit");
    fixture.detectChanges();
    shortcut.focus();
    shortcut.click();
    expect(document.activeElement).toBe(host.querySelector("#main-content"));
    expect(app.router.url).toBe("/credit");
  });

  it("muestra la portada pública y solo inicia sesión al elegir ingresar", async () => {
    fixture.detectChanges();
    expect(
    String(fixture.nativeElement.textContent).toLowerCase()
    ).toContain("huachito, tu tienda bajo control.");
    expect(auth.init).not.toHaveBeenCalled();

    await app.enter();
    fixture.detectChanges();

    expect(auth.init).toHaveBeenCalledOnce();
    expect(fixture.nativeElement.textContent).toContain("Venta rápida");
  });

  it("crea vendedores desde la pantalla de administración", async () => {
    app.seller = {
      name: "Vendedor Uno",
      username: "vendedor1",
      email: "vendedor@example.com",
      password: "TemporaryPass123",
    };

    await app.createSeller();

    expect(api.post).toHaveBeenCalledWith("admin/users/seller", {
      name: "Vendedor Uno",
      username: "vendedor1",
      email: "vendedor@example.com",
      password: "TemporaryPass123",
    });
    expect(app.seller.password).toBe("");
    expect(app.notice).toContain("cambiar la contraseña");
  });

  it("calcula totales, agrega unidades y cantidades por peso, y elimina líneas", () => {
    const unitProduct = product();
    const weightProduct = product({ id: "p2", unit: "KG", price: 12 });
    app.products = [unitProduct, weightProduct];
    app.add(unitProduct);
    app.add(unitProduct);
    app.add(weightProduct);
    app.add(weightProduct);

    expect(app.cart).toEqual([
      { productId: "p1", quantity: 2 },
      { productId: "p2", quantity: 1 },
    ]);
    expect(app.total).toBe(20.5);

    app.remove(0);
    expect(app.cart).toEqual([{ productId: "p2", quantity: 1 }]);
  });

  it("agrega el producto escaneado, limpia el código y notifica códigos desconocidos", () => {
    app.products = [product()];
    app.barcode = " 123 ";
    app.scan();
    expect(app.cart).toEqual([{ productId: "p1", quantity: 1 }]);
    expect(app.barcode).toBe("");

    app.barcode = "missing";
    app.scan();
    expect(app.error).toBe("Código no encontrado.");
    expect(app.barcode).toBe("");
  });

  it("actualiza catálogo y muestra mensajes de error del servidor", async () => {
    api.get
      .mockResolvedValueOnce([product()])
      .mockResolvedValueOnce([customer()])
      .mockResolvedValueOnce([
        {
          id: "p1",
          name: "Arroz",
          category: "Abarrotes",
          unit: "UNIT",
          price: 4.25,
          stock: 10,
          quantitySold: 20,
          imageUrl: null,
        },
      ]);
    await app.refresh();

    expect(app.products).toEqual([product()]);
    expect(app.customers).toEqual([customer()]);
    expect(app.topProducts[0].quantitySold).toBe(20);
    expect(api.get).toHaveBeenNthCalledWith(1, "product/getall");
    expect(api.get).toHaveBeenNthCalledWith(2, "customer/getall");
    expect(api.get).toHaveBeenNthCalledWith(3, "sale/top-products");
    expect(
      app.message({ error: { listMessage: ["Error", "validación"] } }),
    ).toBe("Error validación");
    expect(app.message({ message: "Sin conexión" })).toBe("Sin conexión");
    expect(app.message(null)).toBe("No se pudo contactar al servidor.");
    expect(app.message(new HttpErrorResponse({ status: 0 }))).toBe("No se pudo contactar al servidor.");
    expect(app.message(new HttpErrorResponse({ status: 503 }))).toContain("El servidor no pudo completar");
    expect(app.message(new HttpErrorResponse({
      status: 502,
      error: { listMessage: "Respuesta inesperada" },
    }))).toContain("El servidor no pudo completar");
  });

  it("ejecuta acciones una sola vez mientras están ocupadas y captura errores", async () => {
    let finish!: () => void;
    const operation = vi.fn(
      () =>
        new Promise<void>((resolve) => {
          finish = resolve;
        }),
    );
    const running = app.run(operation);
    await app.run(vi.fn());
    expect(operation).toHaveBeenCalledOnce();
    expect(app.busy).toBe(true);

    finish();
    await running;
    expect(app.busy).toBe(false);

    await app.run(() => Promise.reject(new Error("Falló la operación")));
    expect(app.error).toBe("Falló la operación");
  });

  it("cambia de vista y carga datos asociados a caja e inventario", async () => {
    api.get.mockResolvedValueOnce({ sales: {} });
    await app.switch("cash");
    expect(app.view).toBe("cash");
    expect(app.router.url).toBe("/cash");
    expect(app.summary).toEqual({ sales: {} });

    api.get.mockResolvedValueOnce([{ id: "m1" }]);
    await app.switch("inventory");
    expect(app.router.url).toBe("/inventory");
    expect(app.historyKind).toBe("stock");
    expect(app.history).toEqual([{ id: "m1" }]);
  });

  it("returns sellers to an authorized section when they open an admin route", async () => {
    auth.admin = false;
    await app.router.navigateByUrl("/product");

    await app.enter();

    expect(app.view).toBe("sale");
    expect(app.router.url).toBe("/sale");
  });

  it("sincroniza navegación externa, fragmento y menú para Productos e Inventario", async () => {
    await app.enter();
    await app.switch("product");
    await app.switch("inventory");
    expect(app.view).toBe("inventory");
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[aria-current="page"]').textContent).toContain("Inventario");

    await app.router.navigateByUrl("/product?origen=historial#existencias");
    await vi.waitFor(() => expect(app.view).toBe("product"));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[aria-current="page"]').textContent).toContain("Productos");
    expect(fixture.nativeElement.textContent).toContain("Nuevo producto");
    expect(fixture.nativeElement.textContent).not.toContain("Ajuste de inventario");
  });

  it("impide registrar compras incompletas y calcula el total válido", () => {
    app.products = [product()];
    app.addPurchase();
    expect(app.purchaseItems).toHaveLength(0);

    app.purchaseProduct = "p1";
    app.purchaseQty = 2;
    app.purchaseCost = 3.5;
    app.addPurchase();
    expect(app.purchaseItems).toEqual([
      { productId: "p1", quantity: 2, cost: 3.5 },
    ]);
    expect(app.purchaseTotal).toBe(7);
  });

  it("acepta peso en kilos y rechaza fracciones de unidad al agregar o enviar la compra", async () => {
    const confirmation = vi.spyOn(window, "confirm").mockClear();
    app.products = [product(), product({ id: "p2", unit: "KG" })];
    app.purchaseProduct = "p1";
    app.purchaseQty = 0.125;
    app.addPurchase();
    expect(app.error).toContain("entera");
    expect(app.purchaseItems).toHaveLength(0);

    app.purchaseProduct = "p2";
    app.addPurchase();
    expect(app.purchaseItems).toEqual([{ productId: "p2", quantity: 0.125, cost: 1 }]);
    app.supplier = "Proveedor";
    app.purchaseItems[0].productId = "p1";
    await app.buy();
    expect(confirmation).not.toHaveBeenCalled();
    expect(api.post).not.toHaveBeenCalled();
  });

  it("guarda y confirma operaciones pendientes, luego limpia el carrito", async () => {
    app.products = [product()];
    app.cart = [{ productId: "p1", quantity: 1 }];
    api.get.mockResolvedValue([]);

    await app.write("sale/insert", { items: app.cart, method: "CASH" });

    expect(api.post).toHaveBeenCalledWith(
      "sale/insert",
      expect.objectContaining({
        items: [{ productId: "p1", quantity: 1 }],
        method: "CASH",
        operationId: expect.stringMatching(/^[0-9a-f-]{36}$/),
      }),
    );
    expect(app.pending).toBeNull();
    expect(app.cart).toEqual([]);
    expect(app.notice).toBe("Venta registrada correctamente.");
    expect(localStorage.getItem("store-pending-test-user")).toBeNull();
  });

  it("no envía otra operación mientras existe una pendiente y permite reintentar", async () => {
    app.pending = { path: "expense", body: { operationId: "op1" } };
    await app.write("sale/insert", {});
    expect(api.post).not.toHaveBeenCalled();
    expect(app.error).toContain("operación pendiente");

    api.post.mockRejectedValueOnce({ status: 500, message: "Error temporal" });
    await app.retry();
    expect(app.pending?.path).toBe("expense");
    expect(app.error).toBe("Error temporal");
  });

  it("descarta operaciones rechazadas por validación del servidor", async () => {
    api.post.mockRejectedValueOnce({
      status: 400,
      error: { listMessage: ["Datos inválidos"] },
    });
    await app.write("sale/insert", {});

    expect(app.pending).toBeNull();
    expect(app.error).toBe("Datos inválidos");
    expect(localStorage.getItem("store-pending-test-user")).toBeNull();
  });

  it.each([
    { name: " " }, { category: "" }, { price: 0 }, { cost: -1 },
    { price: 1.001 }, { stock: 0.5 }, { unit: "OTHER" }, { barcode: "x".repeat(81) },
  ])("evita guardar un producto con datos inválidos: %j", async (changes) => {
    app.product = { ...app.product, name: "Arroz", ...changes };
    await app.saveProduct();
    expect(app.productRegistrationError).not.toBe("");
    expect(api.post).not.toHaveBeenCalled();
  });

  it("valida el envío del formulario de productos y acepta stock en kilos", async () => {
    await app.enter();
    await app.switch("product");
    fixture.detectChanges();

    const form = fixture.nativeElement.querySelector("form") as HTMLFormElement;
    form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }));
    fixture.detectChanges();
    expect(form.getAttribute("aria-describedby")).toBe("product-registration-error");
    expect(api.post).not.toHaveBeenCalled();

    app.product = { ...app.product, name: "Arroz", unit: "KG", stock: 0.125 };
    api.post.mockResolvedValueOnce(product({ unit: "KG", stock: 0.125 }));
    await app.saveProduct();
    expect(api.post).toHaveBeenCalledWith("product/insert", expect.objectContaining({ stock: 0.125 }));
  });

  it("limpia los formularios al guardar productos y clientes", async () => {
    app.product.name = "Nuevo";
    api.post.mockResolvedValueOnce(product({ id: "created-product" }));
    api.get.mockResolvedValue([]);
    await app.saveProduct();
    expect(api.post).toHaveBeenCalledWith("product/insert", {
      name: "Nuevo",
      category: "Abarrotes",
      unit: "UNIT",
      barcode: "",
      price: 1,
      cost: 0,
      stock: 0,
    });
    expect(app.product.name).toBe("");

    app.customer = { name: "Luis", phone: "999" };
    await app.saveCustomer();
    expect(api.post).toHaveBeenCalledWith("customer/insert", {
      name: "Luis",
      phone: "999",
    });
    expect(app.customer).toEqual({ name: "", phone: "" });
  });

  it("reintenta la foto de un producto creado sin repetir el alta", async () => {
    const created = product({ id: "nuevo" });
    const photo = new File(["image"], "foto.png", { type: "image/png" });
    app.product.name = created.name;
    app.newProductImage = photo;
    api.post.mockResolvedValueOnce(created);
    api.uploadProductImage.mockRejectedValueOnce(new Error("Error al subir"));
    await app.saveProduct();

    expect(app.notice).toBe("Producto registrado.");
    expect(app.error).toContain("no se pudo subir su foto");
    expect(app.product.name).toBe("");
    expect(app.failedProductPhotos[0]).toMatchObject({ productId: created.id, file: photo });

    api.uploadProductImage.mockResolvedValueOnce({ ...created, imageUrl: "/api/foto.png" });
    await app.retryProductPhoto(created.id);
    expect(api.uploadProductImage).toHaveBeenCalledTimes(2);
    expect(api.uploadProductImage).toHaveBeenLastCalledWith(created.id, photo);
    expect(api.post).toHaveBeenCalledOnce();
    expect(app.failedProductPhotos).toHaveLength(0);
  });

  it("intenta subir la foto del producto ya creado aunque luego falle el catálogo", async () => {
    const created = product();
    app.product.name = created.name;
    app.newProductImage = new File(["image"], "arroz.png");
    api.post.mockResolvedValueOnce(created);
    api.uploadProductImage.mockResolvedValueOnce(created);
    api.get.mockRejectedValueOnce(new Error("Catálogo temporalmente caído"));

    await app.saveProduct();

    expect(api.uploadProductImage).toHaveBeenCalledWith(created.id, expect.any(File));
    expect(app.notice).toContain("Producto registrado con su imagen.");
    expect(app.notice).toContain("No se pudo actualizar el catálogo.");
  });

  it("uploads a product image and updates both catalog lists", async () => {
    const updated = product({ imageUrl: "/api/product-images/arroz.png" });
    const image = new File(["image"], "arroz.png", { type: "image/png" });
    const input = { files: [image], value: "selected" };
    app.products = [product()];
    app.topProducts = [
      {
        id: "p1",
        name: "Arroz",
        category: "Abarrotes",
        unit: "UNIT",
        price: 4.25,
        stock: 10,
        quantitySold: 20,
      },
    ];
    api.uploadProductImage.mockResolvedValue(updated);

    await app.uploadProductImage("p1", {
      currentTarget: input,
    } as unknown as Event);

    expect(api.uploadProductImage).toHaveBeenCalledWith("p1", image);
    expect(input.value).toBe("");
    expect(app.products[0].imageUrl).toBe("/api/product-images/arroz.png");
    expect(app.topProducts[0].imageUrl).toBe("/api/product-images/arroz.png");
  });

  it("actualiza el precio y el stock final del producto registrando el motivo", async () => {
    app.products = [product()];
    app.startProductEdit(app.products[0]);
    app.editProductPrice = 4.75;
    app.editProductStock = 13;

    await app.updateProduct();
    expect(api.post).not.toHaveBeenCalled();
    expect(app.error).toContain("motivo");

    app.editProductReason = "Conteo físico";
    api.get.mockResolvedValue([]);
    await app.updateProduct();

    expect(api.post).toHaveBeenCalledWith(
      "product/update",
      expect.objectContaining({
        productId: "p1",
        price: 4.75,
        stock: 13,
        reason: "Conteo físico",
        operationId: expect.stringMatching(/^[0-9a-f-]{36}$/),
      }),
    );
    expect(app.editingProductId).toBe("");
  });

  it("consulta créditos, resumen e historial usando sus filtros", async () => {
    app.selected = "cliente/1";
    api.get.mockResolvedValueOnce({ sales: [] });
    await app.loadCredit();
    expect(api.get).toHaveBeenCalledWith("credit/getbycustomer/cliente%2F1");

    app.selected = "";
    await app.getCredit();
    expect(app.credit).toBeNull();

    app.date = "2026-11-26";
    api.get.mockResolvedValueOnce({ sales: { total: 3 } });
    await app.loadSummary();
    expect(api.get).toHaveBeenCalledWith("cash/summary?date=2026-11-26");

    api.get.mockResolvedValueOnce([]);
    await app.loadHistory("purchase");
    expect(api.get).toHaveBeenCalledWith("purchase/getall");
  });

  it("solo confirma ventas con productos y gestiona cancelación y salida", async () => {
    const confirmSpy = vi.spyOn(window, "confirm");
    await app.sell();
    expect(confirmSpy).not.toHaveBeenCalled();

    app.products = [product()];
    app.cart = [{ productId: "p1", quantity: 1 }];
    confirmSpy.mockReturnValueOnce(false);
    await app.sell();
    expect(confirmSpy).toHaveBeenCalledOnce();
    expect(api.post).not.toHaveBeenCalled();

    auth.logout.mockRejectedValueOnce(new Error("No se pudo cerrar sesión"));
    await app.logout();
    expect(app.error).toBe("No se pudo cerrar sesión");
  });

  it("envía compras, pagos de crédito, ajustes y egresos confirmados", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    app.products = [product()];
    api.get.mockImplementation(async (path: string) => path === "product/getall" ? [product()] : []);

    app.cart = [{ productId: "p1", quantity: 1 }];
    await app.sell();
    expect(api.post).toHaveBeenLastCalledWith(
      "sale/insert",
      expect.objectContaining({ method: "CASH" }),
    );

    app.purchaseItems = [{ productId: "p1", quantity: 2, cost: 3 }];
    app.supplier = "Proveedor";
    await app.buy();
    expect(api.post).toHaveBeenLastCalledWith(
      "purchase/insert",
      expect.objectContaining({ supplier: "Proveedor" }),
    );
    expect(app.purchaseItems).toEqual([]);

    app.selected = "c1";
    app.payment = 5;
    app.credit = { customer: customer({ balance: 5 }), sales: [], details: [], payments: [] };
    await app.pay();
    expect(api.post).toHaveBeenLastCalledWith(
      "credit/payment/insert",
      expect.objectContaining({ customerId: "c1", amount: 5 }),
    );
    expect(app.payment).toBe(0);

    app.adjustProduct = "p1";
    app.adjustQty = -1;
    app.reason = "Merma";
    await app.adjust();
    expect(api.post).toHaveBeenLastCalledWith(
      "inventory/adjust",
      expect.objectContaining({ productId: "p1", quantity: -1 }),
    );

    app.expense = 10;
    app.expenseReason = "Luz";
    await app.addExpense();
    expect(api.post).toHaveBeenLastCalledWith(
      "cash/expense",
      expect.objectContaining({ amount: 10, reason: "Luz" }),
    );
  });

  it("valida los ajustes antes de confirmar y conserva las salidas por peso", async () => {
    const confirmation = vi.spyOn(window, "confirm").mockClear().mockReturnValue(true);
    app.products = [product(), product({ id: "p2", unit: "KG" })];
    app.adjustProduct = "p1";
    app.reason = "Merma";
    for (const invalid of [0, -0.125]) {
      app.adjustQty = invalid;
      await app.adjust();
    }
    app.adjustProduct = "p2";
    app.adjustQty = -0.125;
    app.reason = "  ";
    await app.adjust();
    expect(confirmation).not.toHaveBeenCalled();
    expect(api.post).not.toHaveBeenCalled();

    app.reason = " Merma ";
    await app.adjust();
    expect(confirmation).toHaveBeenCalledOnce();
    expect(api.post).toHaveBeenCalledWith("inventory/adjust", expect.objectContaining({
      productId: "p2", quantity: -0.125, reason: "Merma",
    }));
  });

  it("solo confirma abonos válidos para la cuenta en pantalla y acepta el saldo exacto", async () => {
    const confirmation = vi.spyOn(window, "confirm").mockClear().mockReturnValue(true);
    app.selected = "c1";
    app.credit = { customer: customer({ id: "c2", balance: 10 }), sales: [], details: [], payments: [] };
    app.payment = 10;
    await app.pay();
    app.credit.customer = customer({ balance: 10 });
    for (const amount of [10.01, 0.001, 0]) {
      app.payment = amount;
      await app.pay();
    }
    app.payment = 10;
    app.paymentMethod = "CREDIT";
    await app.pay();
    expect(confirmation).not.toHaveBeenCalled();
    expect(api.post).not.toHaveBeenCalled();

    app.paymentMethod = "TRANSFER";
    await app.pay();
    expect(confirmation).toHaveBeenCalledOnce();
    expect(api.post).toHaveBeenCalledWith("credit/payment/insert", expect.objectContaining({
      customerId: "c1", amount: 10, method: "TRANSFER",
    }));
  });

  it("valida el envío de egresos antes de confirmar, incluso desde el formulario", async () => {
    const confirmation = vi.spyOn(window, "confirm").mockClear().mockReturnValue(true);
    api.get.mockImplementation(async (path: string) => path.startsWith("cash/summary")
      ? { sales: { total: 0 }, profit: { gross: 0 }, cash: [], movements: [] }
      : []);
    await app.enter();
    await app.switch("cash");
    fixture.detectChanges();
    const form = fixture.nativeElement.querySelector('[name="amount"]').closest("form") as HTMLFormElement;
    const submit = () => form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }));

    app.expense = 1.001;
    app.expenseReason = "Luz";
    submit();
    app.expense = 1;
    app.expenseReason = " ";
    submit();
    app.expenseReason = " Luz ";
    app.expenseMethod = "CREDIT";
    submit();
    expect(confirmation).not.toHaveBeenCalled();
    expect(api.post).not.toHaveBeenCalled();

    app.expenseMethod = "CASH";
    submit();
    await vi.waitFor(() => expect(api.post).toHaveBeenCalledWith("cash/expense", expect.objectContaining({
      amount: 1, method: "CASH", reason: "Luz",
    })));
    expect(confirmation).toHaveBeenCalledOnce();
    await fixture.whenStable();
  });

  it("initializes the session, restores a pending operation and renders the app", async () => {
    localStorage.setItem(
      "store-pending-test-user",
      JSON.stringify({ path: "sale/insert", body: { operationId: "op1" } }),
    );
    api.get.mockImplementation(async (path: string) =>
      path === "product/getall" ? [product()] : [customer()],
    );

    fixture.detectChanges();
    await app.enter();
    await vi.waitFor(() => expect(app.ready).toBe(true));
    fixture.detectChanges();

    expect(auth.init).toHaveBeenCalledOnce();
    expect(app.ready).toBe(true);
    expect(app.pending).toEqual({
      path: "sale/insert",
      body: { operationId: "op1" },
    });
    expect(fixture.nativeElement.textContent).toContain("Venta rápida");
    expect(fixture.nativeElement.textContent).toContain(
      "Consultar / reintentar misma operación",
    );
  });

  it.each(['{"path":', '{"path":"sale/insert","body":null}'])(
    "inicia sin reenviar el registro local no recuperable %s y permite archivarlo explícitamente",
    async (raw) => {
      localStorage.setItem("store-pending-test-user", raw);
      await app.enter();
      await app.retry();
      await app.write("sale/insert", {});

      expect(app.ready).toBe(true);
      expect(app.pending).toBeNull();
      expect(app.pendingRecoveryRequired).toBe(true);
      expect(api.post).not.toHaveBeenCalled();
      expect(localStorage.getItem("store-pending-test-user")).toBe(raw);

      const confirmation = vi.spyOn(window, "confirm").mockClear().mockReturnValueOnce(false).mockReturnValueOnce(true);
      await app.archiveUnreadablePending();
      expect(app.pendingRecoveryRequired).toBe(true);
      await app.archiveUnreadablePending();
      expect(confirmation).toHaveBeenCalledTimes(2);
      expect(app.pendingRecoveryRequired).toBe(false);
      expect(localStorage.getItem("store-pending-test-user")).toBeNull();
      const archiveKey = Object.keys(localStorage).find((key) => key.startsWith("store-pending-test-user-archived-"));
      expect(archiveKey).toBeDefined();
      expect(localStorage.getItem(archiveKey!)).toBe(raw);
      expect(api.post).not.toHaveBeenCalled();
    },
  );

  it("shows initialization errors and warns when refreshed data cannot be loaded after a write", async () => {
    auth.init.mockRejectedValueOnce(new Error("No autorizado"));
    await app.enter();
    await vi.waitFor(() => expect(app.error).toBe("No autorizado"));
    expect(app.ready).toBe(false);

    app.pending = { path: "sale/insert", body: { operationId: "op1" } };
    api.post.mockResolvedValueOnce(undefined);
    api.get.mockRejectedValueOnce(new Error("Servidor no disponible"));
    await app.sendPending();
    expect(app.pending).toBeNull();
    expect(app.error).toBe(
      "Operación guardada, pero no se pudieron actualizar las consultas.",
    );
  });

  it("conserva la información y las acciones de ambas tarjetas de venta", async () => {
    await app.enter();
    const arroz = product({ stock: 0, imageUrl: "/api/product-images/arroz.png" });
    const leche = product({ id: "p2", name: "Leche", category: "Lácteos" });
    app.topProducts = [{ ...arroz, quantitySold: 8 }];
    app.products = [leche];
    fixture.detectChanges();

    const view: HTMLElement = fixture.nativeElement;
    const bestSeller = view.querySelector<HTMLButtonElement>(".best-sellers .product")!;
    const catalogItem = view.querySelector<HTMLButtonElement>(".catalog-panel > .products .product")!;
    expect(bestSeller.textContent).toContain("8 UNIT vendidos");
    expect(bestSeller.querySelector("img")?.getAttribute("src")).toBe(arroz.imageUrl);
    expect(bestSeller.textContent).toContain("Agotado");
    expect(bestSeller.disabled).toBe(true);
    expect(catalogItem.textContent).toContain("Lácteos");
    expect(catalogItem.textContent).toContain("/ UNIT");
    expect(catalogItem.querySelector(".product-symbol")).not.toBeNull();
    catalogItem.click();
    expect(app.cart).toEqual([{ productId: "p2", quantity: 1 }]);
  });

  it("muestra subtotales y bloquea cantidades inválidas, fiados sin cliente y envíos simultáneos", async () => {
    await app.enter();
    app.products = [product(), product({ id: "p2", name: "Avena", unit: "KG", price: 10 })];
    app.customers = [customer()];
    fixture.detectChanges();

    const view: HTMLElement = fixture.nativeElement;
    const confirmSale = () => view.querySelector<HTMLButtonElement>("#cart button.wide")!;
    const changeField = (selector: string, value: string, event = "input") => {
      const field = view.querySelector<HTMLInputElement | HTMLSelectElement>(selector)!;
      field.value = value;
      field.dispatchEvent(new Event(event));
      fixture.detectChanges();
    };
    expect(confirmSale().disabled).toBe(true);

    for (const card of view.querySelectorAll<HTMLButtonElement>(".catalog-panel > .products .product")) {
      card.click();
    }
    fixture.detectChanges();
    changeField('.cart-line:nth-child(2) input', "0.375");
    changeField('.cart-line:first-child input', "1.25");
    expect(confirmSale().disabled).toBe(true);
    expect(view.querySelector("#cart input")?.getAttribute("aria-invalid")).toBe("true");
    expect(view.querySelector("#cart input")?.getAttribute("aria-describedby")).toBe("sale-quantity-error-0");
    expect(view.querySelector("#sale-quantity-error-0")?.textContent).toContain("cantidad entera");
    expect(view.querySelector(".cart-lines")?.textContent).toContain("S/ 3,75");
    changeField('.cart-line:first-child input', "2");
    changeField('.cart-line:nth-child(2) input', "0.3755");
    expect(confirmSale().disabled).toBe(true);
    changeField('.cart-line:nth-child(2) input', "0.375");
    changeField("#cart select", "CREDIT", "change");
    expect(confirmSale().disabled).toBe(true);
    changeField('#cart input[type="search"]', "Ana");
    view.querySelector<HTMLButtonElement>(".customer-option")!.click();
    fixture.detectChanges();
    expect(confirmSale().disabled).toBe(false);

    vi.spyOn(window, "confirm").mockReturnValueOnce(true);
    let finishPost!: () => void;
    api.post.mockReturnValueOnce(new Promise<void>((resolve) => (finishPost = resolve)));
    confirmSale().click();
    fixture.detectChanges();
    expect(confirmSale().disabled).toBe(true);
    expect(confirmSale().textContent).toContain("Registrando venta");
    await app.sell();
    expect(api.post).toHaveBeenCalledOnce();
    expect(api.post).toHaveBeenCalledWith("sale/insert", expect.objectContaining({
      customerId: "c1",
      method: "CREDIT",
    }));
    finishPost();
    await vi.waitFor(() => {
      expect(confirmSale().disabled).toBe(true);
      expect(view.textContent).toContain("Venta registrada correctamente.");
    });
  });

  it("suma medio kilo a un peso editado sin invalidar una cantidad de tres decimales", () => {
    const rice = product({ unit: "KG", price: 12 });
    app.products = [rice];
    app.cart = [{ productId: rice.id, quantity: 0.059 }];

    app.add(rice);

    expect(app.cart[0].quantity).toBe(0.559);
    expect(app.total).toBe(6.71);
    expect(app.canConfirmSale).toBe(true);
  });

  it("muestra el rechazo por stock insuficiente y conserva el carrito para corregirlo", async () => {
    app.products = [product()];
    app.add(app.products[0]);
    vi.spyOn(window, "confirm").mockReturnValueOnce(true);
    api.post.mockRejectedValueOnce(new HttpErrorResponse({
      status: 400,
      error: { listMessage: ["Stock insuficiente: Arroz"] },
    }));

    await app.sell();

    expect(app.error).toBe("Stock insuficiente: Arroz");
    expect(app.cart).toEqual([{ productId: "p1", quantity: 1 }]);
    expect(app.pending).toBeNull();
    expect(localStorage.getItem("store-pending-test-user")).toBeNull();
  });

  it("distingue una venta fiada de una compra y muestra una caja sin movimientos", async () => {
    api.get.mockImplementation(async (path: string) => {
      if (path.startsWith("cash/summary")) {
        return { sales: { total: 12 }, profit: { gross: 5 }, cash: [], movements: [] };
      }
      if (path === "sale/getall") {
        return [{ id: "s1", total: 12, method: "CREDIT", created_at: "2026-12-15T09:11:00" }];
      }
      if (path === "purchase/getall") {
        return [{ id: "p1", supplier: "Mayorista", total: 24, created_at: "2026-12-15T14:15:00Z" }];
      }
      return [];
    });
    await app.enter();
    await app.switch("cash");
    fixture.detectChanges();
    const view: HTMLElement = fixture.nativeElement;
    const [sales, purchases] = view.querySelectorAll<HTMLButtonElement>(".credit-tabs button");
    expect(view.textContent).toContain("No se registraron movimientos");
    expect(view.querySelector(".cash-metrics")?.textContent).toContain("S/ 0,00");
    sales.click();
    await vi.waitFor(() => {
      expect(view.textContent).toContain("No ingresó a caja");
      expect(view.querySelector(".transaction")?.textContent).toContain("15/12/2026, 9:11 a. m.");
    });
    purchases.click();
    await vi.waitFor(() => {
      expect(view.textContent).not.toContain("No ingresó a caja");
      expect(view.querySelector(".transaction")?.textContent).toContain("Mayorista");
      expect(view.querySelector(".transaction")?.textContent).toContain("15/12/2026, 9:15 a. m.");
    });
  });

  it("identifica un cliente sin deuda y sin abonos al buscar en todos los clientes", async () => {
    const ana = customer({ phone: "987654321" });
    api.get.mockImplementation(async (path: string) => {
      if (path === "customer/getall") return [ana];
      if (path === "credit/getbycustomer/c1") return { customer: ana, sales: [], details: [], payments: [] };
      return [];
    });
    await app.enter();
    await app.switch("credit");
    fixture.detectChanges();
    const view: HTMLElement = fixture.nativeElement;
    view.querySelectorAll<HTMLButtonElement>(".credit-tabs button")[1].click();
    fixture.detectChanges();
    const search = view.querySelector<HTMLInputElement>(".credit-page input[type=search]")!;
    search.value = "98765";
    search.dispatchEvent(new Event("input"));
    fixture.detectChanges();
    view.querySelector<HTMLButtonElement>(".customer-list .customer")!.click();
    await vi.waitFor(() => {
      expect(view.querySelector(".credit-account")?.textContent).toContain("Ana");
      expect(view.querySelector(".credit-total")?.textContent).toContain("S/ 0,00");
      expect(view.textContent).toContain("Esta cuenta no tiene deuda pendiente.");
      expect(view.textContent).toContain("Este cliente todavía no tiene abonos registrados.");
      expect(view.querySelector(".payment-form")).toBeNull();
    });
  });

  it("renders product, inventory, purchase, credit and cash views", async () => {
    api.get.mockImplementation(async (path: string) =>
      path === "product/getall" ? [product()] : [customer()],
    );
    await app.enter();
    for (const [view, heading] of [
      ["product", "Nuevo producto"],
      ["inventory", "Ajuste de inventario"],
      ["purchase", "Compras"],
      ["credit", "Estado de cuenta"],
      ["cash", "Caja y reportes"],
    ]) {
      await app.switch(view);
      app.history = [{ id: "m1", name: "Arroz", quantity: 1, reason: "Ajuste" }];
      app.productSearchItems = [product({ cost: 3.125, stock: 2 })];
      app.purchaseItems = [{ productId: "p1", quantity: 1, cost: 3 }];
      app.credit = {
        customer: customer({ balance: 5 }),
        sales: [
          {
            id: "s1",
            customer_id: "c1",
            method: "CREDIT",
            total: 5,
            actor: "vendedor",
            created_at: "2026-12-15T19:41:31.586Z",
          },
        ],
        details: [
          {
            id: "d1",
            sale_id: "s1",
            product_id: "p1",
            name: "Arroz",
            unit: "UNIT",
            imageUrl: "/api/product-images/arroz.png",
            quantity: 1,
            price: 5,
            cost: 3,
            subtotal: 5,
          },
        ],
        payments: [
          {
            id: "p1",
            customer_id: "c1",
            amount: 1,
            method: "CASH",
            remaining: 4,
            actor: "vendedor",
            created_at: "2026-12-15T14:55:00",
          },
        ],
      } as CreditAccount;
      app.summary = {
        sales: { total: 5 },
        profit: { gross: 2 },
        cash: [{ method: "CASH", income: 4, expense: 1, net: 3 }],
        movements: [
          {
            id: "m1",
            created_at: "2026-12-15T08:01:00",
            reason: "Luz",
            method: "CASH",
            amount: -1,
          },
        ],
      };
      fixture.detectChanges();
      await vi.waitFor(() =>
        expect(fixture.nativeElement.textContent).toContain(heading),
      );

      if (view === "credit") {
        expect(fixture.nativeElement.textContent).toContain(
          "Historial de compras fiadas",
        );
        const debtImage = fixture.nativeElement.querySelector(
          ".debt-product-image",
        );
        expect(debtImage.getAttribute("src")).toBe(
          "/api/product-images/arroz.png",
        );
        expect(fixture.nativeElement.textContent).toContain("Compró: 1 UNIT");
        expect(fixture.nativeElement.textContent).toContain("15/12/2026, 2:41 p. m.");
        expect(fixture.nativeElement.textContent).toContain("15/12/2026, 2:55 p. m.");
        expect(fixture.nativeElement.querySelector(".transaction").textContent).toContain("Efectivo");
      }
      if (view === "inventory") {
        expect(fixture.nativeElement.querySelector(".inventory-table").textContent).toContain("S/ 3,13");
        expect(fixture.nativeElement.querySelector(".inventory-table .status-tag").textContent).toContain("Bajo");
      }
      if (view === "cash") {
        expect(fixture.nativeElement.textContent).toContain(
          "Utilidad bruta estimada",
        );
        expect(fixture.nativeElement.querySelector(".cash-metrics").textContent).toContain("S/ 4,00");
        expect(fixture.nativeElement.textContent).toContain("15/12/2026, 8:01 a. m.");
      }
    }
  });
});
