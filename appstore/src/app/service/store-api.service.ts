import { Injectable, inject } from "@angular/core";
import { HttpClient, HttpParams } from "@angular/common/http";
import { firstValueFrom } from "rxjs";
import {
  ProductSearchPage,
  ProductSearchQuery,
  ResponseGeneric,
} from "../api/models";
@Injectable({ providedIn: "root" })
export class StoreApiService {
  private http = inject(HttpClient);
  async get<T>(path: string) {
    return (
      await firstValueFrom(this.http.get<ResponseGeneric<T>>("/api/" + path))
    ).data;
  }
  async searchProducts(query: ProductSearchQuery) {
    let params = new HttpParams();
    Object.entries(query).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== "") {
        params = params.set(key, String(value));
      }
    });
    return (
      await firstValueFrom(
        this.http.get<ResponseGeneric<ProductSearchPage>>(
          "/api/product/search",
          { params },
        ),
      )
    ).data;
  }
  async post<T>(path: string, body: unknown) {
    return (
      await firstValueFrom(
        this.http.post<ResponseGeneric<T>>("/api/" + path, body),
      )
    ).data;
  }

  async uploadProductImage<T>(productId: string, image: File) {
    const form = new FormData();
    form.append("image", image);
    return (
      await firstValueFrom(
        this.http.post<ResponseGeneric<T>>(
          "/api/product/" + encodeURIComponent(productId) + "/image",
          form,
        ),
      )
    ).data;
  }
}
