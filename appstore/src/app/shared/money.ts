export function lineTotal(quantity: number, price: number): number {
  return Math.round((quantity * price + Number.EPSILON) * 100) / 100;
}
export function newOperationId(): string {
  return "10000000-1000-4000-8000-100000000000".replace(/[018]/g, (c) =>
    (
      Number(c) ^
      (crypto.getRandomValues(new Uint8Array(1))[0] & (15 >> (Number(c) / 4)))
    ).toString(16),
  );
}
