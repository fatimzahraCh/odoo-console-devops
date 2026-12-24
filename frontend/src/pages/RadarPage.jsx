import { useCallback, useEffect, useMemo, useState } from "react";
import { alertsApi, odooApi } from "../api";
import ErrorBox from "../components/ErrorBox";
import Loading from "../components/Loading";
import { HealthRadarChart } from "../components/ReportChart";
import { clamp, formatDateTime, formatTime, gradeColor } from "../utils/format";
import { buildQuery } from "../utils/query";

const METRICS = [
  {
    key: "crm",
    label: "Activité CRM",
    weight: 8,
    hint: "Opportunités sans activité depuis plus de 30 jours",
    load: () => odooApi.dormantOpportunities(buildQuery({ days: 30, limit: 50 })),
  },
  {
    key: "deliveries",
    label: "Livraisons",
    weight: 12,
    hint: "Commandes dont la date de livraison est dépassée",
    load: () => odooApi.lateDeliveries(buildQuery({ limit: 50 })),
  },
  {
    key: "clients",
    label: "Clients",
    weight: 5,
    hint: "Clients inactifs depuis plus de 90 jours à risque",
    load: () => odooApi.atRiskCustomers(buildQuery({ days: 90, limit: 50 })),
  },
  {
    key: "stock",
    label: "Stock",
    weight: 10,
    hint: "Produits sous le seuil de stock",
    load: () => odooApi.lowStock(buildQuery({ limit: 50, threshold: 5 })),
  },
];

export default function RadarPage() {
  const [components, setComponents] = useState([]);
  const [hasLoaded, setHasLoaded] = useState(false);
  const [radarLoading, setRadarLoading] = useState(true);
  const [lastUpdate, setLastUpdate] = useState(null);
  const [radarError, setRadarError] = useState("");
  const [evaluating, setEvaluating] = useState(false);

  const [alerts, setAlerts] = useState([]);
  const [alertsLoading, setAlertsLoading] = useState(true);
  const [alertError, setAlertError] = useState("");

  const loadRadar = useCallback(async () => {
    setRadarLoading(true);
    const results = await Promise.all(
      METRICS.map((metric) =>
        metric
          .load()
          .then((report) => {
            const count = (report?.rows || []).length;
            return {
              key: metric.key,
              label: metric.label,
              hint: metric.hint,
              weight: metric.weight,
              count,
              value: clamp(100 - count * metric.weight, 0, 100),
            };
          })
          .catch(() => ({
            key: metric.key,
            label: metric.label,
            hint: metric.hint,
            weight: metric.weight,
            count: null,
            value: null,
          })),
      ),
    );
    setComponents(results);
    setHasLoaded(true);
    setRadarLoading(false);
    setLastUpdate(new Date());
  }, []);

  const loadAlerts = useCallback(async () => {
    setAlertsLoading(true);
    try {
      const data = await alertsApi.list(false);
      setAlerts(Array.isArray(data) ? data : []);
      setAlertError("");
    } catch (err) {
      setAlerts([]);
      setAlertError(err.message);
    } finally {
      setAlertsLoading(false);
    }
  }, []);

  useEffect(() => {
    loadRadar();
    loadAlerts();
  }, [loadRadar, loadAlerts]);

  const available = components.filter((component) => component.value != null);
  const score = useMemo(
    () =>
      available.length
        ? Math.round(available.reduce((sum, component) => sum + component.value, 0) / available.length)
        : 0,
    [available],
  );
  const unread = alerts.filter((alert) => !alert.acknowledged).length;

  const refreshAll = () => {
    loadRadar();
    loadAlerts();
    window.dispatchEvent(new Event("alerts:refresh"));
  };

  const acknowledge = async (id) => {
    setAlertError("");
    try {
      await alertsApi.acknowledge(id);
      await loadAlerts();
      window.dispatchEvent(new Event("alerts:refresh"));
    } catch (err) {
      setAlertError(err.message);
    }
  };

  const evaluate = async () => {
    setEvaluating(true);
    setRadarError("");
    try {
      await alertsApi.evaluate();
      await loadAlerts();
      await loadRadar();
      window.dispatchEvent(new Event("alerts:refresh"));
    } catch (err) {
      setRadarError(err.message);
    } finally {
      setEvaluating(false);
    }
  };

  return (
    <>
      <section className="card">
        <h1 className="title">Radar de santé commerciale</h1>
        <p className="sub">
          {hasLoaded
            ? `Score global ${score}/100 — ${available.length}/${components.length} axes disponibles.`
            : "Synthèse des signaux CRM, livraisons, clients et stock issus d'Odoo."}
        </p>
        <div className="toolbar">
          <button className="act" type="button" onClick={refreshAll}>
            Actualiser
          </button>
          <button className="act" type="button" onClick={evaluate} disabled={evaluating}>
            {evaluating ? "Évaluation…" : "Évaluer les alertes"}
          </button>
          <span className="radar-update">
            {lastUpdate ? `Mis à jour ${formatTime(lastUpdate)}` : ""}
          </span>
        </div>

        <div className="radar-head">
          <div
            className="gauge"
            style={{ "--pct": hasLoaded ? score : 0, "--grade": gradeColor(score) }}
          >
            <div className="gauge-inner">
              <span>{hasLoaded ? score : "--"}</span>
              <small>/100</small>
            </div>
          </div>
          <div className="radar-legend">
            {components.map((component) => {
              const value = component.value == null ? 0 : component.value;
              return (
                <div className="radar-row" key={component.key}>
                  <span className="dot" />
                  <span style={{ minWidth: 104 }}>{component.label}</span>
                  <span className="bar">
                    <i style={{ width: `${value}%` }} />
                  </span>
                  <b>{component.value == null ? "n/d" : component.value}</b>
                </div>
              );
            })}
          </div>
        </div>

        <div className="radar-grid" style={{ marginTop: 18 }}>
          <div className="radar-visual">
            {radarLoading && !hasLoaded ? (
              <Loading />
            ) : (
              <HealthRadarChart components={components} />
            )}
          </div>
          <div>
            <h2 className="sub-title">Signaux détectés</h2>
            <p className="sub">
              Chaque axe est noté de 0 (critique) à 100 (sain) selon le volume de cas détectés.
            </p>
            <div className="radar-legend">
              {components.map((component) => (
                <div
                  className={`alert-item ${
                    component.value != null && component.value < 50 ? "critical" : "warning"
                  }`}
                  key={component.key}
                >
                  <span className="sev" />
                  <div className="body">
                    <div className="t">
                      {component.label} ·{" "}
                      {component.value == null ? "n/d" : `${component.value}/100`}
                    </div>
                    <div className="m">{component.hint}</div>
                    <div className="d">
                      {component.count == null
                        ? "Donnée indisponible"
                        : `${component.count} cas détecté(s)`}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
        <ErrorBox message={radarError} />
      </section>

      <section className="card">
        <div className="panel-head" style={{ marginBottom: 12 }}>
          <h2 className="sub-title" style={{ margin: 0 }}>
            Alertes
          </h2>
          <span className="radar-update">
            {alerts.length ? `${unread} non acquittée(s) / ${alerts.length}` : ""}
          </span>
        </div>
        {alertsLoading && !alerts.length ? (
          <Loading />
        ) : alerts.length ? (
          <div className="alerts">
            {alerts.map((alert) => {
              const severity = alert.severity === "CRITICAL" ? "critical" : "warning";
              return (
                <div className={`alert-item ${severity}`} key={alert.id}>
                  <span className="sev" />
                  <div className="body">
                    <div className="t">{alert.title}</div>
                    <div className="m">{alert.message}</div>
                    <div className="d">
                      {formatDateTime(alert.createdAt)}
                      {alert.acknowledged ? " · acquittée" : ""}
                    </div>
                  </div>
                  {!alert.acknowledged && (
                    <div className="ack">
                      <button
                        className="ghost"
                        type="button"
                        onClick={() => acknowledge(alert.id)}
                      >
                        Acquitter
                      </button>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        ) : (
          <div className="empty">Aucune alerte enregistrée. Lancez une évaluation.</div>
        )}
        <ErrorBox message={alertError} />
      </section>
    </>
  );
}
