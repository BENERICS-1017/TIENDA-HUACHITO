import { HttpInterceptorFn } from "@angular/common/http";
import { inject } from "@angular/core";
import { from, switchMap } from "rxjs";
import { KeycloakService } from "./keycloak.service";
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith("/api/")) return next(req);
  const auth = inject(KeycloakService);
  return from(auth.token()).pipe(
    switchMap((token) =>
      next(
        token
          ? req.clone({ setHeaders: { Authorization: "Bearer " + token } })
          : req,
      ),
    ),
  );
};
