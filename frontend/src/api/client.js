const TOKEN_KEY = "token";
const ROLE_KEY = "role";

export class ApiError extends Error {
  constructor(message, status, data) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.data = data;
  }
}

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function getStoredRole() {
  try {
    return localStorage.getItem(ROLE_KEY);
  } catch {
    return null;
  }
}

export function storeSession(token, role) {
  try {
    localStorage.setItem(TOKEN_KEY, token);
    if (role) localStorage.setItem(ROLE_KEY, role);
  } catch {
    /* stockage indisponible */
  }
}

export function storeRole(role) {
  try {
    if (role) localStorage.setItem(ROLE_KEY, role);
  } catch {
    /* stockage indisponible */
  }
}

export function clearSession() {
  try {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(ROLE_KEY);
  } catch {
    /* stockage indisponible */
  }
}

export async function apiRequest(method, path, body) {
  const headers = {};
  const token = getToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  let res;
  try {
    res = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError("Serveur injoignable", 0, null);
  }

  const raw = await res.text();
  let data = null;
  if (raw) {
    try {
      data = JSON.parse(raw);
    } catch {
      data = null;
    }
  }

  if (res.status === 401) {
    clearSession();
    window.dispatchEvent(new Event("auth:expired"));
    throw new ApiError("Session expirée, veuillez vous reconnecter.", 401, data);
  }

  if (!res.ok) {
    const message = (data && (data.message || data.error)) || `Erreur ${res.status}`;
    throw new ApiError(res.status === 403 ? (data?.message || "Accès refusé.") : message, res.status, data);
  }

  return data;
}
