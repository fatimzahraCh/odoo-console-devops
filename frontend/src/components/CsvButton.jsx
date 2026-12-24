import { exportCsv } from "../utils/csv";

export default function CsvButton({ report, filename, label = "Export CSV" }) {
  return (
    <button
      type="button"
      className="ghost"
      disabled={!report}
      onClick={() => exportCsv(report, filename)}
    >
      {label}
    </button>
  );
}
