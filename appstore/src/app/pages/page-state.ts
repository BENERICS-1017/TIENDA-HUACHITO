import { Signal, inject } from "@angular/core";
import { ROUTER_OUTLET_DATA } from "@angular/router";
import type { App } from "../app";

export function injectPageState(): Signal<App> {
  return inject(ROUTER_OUTLET_DATA) as Signal<App>;
}
