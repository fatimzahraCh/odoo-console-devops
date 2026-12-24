import { useCallback, useEffect, useRef, useState } from "react";
import { odooApi } from "../api";
import CsvButton from "../components/CsvButton";
import ErrorBox from "../components/ErrorBox";
import Loading from "../components/Loading";
import { ReportChart } from "../components/ReportChart";
import ReportTable from "../components/ReportTable";
import { useAuth } from "../context/AuthContext";
import { LIMITS } from "../utils/constants";
import { buildQuery } from "../utils/query";

export default function CrmPage() {
  const { user } = useAuth();
  const isAdmin = user.role === "ADMIN";

  const [pipeline, setPipeline] = useState(null);
  const [pipelineLoading, setPipelineLoading] = useState(true);
  const [pipelineError, setPipelineError] = useState("");

  const [stages, setStages] = useState([]);
  const [sellers, setSellers] = useState([]);
  const [stage, setStage] = useState("");
  const [seller, setSeller] = useState("");
  const [limit, setLimit] = useState(20);

  const [opps, setOpps] = useState(null);
  const [oppsLoading, setOppsLoading] = useState(true);
  const [oppsError, setOppsError] = useState("");

  const [detail, setDetail] = useState({ open: false, report: null, loading: false, error: "" });
  const detailRef = useRef(null);

  const loadPipeline = useCallback(async () => {
    setPipelineError("");
    setPipelineLoading(true);
    try {
      setPipeline(await odooApi.crmPipeline());
    } catch (err) {
      setPipeline(null);
      setPipelineError(err.message);
    } finally {
      setPipelineLoading(false);
    }
  }, []);

  const loadOpps = useCallback(async () => {
    setOppsError("");
    setOppsLoading(true);
    try {
      const report = await odooApi.crmOpportunities(
        buildQuery({ stage, user: isAdmin ? seller : "", limit }),
      );
      setOpps(report);
    } catch (err) {
      setOpps(null);
      setOppsError(err.message);
    } finally {
      setOppsLoading(false);
    }
  }, [stage, seller, limit, isAdmin]);

  useEffect(() => {
    loadPipeline();
  }, [loadPipeline]);

  useEffect(() => {
    let active = true;
    async function loadOptions() {
      try {
        const stageReport = await odooApi.crmStages();
        if (active) setStages(stageReport?.rows || []);
      } catch {
        /* options silencieuses */
      }
      if (isAdmin) {
        try {
          const userReport = await odooApi.crmUsers();
          if (active) setSellers(userReport?.rows || []);
        } catch {
          /* options silencieuses */
        }
      }
    }
    loadOptions();
    return () => {
      active = false;
    };
  }, [isAdmin]);

  useEffect(() => {
    loadOpps();
  }, [loadOpps]);

  const openDetail = async (id) => {
    setDetail({ open: true, report: null, loading: true, error: "" });
    window.setTimeout(() => {
      detailRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    }, 0);
    try {
      const report = await odooApi.crmOpportunity(id);
      setDetail({ open: true, report, loading: false, error: "" });
    } catch (err) {
      setDetail({ open: true, report: null, loading: false, error: err.message });
    }
  };

  const closeDetail = () => setDetail({ open: false, report: null, loading: false, error: "" });

  return (
    <>
      <section className="card">
        <h1 className="title">Pipeline CRM</h1>
        <p className="sub">
          Répartition du montant prévisionnel des opportunités par étape.
        </p>
        <div className="tools">
          <button className="act" type="button" onClick={loadPipeline}>
            Actualiser
          </button>
          <CsvButton report={pipeline} filename="pipeline-crm.csv" />
        </div>
        {pipelineLoading ? <Loading /> : <ReportTable report={pipeline} />}
        <div className="chart">
          <ReportChart chart={pipeline?.chart} />
        </div>
        <ErrorBox message={pipelineError} />
      </section>

      <section className="card">
        <h1 className="title">{opps?.title || "Opportunités"}</h1>
        <p className="sub">
          Filtrez par étape et par commercial. Cliquez sur une ligne pour le détail.
        </p>
        <div className="toolbar">
          <div className="field">
            <label htmlFor="crmStage">Étape</label>
            <select id="crmStage" value={stage} onChange={(event) => setStage(event.target.value)}>
              <option value="">Toutes les étapes</option>
              {stages.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.name}
                </option>
              ))}
            </select>
          </div>
          {isAdmin && (
            <div className="field">
              <label htmlFor="crmSeller">Commercial</label>
              <select
                id="crmSeller"
                value={seller}
                onChange={(event) => setSeller(event.target.value)}
              >
                <option value="">Tous les commerciaux</option>
                {sellers.map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.name}
                  </option>
                ))}
              </select>
            </div>
          )}
          <div className="field">
            <label htmlFor="crmLimit">Limite</label>
            <select
              id="crmLimit"
              value={limit}
              onChange={(event) => setLimit(Number(event.target.value))}
            >
              {LIMITS.map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </select>
          </div>
          <button className="act" type="button" onClick={loadOpps}>
            Charger
          </button>
          <CsvButton report={opps} filename="opportunites.csv" />
        </div>
        {oppsLoading ? (
          <Loading />
        ) : (
          <ReportTable report={opps} onRowClick={(row) => openDetail(row.id)} />
        )}
        <ErrorBox message={oppsError} />
      </section>

      {detail.open && (
        <section className="card" ref={detailRef}>
          <div className="panel-head">
            <h2>{detail.report?.title || "Détail"}</h2>
            <div className="tools">
              <CsvButton report={detail.report} filename="opportunite.csv" />
              <button className="close" type="button" onClick={closeDetail}>
                Fermer
              </button>
            </div>
          </div>
          {detail.loading ? <Loading /> : <ReportTable report={detail.report} />}
          <ErrorBox message={detail.error} />
        </section>
      )}
    </>
  );
}
