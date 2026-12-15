import { TestBed } from "@angular/core/testing";
import { HttpRequest, HttpResponse } from "@angular/common/http";
import { firstValueFrom, map, of } from "rxjs";
import { describe, expect, it, vi } from "vitest";
import { KeycloakService } from "./keycloak.service";
import { authInterceptor } from "./auth.interceptor";

describe("authInterceptor", () => {
  it("adds a bearer token to API requests", async () => {
    const auth = { token: vi.fn().mockResolvedValue("access-token") };
    const next = vi.fn((request: HttpRequest<unknown>) =>
      of(new HttpResponse({ body: request.headers.get("Authorization") })),
    );
    TestBed.configureTestingModule({
      providers: [{ provide: KeycloakService, useValue: auth }],
    });
    const request = new HttpRequest("GET", "/api/product/getall");

    const body = await firstValueFrom(
      TestBed.runInInjectionContext(() => authInterceptor(request, next)).pipe(
        map((event) =>
          event instanceof HttpResponse ? event.body : undefined,
        ),
      ),
    );

    expect(auth.token).toHaveBeenCalledOnce();
    expect(next).toHaveBeenCalledOnce();
    expect(body).toBe("Bearer access-token");
  });

  it("does not request a token for non-API URLs", async () => {
    const auth = { token: vi.fn() };
    const next = vi.fn((request: HttpRequest<unknown>) =>
      of(new HttpResponse({ body: request.url })),
    );
    TestBed.configureTestingModule({
      providers: [{ provide: KeycloakService, useValue: auth }],
    });

    const body = await firstValueFrom(
      TestBed.runInInjectionContext(() =>
        authInterceptor(new HttpRequest("GET", "/assets/logo.svg"), next),
      ).pipe(
        map((event) =>
          event instanceof HttpResponse ? event.body : undefined,
        ),
      ),
    );

    expect(body).toBe("/assets/logo.svg");
    expect(auth.token).not.toHaveBeenCalled();
  });

  it("leaves API requests unchanged when no token is available", async () => {
    const auth = { token: vi.fn().mockResolvedValue(undefined) };
    const next = vi.fn((request: HttpRequest<unknown>) =>
      of(new HttpResponse({ body: request.headers.has("Authorization") })),
    );
    TestBed.configureTestingModule({
      providers: [{ provide: KeycloakService, useValue: auth }],
    });

    const body = await firstValueFrom(
      TestBed.runInInjectionContext(() =>
        authInterceptor(new HttpRequest("GET", "/api/health"), next),
      ).pipe(
        map((event) =>
          event instanceof HttpResponse ? event.body : undefined,
        ),
      ),
    );

    expect(body).toBe(false);
  });
});
