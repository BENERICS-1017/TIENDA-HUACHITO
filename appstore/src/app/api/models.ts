import type { components, operations } from "./openapi";

export interface Product {
  id: string;
  name: string;
  category: string;
  unit: string;
  barcode: string | null;
  price: number;
  cost: number;
  stock: number;
  active: boolean;
  imageUrl?: string | null;
}
export type ProductSearchQuery = NonNullable<
  operations["searchProducts"]["parameters"]["query"]
>;
type OpenApiProductSearchPage =
  components["schemas"]["ProductSearchPageResponse"];
export interface ProductSearchPage {
  items: Product[];
  page: Required<OpenApiProductSearchPage>["page"];
  size: Required<OpenApiProductSearchPage>["size"];
  totalElements: Required<OpenApiProductSearchPage>["totalElements"];
  totalPages: Required<OpenApiProductSearchPage>["totalPages"];
}
export interface TopProduct {
  id: string;
  name: string;
  category: string;
  unit: string;
  price: number;
  stock: number;
  quantitySold: number;
  imageUrl?: string | null;
}
export interface Customer {
  id: string;
  name: string;
  phone: string | null;
  balance: number;
  active: boolean;
}
export interface CreditSale {
  id: string;
  customer_id: string;
  method: string;
  total: number;
  actor: string;
  created_at: string;
}
export interface CreditSaleDetail {
  id: string;
  sale_id: string;
  product_id: string;
  quantity: number;
  price: number;
  cost: number;
  subtotal: number;
  name: string;
  unit: string;
  imageUrl: string | null;
}
export interface CreditPayment {
  id: string;
  customer_id: string;
  amount: number;
  method: string;
  remaining: number;
  actor: string;
  created_at: string;
}
export interface CreditAccount {
  customer: Customer;
  sales: CreditSale[];
  details: CreditSaleDetail[];
  payments: CreditPayment[];
}
export interface ResponseGeneric<T> {
  type: string;
  listMessage: string[];
  data: T;
}
export interface SaleLine {
  productId: string;
  quantity: number;
  cost?: number;
}
export interface CashSummary {
  sales: { total: number };
  profit: { gross: number };
  cash: { method: string; income: number; expense: number; net: number }[];
  movements: {
    id: string;
    created_at: string | null;
    method: string;
    reason: string;
    amount: number;
  }[];
}
export type Row = Record<string, any>;
