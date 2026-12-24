import { num } from "../utils/format";

function kpiClass(metric, value) {
  if (String(metric).startsWith("Variation")) {
    const v = Number(value);
    if (v > 0) return "value-up";
    if (v < 0) return "value-down";
  }
  return "";
}

function kpiValue(metric, value) {
  const m = String(metric);
  if (m.includes("(%)")) return `${num(Number(value) || 0)} %`;
  if (["Nb de commandes", "Nouveaux clients", "Opportunites ouvertes"].includes(m)) {
    return Math.round(Number(value) || 0).toLocaleString("fr-FR");
  }
  return num(Number(value) || 0);
}

export default function KpiGrid({ report }) {
  const rows = report?.rows || [];
  return (
    <div className="kpis">
      {rows.map((row, index) => (
        <div className="kpi" key={`${row.metric}-${index}`}>
          <div className="k">{row.metric}</div>
          <div className={`v ${kpiClass(row.metric, row.value)}`}>
            {kpiValue(row.metric, row.value)}
          </div>
        </div>
      ))}
    </div>
  );
}
