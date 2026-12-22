import { Component, inject, ChangeDetectorRef, ElementRef } from "@angular/core";
import { takeUntilDestroyed } from "@angular/core/rxjs-interop";
import { CommonModule } from "@angular/common";
import { HttpErrorResponse } from "@angular/common/http";
import { FormsModule } from "@angular/forms";
import { ButtonModule } from "primeng/button";
import { NavigationEnd, PRIMARY_OUTLET, Router, RouterOutlet } from "@angular/router";
import { KeycloakService } from "./service/keycloak.service";
import { StoreApiService } from "./service/store-api.service";
import {
  Product,
  ProductSearchPage,
  TopProduct,
  Customer,
  CashSummary,
  CreditAccount,
  CreditPayment,
  CreditSale,
  CreditSaleDetail,
  Row,
  SaleLine,
} from "./api/models";
import { isStoreDecimal, lineTotal, newOperationId } from "./shared/money";

const DEFAULT_PRODUCT = {
  name: "",
  category: "Abarrotes",
  unit: "UNIT",
  barcode: "",
  price: 1,
  cost: 0,
  stock: 0,
};
const MAX_PRODUCT_IMAGE_SIZE = 5 * 1024 * 1024;
const PRODUCT_IMAGE_SIZE_ERROR = "La imagen debe pesar como máximo 5 MB.";
const RETRYABLE_PATHS = new Set([
  "sale/insert", "purchase/insert", "product/update",
  "credit/payment/insert", "inventory/adjust", "cash/expense",
]);
type PendingOperation = { path: string; body: Record<string, unknown> };
type ProductPhoto = { productId: string; productName: string; file: File };

@Component({
  selector: "app-root",
  imports: [CommonModule, FormsModule, ButtonModule, RouterOutlet],
  templateUrl: "./app.html",
})
export class App {
  cdr = inject(ChangeDetectorRef);
  auth = inject(KeycloakService);
  api = inject(StoreApiService);
  router = inject(Router);
  private host = inject<ElementRef<HTMLElement>>(ElementRef);
  ready = false;
  started = false;
  connecting = false;
  busy = false;
  error = "";
  notice = "";
  view = "sale";
  products: Product[] = [];
  productSearchItems: Product[] = [];
  productSearchText = "";
  productSearchCategory = "";
  productSearchMinPrice: number | null = null;
  productSearchMaxPrice: number | null = null;
  productSearchInStock: boolean | null = null;
  productSearchPage = 0;
  productSearchSize = 20;
  productSearchTotalElements = 0;
  productSearchTotalPages = 0;
  topProducts: TopProduct[] = [];
  customers: Customer[] = [];
  query = "";
  saleCustomerQuery = "";
  creditCustomerQuery = "";
  creditCustomerView: "debtors" | "all" = "debtors";
  barcode = "";
  cart: SaleLine[] = [];
  method = "CASH";
  customerId = "";
  supplier = "";
  purchaseItems: SaleLine[] = [];
  purchaseProduct = "";
  purchaseQty = 1;
  purchaseCost = 1;
  selected = "";
  credit: CreditAccount | null = null;
  payment = 0;
  paymentMethod = "CASH";
  date = new Intl.DateTimeFormat("sv-SE", {
    timeZone: "America/Lima",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
  summary: CashSummary | null = null;
  summaryDate = "";
  history: Row[] = [];
  historyKind: "sale" | "purchase" | "stock" | null = null;
  adjustProduct = "";
  adjustQty = 0;
  reason = "";
  expense = 0;
  expenseMethod = "CASH";
  expenseReason = "";
  product = { ...DEFAULT_PRODUCT };
  newProductImage: File | null = null;
  failedProductPhotos: ProductPhoto[] = [];
  editingProductId = "";
  editProductPrice = 0;
  editProductStock = 0;
  editProductReason = "";
  customer = { name: "", phone: "" };
  seller = { name: "", username: "", email: "", password: "" };
  pending: PendingOperation | null = null;
  private unreadablePending: string | null = null;
  private viewLoad = Promise.resolve();
  private viewLoadDeferred = false;

  get pendingRecoveryRequired() {
    return this.unreadablePending !== null;
  }

  skipToMain(event: MouseEvent) {
    event.preventDefault();
    this.host.nativeElement.querySelector<HTMLElement>("#main-content")?.focus();
  }

  private get pendingKey() {
    return "store-pending-" + this.auth.name;
  }

  constructor() {
    this.router.events.pipe(takeUntilDestroyed()).subscribe((event) => {
      if (event instanceof NavigationEnd && this.ready) {
        this.viewLoad = this.syncView();
        this.cdr.markForCheck();
      }
    });
  }
  get menu() {
    return this.auth.admin
      ? [
          ["sale", "Venta rápida"],
          ["product", "Productos"],
          ["purchase", "Compras"],
          ["credit", "Fiados"],
          ["inventory", "Inventario"],
          ["cash", "Caja y reportes"],
          ["seller", "Vendedores"],
        ]
      : [
          ["sale", "Venta rápida"],
          ["credit", "Fiados"],
        ];
  }
  get visible() {
    let q = this.query.toLowerCase().trim();
    return this.products.filter((p) =>
      [p.name, p.category, p.barcode ?? ""].some((x) =>
        x.toLowerCase().includes(q),
      ),
    );
  }
  get saleCustomerMatches() {
    return this.matchCustomers(this.customers, this.saleCustomerQuery, 8);
  }
  get creditCustomerMatches() {
    const showDebtors = this.creditCustomerView === "debtors";
    return this.matchCustomers(
      showDebtors ? this.debtors : this.customers,
      this.creditCustomerQuery,
      30,
      showDebtors,
    );
  }
  get debtors() {
    return this.customers
      .filter((customer) => customer.active && customer.balance > 0)
      .sort((a, b) => b.balance - a.balance);
  }
  get debtorsTotal() {
    return this.debtors.reduce(
      (total, customer) => total + customer.balance,
      0,
    );
  }
  get creditPurchases() {
    const account = this.credit;
    if (!account) return [];

    const sales = [...account.sales].sort(
      (a, b) => this.timeValue(a.created_at) - this.timeValue(b.created_at),
    );
    const events: Array<
      | { at: number; sale: CreditSale; payment?: never }
      | { at: number; payment: CreditPayment; sale?: never }
    > = [
      ...sales.map((sale) => ({
        at: this.timeValue(sale.created_at),
        sale,
      })),
      ...account.payments.map((payment) => ({
        at: this.timeValue(payment.created_at),
        payment,
      })),
    ];
    events.sort((a, b) => {
      if (a.at !== b.at) return a.at - b.at;
      if (!!a.sale === !!b.sale) return 0;
      return a.sale ? -1 : 1;
    });

    const openSales: CreditSale[] = [];
    const remaining = new Map<string, number>();
    for (const event of events) {
      if (event.sale) {
        openSales.push(event.sale);
        remaining.set(event.sale.id, this.cents(event.sale.total));
        continue;
      }
      let payment = this.cents(event.payment.amount);
      for (const sale of openSales) {
        if (payment <= 0) break;
        const due = remaining.get(sale.id) ?? 0;
        const applied = Math.min(due, payment);
        remaining.set(sale.id, due - applied);
        payment -= applied;
      }
    }

    return [...sales].reverse().map((sale) => {
      const dueCents = remaining.get(sale.id) ?? 0;
      const details = account.details.filter(
        (detail) => detail.sale_id === sale.id,
      );
      return {
        sale,
        due: dueCents / 100,
        items: this.allocateItems(details, dueCents),
        historyItems: details,
      };
    });
  }
  get pendingCreditPurchases() {
    return this.creditPurchases.filter((purchase) => purchase.due > 0);
  }
  get creditAllocationMatchesBalance() {
    const account = this.credit;
    if (!account) return true;
    const ledgerBalance = this.creditPurchases.reduce(
      (total, purchase) => total + purchase.due,
      0,
    );
    return Math.abs(ledgerBalance - account.customer.balance) < 0.02;
  }
  get selectedSaleCustomer() {
    return this.customers.find((customer) => customer.id === this.customerId);
  }
  get editedProduct() {
    return this.find(this.editingProductId);
  }
  private matchCustomers(
    customers: Customer[],
    query: string,
    limit: number,
    showWithoutQuery = false,
  ) {
    const term = this.normalizeCustomerText(query.trim());
    if (!term) return showWithoutQuery ? customers.slice(0, limit) : [];
    const phoneTerm = query.replace(/\D/g, "");
    return customers
      .filter(
        (customer) =>
          customer.active &&
          (this.normalizeCustomerText(customer.name).includes(term) ||
            (!!phoneTerm &&
              (customer.phone ?? "").replace(/\D/g, "").includes(phoneTerm))),
      )
      .slice(0, limit);
  }
  private normalizeCustomerText(value: string) {
    return value
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLocaleLowerCase();
  }
  private timeValue(value: string) {
    const time = Date.parse(value);
    return Number.isNaN(time) ? 0 : time;
  }
  private cents(value: number) {
    return Math.max(0, Math.round(value * 100));
  }
  private allocateItems(details: CreditSaleDetail[], dueCents: number) {
    if (!details.length || dueCents <= 0) return [];
    const detailCents = details.map((detail) => this.cents(detail.subtotal));
    const subtotalCents = detailCents.reduce(
      (total, subtotal) => total + subtotal,
      0,
    );
    if (subtotalCents === 0) return [];

    const allocations = detailCents.map((subtotal, index) => {
      const exact = (subtotal * dueCents) / subtotalCents;
      return {
        index,
        cents: Math.floor(exact),
        remainder: exact - Math.floor(exact),
      };
    });
    let remainingCents =
      dueCents -
      allocations.reduce((total, allocation) => total + allocation.cents, 0);
    const byRemainder = [...allocations].sort(
      (a, b) => b.remainder - a.remainder || a.index - b.index,
    );
    for (let index = 0; remainingCents > 0; index++, remainingCents--) {
      byRemainder[index % byRemainder.length].cents++;
    }

    return details
      .map((detail, index) => ({
        detail,
        due: allocations[index].cents / 100,
      }))
      .filter((item) => item.due > 0);
  }
  get total() {
    return this.cart.reduce(
      (sum, line) => sum + this.saleSubtotal(line),
      0,
    );
  }
  saleSubtotal(line: SaleLine) {
    return lineTotal(line.quantity, this.find(line.productId)?.price ?? 0);
  }
  saleQuantityValid(line: SaleLine) {
    const product = this.find(line.productId);
    return !!product && isStoreDecimal(line.quantity, product.unit === "KG" ? 3 : 0);
  }
  get canConfirmSale() {
    const validPayment = this.method === "CREDIT"
      ? this.selectedSaleCustomer?.active
      : this.method === "CASH" || this.method === "TRANSFER";
    return !this.busy && !this.pending && !this.pendingRecoveryRequired && this.cart.length > 0 &&
      validPayment && this.cart.every((line) => this.saleQuantityValid(line));
  }
  get cashIncome() {
    return this.summary?.cash.reduce((total, row) => total + row.income, 0) ?? 0;
  }
  get purchaseTotal() {
    return this.purchaseItems.reduce(
      (s, l) => s + lineTotal(l.quantity, l.cost ?? 0),
      0,
    );
  }
  find(id: string) {
    return this.products.find((p) => p.id === id);
  }
  async enter(): Promise<void> {
    if (this.connecting) return;
    this.started = true;
    this.connecting = true;
    this.error = "";
    await this.initialize();
    this.connecting = false;
  }
  private async initialize(): Promise<void> {
    try {
      await this.auth.init();
      this.view = await this.authorizedView();
      this.restorePending();
      await this.refresh();
      this.ready = true;
      if (this.view === "cash") await this.loadSummary();
      if (this.view === "inventory") await this.loadHistory("stock");
    } catch (e) {
      this.error = this.message(e);
    } finally {
      this.cdr.markForCheck();
    }
  }
  private restorePending(): void {
    const raw = localStorage.getItem(this.pendingKey);
    this.pending = null;
    this.unreadablePending = null;
    if (raw === null) return;
    try {
      const saved: unknown = JSON.parse(raw);
      if (typeof saved === "object" && saved !== null &&
          "path" in saved && typeof saved.path === "string" && RETRYABLE_PATHS.has(saved.path) &&
          "body" in saved && typeof saved.body === "object" && saved.body !== null &&
          !Array.isArray(saved.body) && "operationId" in saved.body &&
          typeof saved.body.operationId === "string" && saved.body.operationId.trim()) {
        this.pending = { path: saved.path, body: saved.body };
        return;
      }
    } catch (error) {
      if (!(error instanceof SyntaxError)) throw error;
    }
    this.unreadablePending = raw;
  }
  async archiveUnreadablePending() {
    const raw = this.unreadablePending;
    if (raw === null || this.busy ||
        !confirm("¿Confirmas que revisaste el historial antes de habilitar nuevas operaciones?")) return;

    await this.run(async () => {
      if (localStorage.getItem(this.pendingKey) !== raw) {
        this.restorePending();
        return;
      }
      localStorage.setItem(`${this.pendingKey}-archived-${newOperationId()}`, raw);
      localStorage.removeItem(this.pendingKey);
      this.unreadablePending = null;
      this.notice = "Registro local archivado. Ya puedes continuar.";
    });
  }
  async refresh() {
    [this.products, this.customers, this.topProducts] = await Promise.all([
      this.api.get<Product[]>("product/getall"),
      this.api.get<Customer[]>("customer/getall"),
      this.api.get<TopProduct[]>("sale/top-products"),
    ]);
    if (this.view === "product" || this.view === "inventory") await this.fetchProductSearch();
    this.cdr.markForCheck();
  }
  async refreshCatalog() {
    await this.run(() => this.refresh());
  }
  message(error: unknown): string {
    const payload: unknown =
      typeof error === "object" && error !== null && "error" in error
        ? error.error
        : null;
    const messages: unknown =
      typeof payload === "object" && payload !== null && "listMessage" in payload
        ? payload.listMessage
        : null;
    const detail = Array.isArray(messages)
      ? messages.filter((entry) => typeof entry === "string" && entry.trim()).join(" ").trim()
      : "";
    if (detail) return detail;
    if (error instanceof HttpErrorResponse && error.status !== 0) {
      return "El servidor no pudo completar la solicitud. Intenta de nuevo.";
    }
    if (typeof error === "object" && error !== null && "message" in error &&
        !(error instanceof HttpErrorResponse) && typeof error.message === "string") {
      return error.message;
    }
    return "No se pudo contactar al servidor.";
  }
  async run(fn: () => Promise<void>) {
    if (this.busy) return;
    this.busy = true;
    this.error = "";
    this.notice = "";
    try {
      await fn();
    } catch (e) {
      this.error = this.message(e);
    } finally {
      this.busy = false;
      this.cdr.markForCheck();
      if (this.viewLoadDeferred) {
        this.viewLoadDeferred = false;
        await this.loadView(this.view);
      }
    }
  }
  async switch(v: string) {
    if (!this.menu.some(([key]) => key === v)) return;
    await this.router.navigateByUrl("/" + v);
    await (this.ready ? this.viewLoad : this.syncView());
  }
  private async authorizedView() {
    const url = this.router.parseUrl(this.router.url);
    const route = url.root.children[PRIMARY_OUTLET]?.segments[0]?.path;
    if (route && this.menu.some(([key]) => key === route)) return route;
    await this.router.navigateByUrl("/sale", { replaceUrl: true });
    return "sale";
  }
  private async syncView() {
    const view = await this.authorizedView();
    if (view === this.view) return;
    this.view = view;
    this.error = "";
    this.notice = "";
    this.cdr.markForCheck();
    if (this.busy) {
      this.viewLoadDeferred = true;
      return;
    }
    await this.loadView(view);
  }
  private async loadView(v: string) {
    if (v === "product" || v === "inventory") await this.loadProductSearch();
    if (v === "cash") await this.loadSummary();
    if (v === "inventory" && this.view === v) await this.loadHistory("stock");
  }
  async searchProductCatalog() {
    await this.loadProductSearch(0);
  }
  async clearProductSearch() {
    this.productSearchText = "";
    this.productSearchCategory = "";
    this.productSearchMinPrice = null;
    this.productSearchMaxPrice = null;
    this.productSearchInStock = null;
    await this.searchProductCatalog();
  }
  async changeProductSearchPage(change: number) {
    const nextPage = this.productSearchPage + change;
    if (nextPage < 0 || nextPage >= this.productSearchTotalPages) return;
    await this.loadProductSearch(nextPage);
  }
  get productPriceRangeError() {
    const min = this.productSearchMinPrice;
    const max = this.productSearchMaxPrice;
    if ([min, max].some((price) => price !== null && (!Number.isFinite(price) || price < 0))) {
      return "Usa precios mayores o iguales a cero.";
    }
    return min !== null && max !== null && min > max
      ? "El precio mínimo no puede superar al máximo."
      : "";
  }
  private async loadProductSearch(page = this.productSearchPage) {
    await this.run(() => this.fetchProductSearch(page));
  }
  private async fetchProductSearch(page = this.productSearchPage) {
    if (this.productPriceRangeError) return;
    const result: ProductSearchPage = await this.api.searchProducts({
      text: this.productSearchText.trim() || undefined,
      category: this.productSearchCategory.trim() || undefined,
      minPrice: this.productSearchMinPrice ?? undefined,
      maxPrice: this.productSearchMaxPrice ?? undefined,
      inStock: this.productSearchInStock ?? undefined,
      page,
      size: this.productSearchSize,
    });
    this.productSearchItems = result.items;
    this.productSearchPage = result.page;
    this.productSearchTotalElements = result.totalElements;
    this.productSearchTotalPages = result.totalPages;
  }
  add(p: Pick<Product, "id" | "unit">) {
    const quantity = p.unit === "KG" ? 0.5 : 1;
    const old = this.cart.find((l) => l.productId === p.id);
    if (!old) {
      this.cart.push({ productId: p.id, quantity });
    } else if (p.unit === "KG" && this.saleQuantityValid(old)) {
      // Add in whole thousandths so a valid weight stays valid after another click.
      old.quantity = (Math.round(old.quantity * 1000) + 500) / 1000;
    } else {
      old.quantity += quantity;
    }
  }
  scan() {
    const p = this.products.find((p) => p.barcode === this.barcode.trim());
    if (p) this.add(p);
    else this.error = "Código no encontrado.";
    this.barcode = "";
  }
  remove(i: number) {
    this.cart.splice(i, 1);
  }
  async write(path: string, body: any) {
    if (this.pendingRecoveryRequired) {
      this.error = "Revisa el registro local dañado antes de iniciar otra operación.";
      return;
    }
    if (this.pending) {
      this.error =
        "Existe una operación pendiente. Verifícala antes de continuar.";
      return;
    }
    await this.run(async () => {
      const request = {
        path,
        body: JSON.parse(
          JSON.stringify({ ...body, operationId: newOperationId() }),
        ),
      };
      localStorage.setItem(
        this.pendingKey,
        JSON.stringify(request),
      );
      this.pending = request;
      await this.sendPending();
    });
  }
  async sendPending() {
    const p = this.pending;
    if (!p) return;
    try {
      await this.api.post(p.path, p.body);
    } catch (e: any) {
      if (e?.status === 400 || e?.status === 409) {
        this.clearPending();
      }
      throw e;
    }
    this.clearPending();
    if (p.path === "sale/insert") this.cart = [];
    if (p.path === "purchase/insert") this.purchaseItems = [];
    if (p.path === "credit/payment/insert") this.payment = 0;
    if (p.path === "product/update") this.cancelProductEdit();
    this.notice = p.path === "sale/insert"
      ? "Venta registrada correctamente."
      : "Operación confirmada por el servidor.";
    try {
      await this.refresh();
      if (this.view === "credit" && this.selected) await this.getCredit();
      if (this.view === "cash") await this.getSummary();
    } catch (e) {
      this.error =
        "Operación guardada, pero no se pudieron actualizar las consultas.";
    }
  }
  clearPending() {
    localStorage.removeItem(this.pendingKey);
    this.pending = null;
  }
  async retry() {
    await this.run(() => this.sendPending());
  }
  async sell() {
    if (!this.canConfirmSale || !confirm("¿Confirmar venta?")) return;
    await this.write("sale/insert", {
      items: this.cart,
      method: this.method,
      customerId: this.method === "CREDIT" ? this.customerId : null,
    });
  }
  addPurchase() {
    const line = {
      productId: this.purchaseProduct,
      quantity: this.purchaseQty,
      cost: this.purchaseCost,
    };
    const issue = this.purchaseLineIssue(line);
    if (issue || this.purchaseItems.length >= 200) {
      this.error = issue || "Una compra admite hasta 200 líneas.";
      return;
    }
    this.error = "";
    this.purchaseItems.push(line);
  }
  get purchaseQuantityStep() {
    return this.find(this.purchaseProduct)?.unit === "KG" ? 0.001 : 1;
  }
  private purchaseLineIssue(line: SaleLine) {
    const product = this.find(line.productId);
    if (!product?.active) return "Selecciona un producto disponible.";
    const byWeight = product.unit === "KG";
    if (!isStoreDecimal(line.quantity, byWeight ? 3 : 0)) {
      return byWeight
        ? "Ingresa un peso positivo con hasta tres decimales."
        : "Ingresa una cantidad entera positiva.";
    }
    return isStoreDecimal(line.cost, 2) ? "" : "Ingresa un costo positivo con hasta dos decimales.";
  }
  async buy() {
    const supplier = this.supplier.trim();
    if (!supplier || supplier.length > 150) {
      this.error = "Escribe un proveedor de hasta 150 caracteres.";
      return;
    }
    if (!this.purchaseItems.length || this.purchaseItems.length > 200) {
      this.error = "Agrega de 1 a 200 líneas de productos.";
      return;
    }
    const issue = this.purchaseItems.map((line) => this.purchaseLineIssue(line)).find(Boolean);
    if (issue) {
      this.error = issue;
      return;
    }
    if (confirm("¿Confirmar compra al contado?"))
      await this.write("purchase/insert", {
        supplier,
        items: this.purchaseItems,
      });
  }
  get productRegistrationError() {
    const { name, category, barcode, unit, price, cost, stock } = this.product;
    if (!name.trim() || name.length > 150) return "Escribe un nombre de hasta 150 caracteres.";
    if (!category.trim() || category.length > 80) return "Escribe una categoría de hasta 80 caracteres.";
    if (barcode.length > 80) return "El código de barras admite hasta 80 caracteres.";
    if (!["UNIT", "KG", "PACK", "BOX"].includes(unit)) return "Elige una unidad válida.";
    if (!isStoreDecimal(price, 2)) return "Ingresa un precio positivo con hasta dos decimales.";
    if (!isStoreDecimal(cost, 2, true)) return "Ingresa un costo no negativo con hasta dos decimales.";
    if (!isStoreDecimal(stock, unit === "KG" ? 3 : 0, true)) {
      return unit === "KG"
        ? "Ingresa un stock no negativo con hasta tres decimales."
        : "Ingresa un stock entero no negativo.";
    }
    return "";
  }
  async saveProduct() {
    if (this.pending || this.productRegistrationError) return;
    await this.run(async () => {
      const selectedImage = this.newProductImage;
      if (selectedImage && selectedImage.size > MAX_PRODUCT_IMAGE_SIZE) {
        this.error = PRODUCT_IMAGE_SIZE_ERROR;
        return;
      }
      const created = await this.api.post<Product>(
        "product/insert",
        this.product,
      );
      this.product = { ...DEFAULT_PRODUCT };
      this.newProductImage = null;
      this.notice = "Producto registrado.";
      if (selectedImage) {
        const photo = { productId: created.id, productName: created.name, file: selectedImage };
        try {
          await this.saveProductImage(photo.productId, photo.file);
          this.notice = "Producto registrado con su imagen.";
        } catch (error) {
          this.failedProductPhotos.push(photo);
          this.error = "El producto ya existe, pero no se pudo subir su foto. " + this.message(error);
        }
      }
      try {
        await this.refresh();
      } catch {
        this.notice += " No se pudo actualizar el catálogo.";
      }
    });
  }
  async retryProductPhoto(productId: string) {
    const photo = this.failedProductPhotos.find((entry) => entry.productId === productId);
    if (!photo) return;
    await this.run(async () => {
      await this.saveProductImage(photo.productId, photo.file);
      this.notice = "Foto del producto actualizada.";
    });
  }
  selectNewProductImage(event: Event) {
    const input = event.currentTarget as HTMLInputElement;
    this.newProductImage = input.files?.[0] ?? null;
    input.value = "";
    if (
      this.newProductImage &&
      this.newProductImage.size > MAX_PRODUCT_IMAGE_SIZE
    ) {
      this.error = PRODUCT_IMAGE_SIZE_ERROR;
      this.newProductImage = null;
      return;
    }
    this.error = "";
  }
  async uploadProductImage(productId: string, event: Event) {
    const input = event.currentTarget as HTMLInputElement;
    const image = input.files?.[0];
    input.value = "";
    if (!image) return;
    if (image.size > MAX_PRODUCT_IMAGE_SIZE) {
      this.error = PRODUCT_IMAGE_SIZE_ERROR;
      return;
    }
    await this.run(async () => {
      await this.saveProductImage(productId, image);
      this.notice = "Imagen del producto actualizada.";
    });
  }
  private async saveProductImage(productId: string, image: File) {
    const updated = await this.api.uploadProductImage<Product>(productId, image);
    this.failedProductPhotos = this.failedProductPhotos.filter((entry) => entry.productId !== productId);
    const replaceProduct = (product: Product) =>
      product.id === updated.id ? updated : product;
    this.products = this.products.map(replaceProduct);
    this.productSearchItems = this.productSearchItems.map(replaceProduct);
    this.topProducts = this.topProducts.map((product) =>
      product.id === updated.id
        ? { ...product, imageUrl: updated.imageUrl }
        : product,
    );
  }
  startProductEdit(product: Product) {
    this.editingProductId = product.id;
    this.editProductPrice = product.price;
    this.editProductStock = product.stock;
    this.editProductReason = "";
    this.error = "";
    this.notice = "";
  }
  cancelProductEdit() {
    this.editingProductId = "";
    this.editProductPrice = 0;
    this.editProductStock = 0;
    this.editProductReason = "";
  }
  async updateProduct() {
    const product = this.editedProduct;
    if (!product) return;
    if (!Number.isFinite(this.editProductPrice) || this.editProductPrice <= 0) {
      this.error = "El precio debe ser mayor que cero.";
      return;
    }
    if (!Number.isFinite(this.editProductStock) || this.editProductStock < 0) {
      this.error = "El stock final no puede ser negativo.";
      return;
    }
    if (
      this.editProductStock !== product.stock &&
      !this.editProductReason.trim()
    ) {
      this.error = "Indica el motivo para registrar el cambio de stock.";
      return;
    }
    await this.write("product/update", {
      productId: product.id,
      price: this.editProductPrice,
      stock: this.editProductStock,
      reason: this.editProductReason.trim(),
    });
  }
  async saveCustomer() {
    if (this.pending) return;
    await this.run(async () => {
      await this.api.post("customer/insert", this.customer);
      this.notice = "Cliente registrado.";
      this.customer = { name: "", phone: "" };
      await this.refresh();
    });
  }
  async createSeller() {
    if (!this.auth.admin) {
      this.error = "Solo un administrador puede registrar vendedores.";
      return;
    }
    await this.run(async () => {
      await this.api.post("admin/users/seller", this.seller);
      this.notice =
        "Vendedor registrado. Deberá cambiar la contraseña al iniciar sesión.";
      this.seller = { name: "", username: "", email: "", password: "" };
    });
  }
  async getCredit() {
    const selected = this.selected;
    const credit = selected
      ? await this.api.get<CreditAccount>(
          "credit/getbycustomer/" + encodeURIComponent(selected),
        )
      : null;
    if (selected === this.selected) this.credit = credit;
  }
  async loadCredit() {
    await this.run(() => this.getCredit());
  }
  async selectCreditCustomer(customer: Customer) {
    if (this.busy) return;
    this.credit = null;
    this.payment = 0;
    this.selected = customer.id;
    await this.loadCredit();
  }
  searchCreditCustomers(query: string) {
    this.creditCustomerQuery = query;
    this.selected = "";
    this.credit = null;
  }
  setCreditCustomerView(view: "debtors" | "all") {
    this.creditCustomerView = view;
    this.creditCustomerQuery = "";
    this.selected = "";
    this.credit = null;
  }
  searchSaleCustomers(query: string) {
    this.saleCustomerQuery = query;
    this.customerId = "";
  }
  paymentMethodChanged(method: string) {
    this.method = method;
    this.customerId = "";
    this.saleCustomerQuery = "";
  }
  get paymentError() {
    const account = this.credit;
    if (!account || account.customer.id !== this.selected) return "Consulta el saldo del cliente antes de abonar.";
    if (!isStoreDecimal(this.payment, 2)) return "Ingresa un abono positivo con hasta dos decimales.";
    if (this.payment > account.customer.balance) return "El abono no puede superar el saldo pendiente.";
    return this.paymentMethod === "CASH" || this.paymentMethod === "TRANSFER"
      ? ""
      : "Elige efectivo o transferencia.";
  }
  async pay() {
    const issue = this.paymentError;
    if (issue) {
      this.error = issue;
      return;
    }
    if (confirm("¿Confirmar abono?"))
      await this.write("credit/payment/insert", {
        customerId: this.selected,
        amount: this.payment,
        method: this.paymentMethod,
      });
  }
  get adjustmentQuantityStep() {
    return this.find(this.adjustProduct)?.unit === "KG" ? 0.001 : 1;
  }
  get adjustmentError() {
    if (!this.find(this.adjustProduct)?.active) return "Selecciona un producto disponible.";
    const byWeight = this.adjustmentQuantityStep === 0.001;
    if (!isStoreDecimal(Math.abs(this.adjustQty), byWeight ? 3 : 0)) {
      return byWeight
        ? "Ingresa un peso distinto de cero con hasta tres decimales."
        : "Ingresa una cantidad entera distinta de cero.";
    }
    const reason = this.reason.trim();
    return reason && reason.length <= 150 ? "" : "Escribe un motivo de hasta 150 caracteres.";
  }
  async adjust() {
    const issue = this.adjustmentError;
    if (issue) {
      this.error = issue;
      return;
    }
    if (confirm("¿Confirmar ajuste de inventario?"))
      await this.write("inventory/adjust", {
        productId: this.adjustProduct,
        quantity: this.adjustQty,
        reason: this.reason.trim(),
      });
  }
  get expenseError() {
    if (!isStoreDecimal(this.expense, 2)) return "Ingresa un monto positivo con hasta dos decimales.";
    const reason = this.expenseReason.trim();
    if (!reason || reason.length > 150) return "Escribe un motivo de hasta 150 caracteres.";
    return this.expenseMethod === "CASH" || this.expenseMethod === "TRANSFER"
      ? ""
      : "Elige efectivo o transferencia.";
  }
  async addExpense() {
    const issue = this.expenseError;
    if (issue) {
      this.error = issue;
      return;
    }
    if (confirm("¿Confirmar egreso?"))
      await this.write("cash/expense", {
        amount: this.expense,
        method: this.expenseMethod,
        reason: this.expenseReason.trim(),
      });
  }
  async getSummary() {
    const date = this.date;
    this.summary = await this.api.get<CashSummary>(
      "cash/summary?date=" + encodeURIComponent(date),
    );
    this.summaryDate = date;
  }
  async loadSummary() {
    await this.run(() => this.getSummary());
  }
  async loadHistory(kind: NonNullable<App["historyKind"]>) {
    await this.run(async () => {
      const history = await this.api.get<Row[]>(
        (kind === "stock" ? "inventory" : kind) + "/getall",
      );
      this.history = history;
      this.historyKind = kind;
    });
  }
  async logout() {
    try {
      await this.auth.logout();
    } catch (e) {
      this.error = this.message(e);
      this.cdr.markForCheck();
    }
  }
}
