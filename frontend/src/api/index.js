import { apiRequest } from "./client";

export const authApi = {
  login: (email, motDePasse) => apiRequest("POST", "/api/auth/login", { email, motDePasse }),
  register: (payload) => apiRequest("POST", "/api/auth/register", payload),
  account: () => apiRequest("GET", "/api/account"),
};

export const odooApi = {
  dashboard: (params) => apiRequest("GET", `/api/odoo/dashboard${params}`),
  salesReport: (params) => apiRequest("GET", `/api/odoo/sales/report${params}`),
  topProducts: (params) => apiRequest("GET", `/api/odoo/sales/top-products${params}`),
  topCustomers: (params) => apiRequest("GET", `/api/odoo/sales/top-customers${params}`),
  topSellers: (params) => apiRequest("GET", `/api/odoo/sales/top-sellers${params}`),
  salesByTeam: (params) => apiRequest("GET", `/api/odoo/sales/by-team${params}`),
  orders: (params) => apiRequest("GET", `/api/odoo/sales/orders${params}`),
  orderLines: (id) => apiRequest("GET", `/api/odoo/sales/orders/${id}/lines`),
  customerOrders: (id, limit = 20) =>
    apiRequest("GET", `/api/odoo/sales/customers/${id}/orders?limit=${encodeURIComponent(limit)}`),
  productsSearch: (params) => apiRequest("GET", `/api/odoo/products/search${params}`),
  lowStock: (params) => apiRequest("GET", `/api/odoo/products/low-stock${params}`),
  productStock: (id) => apiRequest("GET", `/api/odoo/products/${id}/stock`),
  crmPipeline: () => apiRequest("GET", "/api/odoo/crm/pipeline"),
  crmStages: () => apiRequest("GET", "/api/odoo/crm/stages"),
  crmUsers: () => apiRequest("GET", "/api/odoo/crm/users"),
  crmOpportunities: (params) => apiRequest("GET", `/api/odoo/crm/opportunities${params}`),
  crmOpportunity: (id) => apiRequest("GET", `/api/odoo/crm/opportunities/${id}`),
  compare: (params) => apiRequest("GET", `/api/odoo/compare${params}`),
  atRiskCustomers: (params) => apiRequest("GET", `/api/odoo/customers/at-risk${params}`),
  dormantOpportunities: (params) => apiRequest("GET", `/api/odoo/opportunities/dormant${params}`),
  lateDeliveries: (params) => apiRequest("GET", `/api/odoo/deliveries/late${params}`),
};

export const alertsApi = {
  list: (unread = false) => apiRequest("GET", `/api/alerts?unread=${unread}`),
  unreadCount: () => apiRequest("GET", "/api/alerts/unread-count"),
  acknowledge: (id) => apiRequest("POST", `/api/alerts/${id}/ack`),
  evaluate: () => apiRequest("POST", "/api/alerts/evaluate"),
};

export const adminApi = {
  listUsers: () => apiRequest("GET", "/api/admin/users"),
  createUser: (payload) => apiRequest("POST", "/api/admin/users", payload),
  deleteUser: (id) => apiRequest("DELETE", `/api/admin/users/${id}`),
  updateRole: (id, role) => apiRequest("PUT", `/api/admin/users/${id}/role`, { role }),
  updateOdooUser: (id, odooUserId) =>
    apiRequest("PUT", `/api/admin/users/${id}/odoo-user`, { odooUserId }),
};
