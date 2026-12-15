import { describe, expect, it, vi } from "vitest";
import { KeycloakService } from "./keycloak.service";

describe("KeycloakService", () => {
  it("initializes the login flow with PKCE", async () => {
    const service = new KeycloakService();
    const initialize = vi.spyOn(service.client, "init").mockResolvedValue(true);

    await expect(service.init()).resolves.toBe(true);
    expect(initialize).toHaveBeenCalledWith({
      onLoad: "login-required",
      redirectUri: window.location.origin + "/",
      pkceMethod: "S256",
      checkLoginIframe: false,
    });
  });

  it("exposes the admin role and preferred username", () => {
    const service = new KeycloakService();
    vi.spyOn(service.client, "hasRealmRole").mockReturnValue(true);
    Object.defineProperty(service.client, "tokenParsed", {
      configurable: true,
      value: { preferred_username: "ana" },
    });

    expect(service.admin).toBe(true);
    expect(service.name).toBe("ana");
    expect(service.client.hasRealmRole).toHaveBeenCalledWith("ADMIN");
  });

  it("refreshes the token before returning it and redirects on logout", async () => {
    const service = new KeycloakService();
    const updateToken = vi
      .spyOn(service.client, "updateToken")
      .mockResolvedValue(true);
    Object.defineProperty(service.client, "token", {
      configurable: true,
      value: "access-token",
    });
    const logout = vi
      .spyOn(service.client, "logout")
      .mockResolvedValue(undefined);

    await expect(service.token()).resolves.toBe("access-token");
    expect(updateToken).toHaveBeenCalledWith(30);

    await service.logout();
    expect(logout).toHaveBeenCalledWith({
      redirectUri: window.location.origin + "/",
    });
  });
});
