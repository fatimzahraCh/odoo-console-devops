import { useCallback, useEffect, useRef, useState } from "react";
import { odooApi } from "../api";
import CsvButton from "../components/CsvButton";
import ErrorBox from "../components/ErrorBox";
import Loading from "../components/Loading";
import { ReportChart } from "../components/ReportChart";
import ReportTable from "../components/ReportTable";
import { LIMITS } from "../utils/constants";
import { buildQuery } from "../utils/query";

export default function ProductsPage() {
  const [q, setQ] = useState("");
  const [limit, setLimit] = useState(20);
  const [searchReport, setSearchReport] = useState(null);
  const [searchLoading, setSearchLoading] = useState(false);
  const [searchError, setSearchError] = useState("");

  const [threshold, setThreshold] = useState(5);
  const [lowLimit, setLowLimit] = useState(20);
  const [lowReport, setLowReport] = useState(null);
  const [lowLoading, setLowLoading] = useState(true);
  const [lowError, setLowError] = useState("");

  const [detail, setDetail] = useState({ open: false, report: null, loading: false, error: "" });
  const detailRef = useRef(null);

  const search = async (event) => {
    if (event) event.preventDefault();
    setSearchError("");
    if (!q.trim()) {
      setSearchError("Saisissez un nom ou une référence.");
      return;
    }
    setSearchLoading(true);
    try {
      const report = await odooApi.productsSearch(buildQuery({ q: q.trim(), limit }));
      setSearchReport(report);
    } catch (err) {
      setSearchReport(null);
      setSearchError(err.message);
    } finally {
      setSearchLoading(false);
    }
  };

  const loadLow = useCallback(async () => {
    setLowError("");
    setLowLoading(true);
    try {
      const report = await odooApi.lowStock(buildQuery({ threshold, limit: lowLimit }));
      setLowReport(report);
    } catch (err) {
      setLowReport(null);
      setLowError(err.message);
    } finally {
      setLowLoading(false);
    }
  }, [threshold, lowLimit]);

  useEffect(() => {
    loadLow();
  }, [loadLow]);

  const openDetail = async (id) => {
    setDetail({ open: true, report: null, loading: true, error: "" });
    window.setTimeout(() => {
      detailRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    }, 0);
    try {
      const report = await odooApi.productStock(id);
      setDetail({ open: true, report, loading: false, error: "" });
    } catch (err) {
      setDetail({ open: true, report: null, loading: false, error: err.message });
    }
  };

  const closeDetail = () => setDetail({ open: false, report: null, loading: false, error: "" });

  return (
    <>
      <section className="card">
        <h1 className="title">{searchReport?.title || "Produits / Stock"}</h1>
        <p className="sub">
          Recherche par nom ou référence. Cliquez sur un produit pour le détail du stock.
        </p>
        <form className="toolbar" onSubmit={search}>
          <div className="field">
            <label htmlFor="productQuery">Recherche</label>
            <input
              id="productQuery"
              type="text"
              placeholder="Nom ou référence"
              value={q}
              onChange={(event) => setQ(event.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="productLimit">Limite</label>
            <select
              id="productLimit"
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
          <button className="act" type="submit">
            Rechercher
          </button>
          <CsvButton report={searchReport} filename="produits.csv" />
        </form>
        {searchLoading ? (
          <Loading />
        ) : (
          <ReportTable report={searchReport} onRowClick={(row) => openDetail(row.id)} />
        )}
        <ErrorBox message={searchError} />
      </section>

      <section className="card">
        <h1 className="title">{lowReport?.title || "Alertes stock faible"}</h1>
        <p className="sub">
          Produits stockables dont la quantité disponible est inférieure ou égale au seuil.
        </p>
        <div className="tools">
          <div className="field">
            <label htmlFor="threshold">Seuil</label>
            <input
              id="threshold"
              type="number"
              min="0"
              step="1"
              value={threshold}
              onChange={(event) => setThreshold(event.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="lowLimit">Limite</label>
            <select
              id="lowLimit"
              value={lowLimit}
              onChange={(event) => setLowLimit(Number(event.target.value))}
            >
              {LIMITS.map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </select>
          </div>
          <button className="act" type="button" onClick={loadLow}>
            Charger
          </button>
          <CsvButton report={lowReport} filename="stock-faible.csv" />
        </div>
        {lowLoading ? (
          <Loading />
        ) : (
          <ReportTable report={lowReport} onRowClick={(row) => openDetail(row.id)} />
        )}
        <div className="chart">
          <ReportChart chart={lowReport?.chart} />
        </div>
        <ErrorBox message={lowError} />
      </section>

      {detail.open && (
        <section className="card" ref={detailRef}>
          <div className="panel-head">
            <h2>{detail.report?.title || "Détail"}</h2>
            <div className="tools">
              <CsvButton report={detail.report} filename="stock-produit.csv" />
              <button className="close" type="button" onClick={closeDetail}>
                Fermer
              </button>
            </div>
          </div>
          {detail.loading ? (
            <Loading />
          ) : (
            <>
              <ReportTable report={detail.report} />
              <div className="chart">
                <ReportChart chart={detail.report?.chart} />
              </div>
            </>
          )}
          <ErrorBox message={detail.error} />
        </section>
      )}
    </>
  );
}
