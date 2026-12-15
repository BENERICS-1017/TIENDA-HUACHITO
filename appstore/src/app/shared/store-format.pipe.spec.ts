import { describe, expect, it } from "vitest";
import { LimaDatePipe, PaymentLabelPipe, SolesPipe } from "./store-format.pipe";

describe("formato de fechas de Lima", () => {
  const pipe = new LimaDatePipe();

  it.each([
    ["2026-12-15T19:41:31.586Z", "15/12/2026, 2:41 p. m."],
    ["2026-12-15T21:41:31+02:00", "15/12/2026, 2:41 p. m."],
    ["2026-12-15T01:02:00Z", "14/12/2026, 8:02 p. m."],
    ["2026-12-15T14:41:31.586123", "15/12/2026, 2:41 p. m."],
    ["2026-12-15 00:05", "15/12/2026, 12:05 a. m."],
    ["2026-12-15", "15/12/2026"],
    ["  2024-02-29T12:00  ", "29/02/2024, 12:00 p. m."],
    ["2026-12-31T23:30:00-0700", "01/01/2027, 1:30 a. m."],
  ])("presenta %s como %s", (input, expected) => {
    expect(pipe.transform(input)).toBe(expected);
  });

  it.each([
    null, undefined, "", "hoy", "2026-02-30", "1900-02-29", "2026-12-15T24:00Z",
    "2026-12-15T12:65Z", "2026-12-15T12:00+02:60",
  ])(
    "no muestra un valor técnico para %s",
    (input) => expect(pipe.transform(input)).toBe("—"),
  );
});

describe("formatos comerciales", () => {
  it("muestra soles con coma decimal y tolera importes ausentes", () => {
    const pipe = new SolesPipe();
    expect(pipe.transform(0)).toBe("S/ 0,00");
    expect(pipe.transform(-12.5)).toBe("S/ -12,50");
    expect(pipe.transform(12345.678)).toBe("S/ 12.345,68");
    expect(pipe.transform(null)).toBe("—");
    expect(pipe.transform(undefined)).toBe("—");
    expect(pipe.transform(NaN)).toBe("—");
    expect(pipe.transform(Infinity)).toBe("—");
  });

  it("presenta los métodos de pago con etiquetas legibles", () => {
    const pipe = new PaymentLabelPipe();
    expect(pipe.transform("CASH")).toBe("Efectivo");
    expect(pipe.transform("TRANSFER")).toBe("Transferencia");
    expect(pipe.transform("CREDIT")).toBe("Fiado");
    expect(pipe.transform("OTHER")).toBe("No especificado");
  });
});
