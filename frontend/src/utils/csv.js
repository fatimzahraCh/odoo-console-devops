export function exportCsv(report, filename = "export.csv") {
  if (!report) return;
  const cols = (report.columns || []).filter((c) => c.type !== "hidden");
  const rows = report.rows || [];

  const cell = (value) => {
    const s = value == null ? "" : String(value);
    return /[";\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };

  let out = `${cols.map((c) => cell(c.label)).join(";")}\r\n`;
  rows.forEach((row) => {
    out += `${cols.map((c) => cell(row[c.key])).join(";")}\r\n`;
  });

  const blob = new Blob([`\uFEFF${out}`], { type: "text/csv;charset=utf-8" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}
