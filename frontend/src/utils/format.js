export function num(value) {
  if (typeof value === "number") {
    return value.toLocaleString("fr-FR", { maximumFractionDigits: 2 });
  }
  return value == null ? "" : String(value);
}

export function formatDateTime(iso) {
  if (!iso) return "";
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? String(iso) : d.toLocaleString("fr-FR");
}

export function formatTime(date) {
  return date.toLocaleTimeString("fr-FR");
}

export function clamp(value, min, max) {
  return Math.max(min, Math.min(max, value));
}

export function gradeColor(score) {
  if (score >= 75) return "#22c55e";
  if (score >= 50) return "#f59e0b";
  return "#ef4444";
}
