import { TestBed } from "@angular/core/testing";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";
import { provideHttpClient } from "@angular/common/http";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { StoreApiService } from "./store-api.service";

describe("StoreApiService", () => {
  let service: StoreApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(StoreApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it("returns data from a GET response envelope", async () => {
    const result = service.get<{ id: string }[]>("product/getall");

    const request = http.expectOne("/api/product/getall");
    expect(request.request.method).toBe("GET");
    request.flush({ type: "success", listMessage: [], data: [{ id: "p1" }] });
    await expect(result).resolves.toEqual([{ id: "p1" }]);
  });

  it("uses the OpenAPI product-search query and preserves false and zero values", async () => {
    const result = service.searchProducts({
      text: "arroz",
      category: "Abarrotes",
      minPrice: 1,
      maxPrice: 20,
      inStock: false,
      page: 0,
      size: 20,
    });

    const request = http.expectOne(
      (candidate) => candidate.url === "/api/product/search",
    );
    expect(request.request.method).toBe("GET");
    expect(request.request.params.get("text")).toBe("arroz");
    expect(request.request.params.get("category")).toBe("Abarrotes");
    expect(request.request.params.get("minPrice")).toBe("1");
    expect(request.request.params.get("maxPrice")).toBe("20");
    expect(request.request.params.get("inStock")).toBe("false");
    expect(request.request.params.get("page")).toBe("0");
    expect(request.request.params.get("size")).toBe("20");
    request.flush({
      type: "success",
      listMessage: [],
      data: {
        items: [],
        page: 0,
        size: 20,
        totalElements: 0,
        totalPages: 0,
      },
    });
    await expect(result).resolves.toEqual({
      items: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
    });
  });

  it("posts the provided body and returns envelope data", async () => {
    const body = { name: "Arroz" };
    const result = service.post<{ id: string }>("product/insert", body);

    const request = http.expectOne("/api/product/insert");
    expect(request.request.method).toBe("POST");
    expect(request.request.body).toBe(body);
    request.flush({ type: "success", listMessage: [], data: { id: "p1" } });
    await expect(result).resolves.toEqual({ id: "p1" });
  });

  it("uploads a product image as multipart form data", async () => {
    const image = new File(["image"], "arroz.png", { type: "image/png" });
    const result = service.uploadProductImage<{ id: string }>("p/1", image);

    const request = http.expectOne("/api/product/p%2F1/image");
    expect(request.request.method).toBe("POST");
    expect(request.request.body.get("image")).toBe(image);
    request.flush({ type: "success", listMessage: [], data: { id: "p1" } });
    await expect(result).resolves.toEqual({ id: "p1" });
  });
});
