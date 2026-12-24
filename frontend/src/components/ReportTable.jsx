import { num } from "../utils/format";

export default function ReportTable({ report, onRowClick, emptyText = "Aucune donnée disponible." }) {
  if (!report) return null;

  const cols = (report.columns || []).filter((c) => c.type !== "hidden");
  const rows = report.rows || [];

  if (!rows.length) {
    return <div className="empty">{emptyText}</div>;
  }

  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {cols.map((col) => (
              <th key={col.key}>{col.label}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, index) => (
            <tr
              key={index}
              className={onRowClick ? "clickable" : undefined}
              tabIndex={onRowClick ? 0 : undefined}
              onClick={onRowClick ? () => onRowClick(row) : undefined}
              onKeyDown={
                onRowClick
                  ? (event) => {
                      if (event.key === "Enter" || event.key === " ") {
                        event.preventDefault();
                        onRowClick(row);
                      }
                    }
                  : undefined
              }
            >
              {cols.map((col) => {
                const isNum = col.type === "number" || col.type === "int";
                return (
                  <td key={col.key} className={isNum ? "num" : undefined}>
                    {num(row[col.key])}
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
