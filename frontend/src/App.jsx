import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import ProtectedRoute from "./auth/ProtectedRoute";
import RoleRoute from "./auth/RoleRoute";
import RootRedirect from "./auth/RootRedirect";
import Layout from "./components/Layout";
import { AuthProvider } from "./context/AuthContext";
import { ThemeProvider } from "./context/ThemeContext";
import AdminPage from "./pages/AdminPage";
import CrmPage from "./pages/CrmPage";
import DashboardPage from "./pages/DashboardPage";
import LoginPage from "./pages/LoginPage";
import ProductsPage from "./pages/ProductsPage";
import RadarPage from "./pages/RadarPage";
import SalesPage from "./pages/SalesPage";

export default function App() {
  return (
    <ThemeProvider>
      <BrowserRouter>
        <AuthProvider>
          <Routes>
            <Route path="/" element={<RootRedirect />} />
            <Route path="/login" element={<LoginPage />} />
            <Route element={<ProtectedRoute />}>
              <Route element={<Layout />}>
                <Route path="dashboard" element={<DashboardPage />} />
                <Route path="sales" element={<SalesPage />} />
                <Route path="crm" element={<CrmPage />} />
                <Route path="products" element={<ProductsPage />} />
                <Route element={<RoleRoute roles={["ADMIN", "DIRECTION"]} />}>
                  <Route path="radar" element={<RadarPage />} />
                </Route>
                <Route element={<RoleRoute roles={["ADMIN"]} />}>
                  <Route path="admin" element={<AdminPage />} />
                </Route>
                <Route path="*" element={<Navigate to="/dashboard" replace />} />
              </Route>
            </Route>
          </Routes>
        </AuthProvider>
      </BrowserRouter>
    </ThemeProvider>
  );
}
