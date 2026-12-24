import { useCallback, useEffect, useState } from "react";
import { odooApi } from "../api";
import CompareSummary from "../components/CompareSummary";
import CsvButton from "../components/CsvButton";
import ErrorBox from "../components/ErrorBox";
import KpiGrid from "../components/KpiGrid";
import Loading from "../components/Loading";
import { ReportChart } from "../components/ReportChart";
import { buildQuery } from "../utils/query";

export default function DashboardPage() {
  const [period, setPeriod] = useState("month");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [cmpMetric, setCmpMetric] = useState("sales");
  const [cmpPeriod, setCmpPeriod] = useState("month");
  const [cmpMode, setCmpMode] = useState("previous");
  const [cmpReport, setCmpReport] = useState(null);
  const [cmpLoading, setCmpLoading] = useState(true);
  const [cmpError, setCmpError] = useState("");

  const loadDashboard = useCallback(async () => {
    setError("");
    setLoading(true);
    try {
      const next = await odooApi.dashboard(buildQuery({ period, from, to }));
      setReport(next);
    } catch (err) {
      setReport(null);
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [period, from, to]);

  const loadCompare = useCallback(async () => {
    setCmpError("");
    setCmpLoading(true);
    try {
      const next = await odooApi.compare(
        buildQuery({ metric: cmpMetric, period: cmpPeriod, mode: cmpMode }),
      );
      setCmpReport(next);
    } catch (err) {
      setCmpReport(null);
      setCmpError(err.message);
    } finally {
      setCmpLoading(false);
    }
  }, [cmpMetric, cmpPeriod, cmpMode]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  useEffect(() => {
    loadCompare();
  }, [loadCompare]);

  return (
    <>
      <section className="card">
        <h1 className="title">{report?.title || "Tableau de bord"}</h1>
        <p className="sub">
          Indicateurs clés Odoo — lecture seule. Période par défaut : mois en cours.
        </p>
        <div className="toolbar">
          <div className="field">
            <label htmlFor="period">Période</label>
            <select id="period" value={period} onChange={(event) => setPeriod(event.target.value)}>
              <option value="month">Mois en cours</option>
              <option value="week">Semaine en cours</option>
              <option value="year">Année en cours</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="from">Du (optionnel)</label>
            <input id="from" type="date" value={from} onChange={(event) => setFrom(event.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="to">Au (optionnel)</label>
            <input id="to" type="date" value={to} onChange={(event) => setTo(event.target.value)} />
          </div>
          <button className="act" type="button" onClick={loadDashboard}>
            Actualiser
          </button>
          <CsvButton report={report} filename="tableau-de-bord.csv" />
        </div>

        {loading ? (
          <Loading />
        ) : (
          <>
            <KpiGrid report={report} />
            <div className="chart">
              <ReportChart chart={report?.chart} />
            </div>
          </>
        )}
        <ErrorBox message={error} />
      </section>

      <section className="card">
        <h1 className="title">Comparaison de période</h1>
        <p className="sub">
          Comparez un indicateur à la période précédente ou à l'année précédente.
        </p>
        <div className="toolbar">
          <div className="field">
            <label htmlFor="cmpMetric">Indicateur</label>
            <select
              id="cmpMetric"
              value={cmpMetric}
              onChange={(event) => setCmpMetric(event.target.value)}
            >
              <option value="sales">Chiffre d'affaires</option>
              <option value="orders">Commandes</option>
              <option value="avg_basket">Panier moyen</option>
              <option value="new_customers">Nouveaux clients</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="cmpPeriod">Période</label>
            <select
              id="cmpPeriod"
              value={cmpPeriod}
              onChange={(event) => setCmpPeriod(event.target.value)}
            >
              <option value="month">Mois</option>
              <option value="quarter">Trimestre</option>
              <option value="year">Année</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="cmpMode">Comparer à</label>
            <select id="cmpMode" value={cmpMode} onChange={(event) => setCmpMode(event.target.value)}>
              <option value="previous">Période précédente</option>
              <option value="last_year">Année précédente</option>
            </select>
          </div>
          <button className="act" type="button" onClick={loadCompare}>
            Comparer
          </button>
        </div>

        {cmpLoading ? (
          <Loading />
        ) : (
          <>
            <CompareSummary report={cmpReport} />
            <div className="chart">
              <ReportChart chart={cmpReport?.chart} />
            </div>
          </>
        )}
        <ErrorBox message={cmpError} />
      </section>
    </>
  );
}
