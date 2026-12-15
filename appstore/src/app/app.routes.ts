import { Routes } from "@angular/router";
import { CashPage } from "./pages/cash-page";
import { CreditPage } from "./pages/credit-page";
import { ProductPage } from "./pages/product-page";
import { PurchasePage } from "./pages/purchase-page";
import { SalePage } from "./pages/sale-page";
import { SellerPage } from "./pages/seller-page";

export const appRoutes: Routes = [
  { path: "", pathMatch: "full", redirectTo: "sale" },
  { path: "sale", component: SalePage },
  { path: "product", component: ProductPage },
  { path: "inventory", component: ProductPage },
  { path: "purchase", component: PurchasePage },
  { path: "credit", component: CreditPage },
  { path: "cash", component: CashPage },
  { path: "seller", component: SellerPage },
  { path: "**", redirectTo: "sale" },
];
