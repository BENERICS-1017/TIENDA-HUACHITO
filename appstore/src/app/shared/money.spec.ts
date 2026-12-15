import { describe, it, expect } from "vitest";
import { lineTotal, newOperationId } from "./money";
describe("Venta", () => {
  it.each([
    [0.833, 12, 10],
    [0.025, 85.4, 2.14],
    [0.024, 85.4, 2.05],
    [12, 4.25, 51],
    [99999999, 1000.01, 100000998999.99],
    [1.0001, 4.25, 4.25],
  ])("redondea por línea %s × %s a %s", (quantity, price, expected) => {
    expect(lineTotal(quantity, price)).toBe(expected);
  });
  it("genera UUID", () => expect(newOperationId()).toMatch(/^[0-9a-f-]{36}$/));
});
