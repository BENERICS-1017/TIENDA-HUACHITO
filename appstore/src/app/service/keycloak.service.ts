import { Injectable } from "@angular/core";
import Keycloak from "keycloak-js";
import { environment } from "../environments/environments";
@Injectable({ providedIn: "root" })
export class KeycloakService {
  readonly client = new Keycloak({
    url: environment.keycloakUrl,
    realm: environment.keycloakRealm,
    clientId: environment.keycloakClientId,
  });
  async init() {
    return this.client.init({
      onLoad: "login-required",
      redirectUri: window.location.origin + "/",
      pkceMethod: "S256",
      checkLoginIframe: false,
    });
  }
  get admin() {
    return this.client.hasRealmRole("ADMIN");
  }
  get name() {
    return String(this.client.tokenParsed?.["preferred_username"] ?? "");
  }
  async token() {
    await this.client.updateToken(30);
    return this.client.token;
  }
  logout() {
    return this.client.logout({ redirectUri: window.location.origin + "/" });
  }
}
