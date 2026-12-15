import { Pipe, type PipeTransform } from "@angular/core";

const dateOptions: Intl.DateTimeFormatOptions = {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
};
const dateTimeOptions: Intl.DateTimeFormatOptions = {
  ...dateOptions,
  hour: "numeric",
  minute: "2-digit",
  hourCycle: "h12",
};
const limaDate = new Intl.DateTimeFormat("es-PE", {
  ...dateTimeOptions,
  timeZone: "America/Lima",
});
const wallDate = new Intl.DateTimeFormat("es-PE", {
  ...dateTimeOptions,
  timeZone: "UTC",
});
const calendarDate = new Intl.DateTimeFormat("es-PE", {
  ...dateOptions,
  timeZone: "UTC",
});
const isoDate = /^(\d{4}-\d{2}-\d{2})(?:[T ](\d{2}:\d{2})(:\d{2}(?:\.\d{1,9})?)?(Z|[+-]\d{2}:?\d{2})?)?$/;

@Pipe({ name: "limaDate" })
export class LimaDatePipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    const match = isoDate.exec(value?.trim() ?? "");
    if (!match) return "—";

    const [, day, time, seconds, zone] = match;
    const date = new Date(day + "T00:00:00Z");
    if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== day) {
      return "—";
    }
    if (!time) return calendarDate.format(date);
    if (time.startsWith("24:")) return "—";

    // Without a zone the API supplies Lima wall time. Use UTC only as a
    // neutral canvas to format those same fields, without a conversion.
    const instant = new Date(`${day}T${time}${seconds ?? ""}${zone ?? "Z"}`);
    if (!Number.isFinite(instant.getTime())) return "—";
    return (zone ? limaDate : wallDate).format(instant).replace(/[\u00a0\u202f]/g, " ");
  }
}

const soles = new Intl.NumberFormat("es-ES", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

@Pipe({ name: "soles" })
export class SolesPipe implements PipeTransform {
  transform(value: number | null | undefined): string {
    return value == null || !Number.isFinite(value) ? "—" : `S/ ${soles.format(value)}`;
  }
}

const paymentLabels: Readonly<Record<string, string>> = {
  CASH: "Efectivo",
  TRANSFER: "Transferencia",
  CREDIT: "Fiado",
};

@Pipe({ name: "paymentLabel" })
export class PaymentLabelPipe implements PipeTransform {
  transform(method: string): string {
    return Object.hasOwn(paymentLabels, method) ? paymentLabels[method] : "No especificado";
  }
}
