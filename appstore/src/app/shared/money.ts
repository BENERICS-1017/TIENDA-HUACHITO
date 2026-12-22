// Same magnitude and decimal limits as StoreSupport on the server.
export function isStoreDecimal(value: unknown, decimals: number, allowZero = false): value is number {
  const scale = 10 ** decimals;
  return typeof value === "number" && Number.isFinite(value) &&
    (allowZero ? value >= 0 : value > 0) && value <= 99_999_999 &&
    Math.round(value * scale) / scale === value;
}

export function lineTotal(quantity: number, price: number): number {
  const thousandths = Math.round(quantity * 1000);
  const cents = Math.round(price * 100);
  if (
    Number.isSafeInteger(thousandths) && Number.isSafeInteger(cents) &&
    thousandths >= 0 && cents >= 0 &&
    thousandths / 1000 === quantity && cents / 100 === price
  ) {
    // Match the backend's HALF_UP on supported nonnegative inputs.
    const roundedCents = (BigInt(thousandths) * BigInt(cents) + 500n) / 1000n;
    return Number(roundedCents) / 100;
  }

  // Input fields can briefly contain values outside server precision while being edited.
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
