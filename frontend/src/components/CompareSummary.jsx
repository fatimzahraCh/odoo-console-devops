import { num } from "../utils/format";

function rowValue(report, metric) {
  const row = (report?.rows || []).find((r) => r.metric === metric);
  return row ? row.value : null;
}

export default function CompareSummary({ report }) {
  if (!report) return null;

  const current = rowValue(report, "Periode courante");
  const comparison = rowValue(report, "Periode de comparaison");
  const diff = rowValue(report, "Difference");
  const pct = rowValue(report, "Difference (%)");
  const trend = rowValue(report, "Tendance");
  const dir = trend === "hausse" ? "up" : trend === "baisse" ? "down" : "flat";
  const arrow = dir === "up" ? "▲" : dir === "down" ? "▼" : "▬";
  const fmt = (value) => (typeof value === "number" ? num(value) : value == null ? "" : String(value));

  return (
    <div className="compare">
      <div className="cmp-box">
        <div className="cmp-k">Période courante</div>
        <div className="cmp-v">{fmt(current)}</div>
      </div>
      <div className="cmp-box">
        <div className="cmp-k">Comparaison</div>
        <div className="cmp-v">{fmt(comparison)}</div>
      </div>
      <div className="cmp-box">
        <div className="cmp-k">Différence</div>
        <div className={`cmp-v ${dir}`}>
          {arrow} {fmt(diff)}
        </div>
      </div>
      <div className="cmp-box">
        <div className="cmp-k">Variation</div>
        <div className={`cmp-v ${dir}`}>
          {arrow} {fmt(pct)}
        </div>
      </div>
    </div>
  );
}
