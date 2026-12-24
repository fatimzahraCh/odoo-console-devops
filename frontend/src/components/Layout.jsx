import { useCallback, useEffect, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { alertsApi } from "../api";
import { useAuth } from "../context/AuthContext";
import { useTheme } from "../context/ThemeContext";

export default function Layout() {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const location = useLocation();
  const [unread, setUnread] = useState(0);

  const refreshUnread = useCallback(async () => {
    if (!user || user.role === "COMMERCIAL") {
      setUnread(0);
      return;
    }
    try {
      const data = await alertsApi.unreadCount();
      setUnread(Number(data?.count) || 0);
    } catch {
      setUnread(0);
    }
  }, [user]);

  useEffect(() => {
    refreshUnread();
    const onRefresh = () => refreshUnread();
    window.addEventListener("alerts:refresh", onRefresh);
    const timer = window.setInterval(refreshUnread, 60000);
    return () => {
      window.removeEventListener("alerts:refresh", onRefresh);
      window.clearInterval(timer);
    };
  }, [refreshUnread, location.pathname]);

  const handleLogout = () => {
    logout();
    navigate("/login", { replace: true });
  };

  const role = user?.role;
  const navItems = [
    { to: "/dashboard", label: "Tableau de bord" },
    { to: "/sales", label: "Rapports de vente" },
    { to: "/crm", label: "CRM" },
    { to: "/products", label: "Produits / Stock" },
    ...(role !== "COMMERCIAL" ? [{ to: "/radar", label: "Radar" }] : []),
    ...(role === "ADMIN" ? [{ to: "/admin", label: "Administration" }] : []),
  ];

  return (
    <>
      <header className="top">
        <Link to="/dashboard" className="brand">
          Odoo<b>Console</b>
        </Link>
        <nav className="pages">
          {navItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) => (isActive ? "active" : undefined)}
            >
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="compte">
          {role !== "COMMERCIAL" && unread > 0 && (
            <Link className="alert-badge" to="/radar" title="Alertes non acquittées">
              {unread > 99 ? "99+" : unread}
            </Link>
          )}
          <button className="theme-toggle" type="button" onClick={toggleTheme}>
            {theme === "dark" ? "Thème clair" : "Thème sombre"}
          </button>
          <span>
            {user.nom} ({user.email})
          </span>
          <span className="role-pill">{user.role}</span>
          <button className="logout" type="button" onClick={handleLogout}>
            Déconnexion
          </button>
        </div>
      </header>
      <main className="wrap">
        <Outlet />
      </main>
    </>
  );
}
