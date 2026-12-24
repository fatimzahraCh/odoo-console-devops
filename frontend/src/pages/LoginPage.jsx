import { useLayoutEffect, useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { authApi } from "../api";
import { ApiError } from "../api/client";
import Loading from "../components/Loading";
import { useAuth } from "../context/AuthContext";

export default function LoginPage() {
  const { user, loading, login } = useAuth();
  const navigate = useNavigate();
  const [isRegister, setIsRegister] = useState(false);
  const [nom, setNom] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);

  useLayoutEffect(() => {
    document.body.classList.add("login-page");
    return () => document.body.classList.remove("login-page");
  }, []);

  if (loading) {
    return (
      <div className="boot-loading">
        <Loading label="Chargement…" />
      </div>
    );
  }

  if (user) return <Navigate to="/dashboard" replace />;

  const switchMode = () => {
    setIsRegister((current) => !current);
    setMessage(null);
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setMessage(null);
    setBusy(true);
    try {
      if (isRegister) {
        await authApi.register({ nom, email, motDePasse: password });
        setIsRegister(false);
        setPassword("");
        setMessage({ type: "ok", text: "Compte créé, vous pouvez vous connecter." });
      } else {
        await login(email, password);
        navigate("/dashboard", { replace: true });
      }
    } catch (error) {
      if (isRegister) {
        if (error instanceof ApiError && error.status === 409) {
          setMessage({ type: "err", text: "Email déjà utilisé" });
        } else if (error instanceof ApiError && error.status === 0) {
          setMessage({ type: "err", text: "Serveur injoignable" });
        } else {
          setMessage({ type: "err", text: "Données invalides" });
        }
      } else if (error instanceof ApiError && error.status === 0) {
        setMessage({ type: "err", text: "Serveur injoignable" });
      } else {
        setMessage({ type: "err", text: "Identifiants incorrects" });
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <section className="gauche">
        <div className="marque">
          <svg width="64" height="56" viewBox="0 0 64 56">
            <defs>
              <linearGradient id="loginGrad1" x1="0" y1="1" x2="1" y2="0">
                <stop offset="0" stopColor="#7c3aed" />
                <stop offset="1" stopColor="#38bdf8" />
              </linearGradient>
            </defs>
            <path
              d="M4 52 L28 6 Q32 0 36 6 L60 52 L46 52 L32 22 L18 52 Z"
              fill="url(#loginGrad1)"
            />
            <path d="M46 8 l2 5 5 2 -5 2 -2 5 -2 -5 -5 -2 5 -2z" fill="#a5d8ff" />
          </svg>
          <span className="nom">
            Odoo<b>Console</b>
          </span>
          <span className="sep" />
          <small>• ODOO 19</small>
        </div>

        <h1>
          Vos données Odoo.
          <br />
          <span>Une interface simple.</span>
        </h1>
        <div className="sous">
          <i />
          Consultez votre ERP en quelques clics.
        </div>

        <div className="scene">
          <div className="anneau a1" />
          <div className="anneau a2" />
          <div className="socle" />
          <div className="sphere">
            <svg width="86" height="76" viewBox="0 0 86 76">
              <path
                d="M14 6h58a10 10 0 0 1 10 10v26a10 10 0 0 1-10 10H46L28 68V52H14A10 10 0 0 1 4 42V16A10 10 0 0 1 14 6z"
                fill="#0b1d6b"
                stroke="#bae6fd"
                strokeWidth="3"
              />
              <circle cx="29" cy="29" r="5" fill="#fff" />
              <circle cx="43" cy="29" r="5" fill="#fff" />
              <circle cx="57" cy="29" r="5" fill="#fff" />
            </svg>
          </div>
          <div className="carte c-stock">
            <div className="t">Stock</div>
            <div className="v">
              12 540<em>↗</em>
            </div>
          </div>
          <div className="carte c-ventes">
            <div className="t">Ventes</div>
            <div className="v">
              +24%<em>↗</em>
            </div>
            <div className="barres">
              <i style={{ height: 12 }} />
              <i style={{ height: 18 }} />
              <i style={{ height: 15 }} />
              <i style={{ height: 26 }} />
              <i style={{ height: 22 }} />
              <i style={{ height: 36 }} />
              <i style={{ height: 42 }} />
            </div>
          </div>
          <div className="carte c-cmd">
            <div className="t">Commandes</div>
            <div className="v">348</div>
          </div>
          <div className="carte c-table">
            <div />
            <div />
            <div />
          </div>
        </div>

        <div className="pied">
          <strong>Odoo 19</strong>
          <span>Plus qu'un ERP, un véritable assistant.</span>
        </div>
      </section>

      <section className="droite">
        <div className="login">
          <div className="marque">
            <svg width="48" height="42" viewBox="0 0 64 56">
              <defs>
                <linearGradient id="loginGrad2" x1="0" y1="1" x2="1" y2="0">
                  <stop offset="0" stopColor="#7c3aed" />
                  <stop offset="1" stopColor="#38bdf8" />
                </linearGradient>
              </defs>
              <path
                d="M4 52 L28 6 Q32 0 36 6 L60 52 L46 52 L32 22 L18 52 Z"
                fill="url(#loginGrad2)"
              />
              <path d="M46 8 l2 5 5 2 -5 2 -2 5 -2 -5 -5 -2 5 -2z" fill="#3b82f6" />
            </svg>
            <span className="nom">
              Odoo<b>Console</b>
            </span>
          </div>
          <h2>{isRegister ? "Créer un compte" : "Bienvenue"}</h2>
          <p className="d">
            {isRegister
              ? "Inscrivez-vous pour utiliser Odoo."
              : "Connectez-vous pour accéder à Odoo."}
          </p>

          <form onSubmit={handleSubmit}>
            <div className="champ" style={{ display: isRegister ? "block" : "none" }}>
              <input
                className="sans-icone"
                placeholder="Nom complet"
                value={nom}
                onChange={(event) => setNom(event.target.value)}
                required={isRegister}
              />
            </div>
            <div className="champ">
              <svg
                className="ic"
                width="26"
                height="26"
                fill="none"
                stroke="#0f1d4d"
                strokeWidth="1.8"
                viewBox="0 0 24 24"
              >
                <rect x="3" y="5" width="18" height="14" rx="2" />
                <path d="m3 7 9 6 9-6" />
              </svg>
              <input
                type="email"
                placeholder="Adresse e-mail"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                required
              />
            </div>
            <div className="champ">
              <svg
                className="ic"
                width="26"
                height="26"
                fill="none"
                stroke="#0f1d4d"
                strokeWidth="1.8"
                viewBox="0 0 24 24"
              >
                <rect x="5" y="11" width="14" height="10" rx="2" />
                <path d="M8 11V8a4 4 0 0 1 8 0v3" />
              </svg>
              <input
                type={showPassword ? "text" : "password"}
                placeholder="Mot de passe"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
              />
              <button
                type="button"
                className="oeil"
                aria-label="Afficher le mot de passe"
                onClick={() => setShowPassword((current) => !current)}
              >
                <svg
                  width="26"
                  height="26"
                  fill="none"
                  stroke="#0f1d4d"
                  strokeWidth="1.8"
                  viewBox="0 0 24 24"
                >
                  <path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z" />
                  <circle cx="12" cy="12" r="3" />
                </svg>
              </button>
            </div>
            <button className="btn" type="submit" disabled={busy}>
              <span>{isRegister ? "S'inscrire" : "Se connecter"}</span> <span>→</span>
            </button>
          </form>

          <div className={`login-msg ${message ? message.type : ""}`}>{message?.text || ""}</div>
          <div className="bas">
            <span>{isRegister ? "Déjà un compte ?" : "Pas encore de compte ?"}</span>
            <button type="button" className="lien" onClick={switchMode}>
              {isRegister ? "Se connecter" : "Créer un compte"}
            </button>
          </div>
        </div>

        <div className="secu">
          <svg
            width="28"
            height="28"
            viewBox="0 0 24 24"
            fill="none"
            stroke="#22d3ee"
            strokeWidth="1.8"
          >
            <path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z" />
            <path d="m8.5 12 2.5 2.5 4.5-5" />
          </svg>
          Accès sécurisé • Données Odoo en lecture seule
        </div>
      </section>
    </>
  );
}
