import { describe, it, expect } from "vitest";
import { lineTotal, newOperationId } from "./money";
describe("Venta", () => {
  it("redondea por línea", () => expect(lineTotal(0.833, 12)).toBe(10));
  it("genera UUID", () => expect(newOperationId()).toMatch(/^[0-9a-f-]{36}$/));
});
