import {
  ArcElement,
  BarElement,
  CategoryScale,
  Chart as ChartJS,
  Filler,
  Legend,
  LinearScale,
  LineElement,
  PointElement,
  RadialLinearScale,
  Tooltip,
} from "chart.js";
import { Bar, Line, Pie, Radar } from "react-chartjs-2";
import { useTheme } from "../context/ThemeContext";
import { PALETTE } from "../utils/constants";

ChartJS.register(
  ArcElement,
  BarElement,
  CategoryScale,
  Filler,
  Legend,
  LinearScale,
  LineElement,
  PointElement,
  RadialLinearScale,
  Tooltip,
);

function compact(value) {
  const abs = Math.abs(value);
  if (abs >= 1e9) return `${(value / 1e9).toFixed(1)}G`;
  if (abs >= 1e6) return `${(value / 1e6).toFixed(1)}M`;
  if (abs >= 1e3) return `${(value / 1e3).toFixed(1)}k`;
  return String(Math.round(value * 100) / 100);
}

function chartColors(theme) {
  return theme === "dark"
    ? { grid: "#24356b", text: "#9fb0e0" }
    : { grid: "#dde5f6", text: "#42548c" };
}

export function ReportChart({ chart }) {
  const { theme } = useTheme();

  if (!chart || !chart.labels?.length || !chart.series?.length) return null;

  const type = (chart.type || "bar").toLowerCase();
  const labels = chart.labels;
  const series = chart.series;
  const colors = chartColors(theme);
  const isPie = type === "pie";

  const datasets = isPie
    ? [
        {
          data: (series[0].data || []).map((x) => Math.max(0, Number(x) || 0)),
          backgroundColor: labels.map((_, i) => PALETTE[i % PALETTE.length]),
          borderColor: theme === "dark" ? "#0d1738" : "#ffffff",
          borderWidth: 2,
        },
      ]
    : series.map((s, index) => {
        const color = PALETTE[index % PALETTE.length];
        const data = (s.data || []).map((x) => Number(x) || 0);
        if (type === "line") {
          return {
            label: s.name || "",
            data,
            borderColor: color,
            backgroundColor: `${color}33`,
            pointBackgroundColor: color,
            pointBorderColor: color,
            pointRadius: 3.2,
            borderWidth: 2,
            tension: 0.25,
            fill: false,
          };
        }
        return {
          label: s.name || "",
          data,
          backgroundColor: index === 0 ? "#2563eb" : PALETTE[(index + 1) % PALETTE.length],
          borderRadius: 5,
          maxBarThickness: 44,
        };
      });

  const options = {
    responsive: true,
    maintainAspectRatio: false,
    animation: { duration: 350 },
    plugins: {
      legend: {
        display: isPie || series.length > 1,
        position: "right",
        labels: {
          color: colors.text,
          font: { family: "Segoe UI, sans-serif", size: 12 },
          boxWidth: 12,
          usePointStyle: true,
        },
      },
      tooltip: {
        callbacks: {
          label: (context) => {
            const value = context.parsed?.y ?? context.parsed ?? context.raw;
            return `${context.label ? `${context.label} : ` : ""}${Number(value || 0).toLocaleString("fr-FR", { maximumFractionDigits: 2 })}`;
          },
        },
      },
    },
    scales: isPie
      ? {}
      : {
          x: {
            grid: { color: colors.grid },
            ticks: {
              color: colors.text,
              autoSkip: false,
              maxRotation: labels.length > 7 ? 45 : 0,
              callback(value) {
                const label = this.getLabelForValue(value);
                return label.length > 16 ? `${label.slice(0, 15)}…` : label;
              },
            },
          },
          y: {
            beginAtZero: true,
            grid: { color: colors.grid },
            ticks: {
              color: colors.text,
              callback: (value) => compact(Number(value)),
            },
          },
        },
  };

  return (
    <div className="chart-wrap">
      <div className="chart-canvas">
        {type === "pie" && <Pie data={{ labels, datasets }} options={options} />}
        {type === "line" && <Line data={{ labels, datasets }} options={options} />}
        {type === "radar" && <Radar data={{ labels, datasets }} options={options} />}
        {type !== "pie" && type !== "line" && type !== "radar" && (
          <Bar data={{ labels, datasets }} options={options} />
        )}
      </div>
    </div>
  );
}

export function HealthRadarChart({ components }) {
  const { theme } = useTheme();
  if (!components?.length) return null;
  const colors = chartColors(theme);
  const labels = components.map((c) => c.label);
  const values = components.map((c) => (c.value == null ? 0 : c.value));

  const data = {
    labels,
    datasets: [
      {
        label: "Score",
        data: values,
        backgroundColor: "rgba(37, 99, 235, .22)",
        borderColor: "#2563eb",
        borderWidth: 2,
        pointBackgroundColor: components.map((c) => (c.value == null ? colors.grid : "#22d3ee")),
        pointBorderColor: "#2563eb",
        pointRadius: 4,
      },
    ],
  };

  const options = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { display: false },
      tooltip: {
        callbacks: {
          label: (context) => {
            const component = components[context.dataIndex];
            return `${component.label}: ${component.value == null ? "n/d" : `${component.value}/100`} · ${
              component.count == null ? "indisponible" : `${component.count} cas`
            }`;
          },
        },
      },
    },
    scales: {
      r: {
        min: 0,
        max: 100,
        ticks: {
          stepSize: 25,
          color: colors.text,
          backdropColor: "transparent",
          font: { size: 10 },
        },
        grid: { color: colors.grid },
        angleLines: { color: colors.grid },
        pointLabels: {
          color: colors.text,
          font: { family: "Segoe UI, sans-serif", size: 12 },
        },
      },
    },
  };

  return (
    <div className="radar-canvas">
      <Radar data={data} options={options} />
    </div>
  );
}
