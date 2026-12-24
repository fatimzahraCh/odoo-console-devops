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

const INITIAL_LOADS = {
  sales: true,
  products: true,
  customers: true,
  orders: true,
  sellers: true,
  teams: true,
};

export default function SalesPage() {
  const { user } = useAuth();
  const showDirection = user.role !== "COMMERCIAL";

  const [period, setPeriod] = useState("month");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [limits, setLimits] = useState({
    products: 20,
    customers: 20,
    orders: 20,
    sellers: 20,
    teams: 20,
  });

  const [reports, setReports] = useState({
    sales: null,
    products: null,
    customers: null,
    orders: null,
    sellers: null,
    teams: null,
  });
  const [loading, setLoading] = useState(INITIAL_LOADS);
  const [errors, setErrors] = useState({});
  const [detail, setDetail] = useState({
    open: false,
    report: null,
    loading: false,
    error: "",
  });
  const detailRef = useRef(null);

  const runLoad = useCallback(async (key, loader) => {
    setErrors((prev) => ({ ...prev, [key]: "" }));
    setLoading((prev) => ({ ...prev, [key]: true }));
    try {
      const report = await loader();
      setReports((prev) => ({ ...prev, [key]: report }));
    } catch (err) {
      setReports((prev) => ({ ...prev, [key]: null }));
      setErrors((prev) => ({ ...prev, [key]: err.message }));
    } finally {
      setLoading((prev) => ({ ...prev, [key]: false }));
    }
  }, []);

  const loadSales = useCallback(
    () => runLoad("sales", () => odooApi.salesReport(buildQuery({ period, from, to }))),
    [runLoad, period, from, to],
  );

  const loadProducts = useCallback(
    () => runLoad("products", () => odooApi.topProducts(buildQuery({ limit: limits.products, from, to }))),
    [runLoad, limits.products, from, to],
  );

  const loadCustomers = useCallback(
    () =>
      runLoad("customers", () =>
        odooApi.topCustomers(buildQuery({ limit: limits.customers, from, to })),
      ),
    [runLoad, limits.customers, from, to],
  );

  const loadOrders = useCallback(
    () => runLoad("orders", () => odooApi.orders(buildQuery({ limit: limits.orders, from, to }))),
    [runLoad, limits.orders, from, to],
  );

  const loadSellers = useCallback(
    () => runLoad("sellers", () => odooApi.topSellers(buildQuery({ limit: limits.sellers, from, to }))),
    [runLoad, limits.sellers, from, to],
  );

  const loadTeams = useCallback(
    () => runLoad("teams", () => odooApi.salesByTeam(buildQuery({ limit: limits.teams, from, to }))),
    [runLoad, limits.teams, from, to],
  );

  const loadAll = useCallback(() => {
    loadSales();
    loadProducts();
    loadCustomers();
    loadOrders();
    if (showDirection) {
      loadSellers();
      loadTeams();
    }
  }, [loadSales, loadProducts, loadCustomers, loadOrders, loadSellers, loadTeams, showDirection]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const changeLimit = (key) => (event) => {
    setLimits((prev) => ({ ...prev, [key]: Number(event.target.value) }));
  };

  const openDetail = async (loader) => {
    setDetail({ open: true, report: null, loading: true, error: "" });
    window.setTimeout(() => {
      detailRef.current?.scrollIntoView({ behavior: "smooth", block: "start" });
    }, 0);
    try {
      const report = await loader();
      setDetail({ open: true, report, loading: false, error: "" });
    } catch (err) {
      setDetail({ open: true, report: null, loading: false, error: err.message });
    }
  };

  const closeDetail = () => setDetail({ open: false, report: null, loading: false, error: "" });

  return (
    <>
      <section className="card">
        <h1 className="title">{reports.sales?.title || "Rapport de ventes"}</h1>
        <p className="sub">
          Chiffre d'affaires par période — commandes confirmées et terminées.
        </p>
        <div className="toolbar">
          <div className="field">
            <label htmlFor="salesPeriod">Granularité</label>
            <select
              id="salesPeriod"
              value={period}
              onChange={(event) => setPeriod(event.target.value)}
            >
              <option value="week">Semaine</option>
              <option value="month">Mois</option>
              <option value="year">Année</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="salesFrom">Du</label>
            <input
              id="salesFrom"
              type="date"
              value={from}
              onChange={(event) => setFrom(event.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="salesTo">Au</label>
            <input
              id="salesTo"
              type="date"
              value={to}
              onChange={(event) => setTo(event.target.value)}
            />
          </div>
          <button className="act" type="button" onClick={loadAll}>
            Tout charger
          </button>
          <CsvButton report={reports.sales} filename="rapport-ventes.csv" />
        </div>
        {loading.sales ? <Loading /> : <ReportTable report={reports.sales} />}
        <div className="chart">
          <ReportChart chart={reports.sales?.chart} />
        </div>
        <ErrorBox message={errors.sales} />
      </section>

      <section className="card">
        <h1 className="title">{reports.products?.title || "Top produits"}</h1>
        <p className="sub">Cliquez sur un produit pour voir son stock par emplacement.</p>
        <div className="tools">
          <div className="field">
            <label htmlFor="prodLimit">Limite</label>
            <select id="prodLimit" value={limits.products} onChange={changeLimit("products")}>
              {LIMITS.map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </select>
          </div>
          <button className="act" type="button" onClick={loadProducts}>
            Charger
          </button>
          <CsvButton report={reports.products} filename="top-produits.csv" />
        </div>
        {loading.products ? (
          <Loading />
        ) : (
          <ReportTable
            report={reports.products}
            onRowClick={(row) => openDetail(() => odooApi.productStock(row.id))}
          />
        )}
        <ErrorBox message={errors.products} />
      </section>

      <section className="card">
        <h1 className="title">{reports.customers?.title || "Top clients"}</h1>
        <p className="sub">Cliquez sur un client pour voir ses commandes.</p>
        <div className="tools">
          <div className="field">
            <label htmlFor="custLimit">Limite</label>
            <select id="custLimit" value={limits.customers} onChange={changeLimit("customers")}>
              {LIMITS.map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </select>
          </div>
          <button className="act" type="button" onClick={loadCustomers}>
            Charger
          </button>
          <CsvButton report={reports.customers} filename="top-clients.csv" />
        </div>
        {loading.customers ? (
          <Loading />
        ) : (
          <ReportTable
            report={reports.customers}
            onRowClick={(row) => openDetail(() => odooApi.customerOrders(row.id, 20))}
          />
        )}
        <ErrorBox message={errors.customers} />
      </section>

      <section className="card">
        <h1 className="title">{reports.orders?.title || "Commandes récentes"}</h1>
        <p className="sub">Cliquez sur une commande pour voir ses lignes.</p>
        <div className="tools">
          <div className="field">
            <label htmlFor="orderLimit">Limite</label>
            <select id="orderLimit" value={limits.orders} onChange={changeLimit("orders")}>
              {LIMITS.map((value) => (
                <option key={value} value={value}>
                  {value}
                </option>
              ))}
            </select>
          </div>
          <button className="act" type="button" onClick={loadOrders}>
            Charger
          </button>
          <CsvButton report={reports.orders} filename="commandes.csv" />
        </div>
        {loading.orders ? (
          <Loading />
        ) : (
          <ReportTable
            report={reports.orders}
            onRowClick={(row) => openDetail(() => odooApi.orderLines(row.id))}
          />
        )}
        <ErrorBox message={errors.orders} />
      </section>

      {showDirection && (
        <section className="card">
          <h1 className="title">{reports.sellers?.title || "Ventes par commercial"}</h1>
          <div className="tools">
            <div className="field">
              <label htmlFor="sellerLimit">Limite</label>
              <select id="sellerLimit" value={limits.sellers} onChange={changeLimit("sellers")}>
                {LIMITS.map((value) => (
                  <option key={value} value={value}>
                    {value}
                  </option>
                ))}
              </select>
            </div>
            <button className="act" type="button" onClick={loadSellers}>
              Charger
            </button>
            <CsvButton report={reports.sellers} filename="ventes-commerciaux.csv" />
          </div>
          {loading.sellers ? <Loading /> : <ReportTable report={reports.sellers} />}
          <div className="chart">
            <ReportChart chart={reports.sellers?.chart} />
          </div>
          <ErrorBox message={errors.sellers} />
        </section>
      )}

      {showDirection && (
        <section className="card">
          <h1 className="title">{reports.teams?.title || "Ventes par équipe"}</h1>
          <div className="tools">
            <div className="field">
              <label htmlFor="teamLimit">Limite</label>
              <select id="teamLimit" value={limits.teams} onChange={changeLimit("teams")}>
                {LIMITS.map((value) => (
                  <option key={value} value={value}>
                    {value}
                  </option>
                ))}
              </select>
            </div>
            <button className="act" type="button" onClick={loadTeams}>
              Charger
            </button>
            <CsvButton report={reports.teams} filename="ventes-equipes.csv" />
          </div>
          {loading.teams ? <Loading /> : <ReportTable report={reports.teams} />}
          <div className="chart">
            <ReportChart chart={reports.teams?.chart} />
          </div>
          <ErrorBox message={errors.teams} />
        </section>
      )}

      {detail.open && (
        <section className="card" ref={detailRef}>
          <div className="panel-head">
            <h2>{detail.report?.title || "Détail"}</h2>
            <div className="tools">
              <CsvButton report={detail.report} filename="detail.csv" />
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
