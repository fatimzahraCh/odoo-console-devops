import { useCallback, useEffect, useState } from "react";
import { adminApi, odooApi } from "../api";
import ErrorBox from "../components/ErrorBox";
import Loading from "../components/Loading";
import Modal from "../components/Modal";

const ROLE_OPTIONS = ["ADMIN", "COMMERCIAL"];

function buildDrafts(users) {
  return Object.fromEntries(
    users.map((user) => [
      user.id,
      {
        role: user.role,
        odooUserId: user.odooUserId == null ? "" : String(user.odooUserId),
      },
    ]),
  );
}

export default function AdminPage() {
  const [users, setUsers] = useState([]);
  const [drafts, setDrafts] = useState({});
  const [odooUsers, setOdooUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const [addOpen, setAddOpen] = useState(false);
  const [addForm, setAddForm] = useState({ nom: "", email: "", motDePasse: "", role: "COMMERCIAL" });
  const [addError, setAddError] = useState("");
  const [addBusy, setAddBusy] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleteBusy, setDeleteBusy] = useState(false);

  const loadUsers = useCallback(async () => {
    const data = await adminApi.listUsers();
    const list = Array.isArray(data) ? data : [];
    setUsers(list);
    setDrafts(buildDrafts(list));
  }, []);

  useEffect(() => {
    let active = true;
    async function init() {
      setLoading(true);
      try {
        const [list, report] = await Promise.all([adminApi.listUsers(), odooApi.crmUsers()]);
        if (!active) return;
        const safeList = Array.isArray(list) ? list : [];
        setUsers(safeList);
        setDrafts(buildDrafts(safeList));
        setOdooUsers(report?.rows || []);
      } catch (err) {
        if (active) setError(err.message);
      } finally {
        if (active) setLoading(false);
      }
    }
    init();
    return () => {
      active = false;
    };
  }, []);

  const updateDraft = (id, field, value) => {
    setDrafts((prev) => ({
      ...prev,
      [id]: {
        ...(prev[id] || {}),
        [field]: value,
      },
    }));
  };

  const saveUser = async (id) => {
    setError("");
    setSuccess("");
    const draft = drafts[id] || {};
    try {
      await adminApi.updateRole(id, draft.role);
      await adminApi.updateOdooUser(id, draft.odooUserId ? Number(draft.odooUserId) : null);
      setSuccess("Utilisateur mis à jour.");
      await loadUsers();
    } catch (err) {
      setError(err.message);
    }
  };

  const openAdd = () => {
    setAddForm({ nom: "", email: "", motDePasse: "", role: "COMMERCIAL" });
    setAddError("");
    setAddOpen(true);
  };

  const submitAdd = async (event) => {
    event.preventDefault();
    setAddError("");
    setAddBusy(true);
    try {
      await adminApi.createUser({
        nom: addForm.nom.trim(),
        email: addForm.email.trim(),
        motDePasse: addForm.motDePasse,
        role: addForm.role,
      });
      setAddOpen(false);
      setSuccess("Utilisateur créé.");
      setError("");
      await loadUsers();
    } catch (err) {
      setAddError(err.message);
    } finally {
      setAddBusy(false);
    }
  };

  const confirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleteBusy(true);
    setError("");
    setSuccess("");
    try {
      await adminApi.deleteUser(deleteTarget.id);
      setDeleteTarget(null);
      setSuccess("Utilisateur supprimé.");
      await loadUsers();
    } catch (err) {
      setDeleteTarget(null);
      setError(err.message);
    } finally {
      setDeleteBusy(false);
    }
  };

  return (
    <>
      <section className="card">
        <div className="panel-head">
          <div>
            <h1 className="title">Gestion des utilisateurs</h1>
            <p className="sub">
              Modifiez les rôles et liez chaque commercial à son utilisateur Odoo.
            </p>
          </div>
          <button className="act" type="button" onClick={openAdd}>
            Ajouter utilisateur
          </button>
        </div>

        {loading ? (
          <Loading />
        ) : (
          <div className="admin-grid">
            {users.map((user) => {
              const draft = drafts[user.id] || { role: user.role, odooUserId: "" };
              const linkedKnown = odooUsers.some(
                (odooUser) => String(odooUser.id) === String(draft.odooUserId),
              );
              return (
                <div className="admin-row" key={user.id}>
                  <div className="admin-user">
                    <strong>{user.nom}</strong>
                    <small>{user.email}</small>
                  </div>
                  <div className="field">
                    <label htmlFor={`role-${user.id}`}>Rôle</label>
                    <select
                      id={`role-${user.id}`}
                      value={draft.role}
                      onChange={(event) => updateDraft(user.id, "role", event.target.value)}
                    >
                      {ROLE_OPTIONS.map((role) => (
                        <option key={role} value={role}>
                          {role}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="field">
                    <label htmlFor={`odoo-${user.id}`}>Utilisateur Odoo</label>
                    <select
                      id={`odoo-${user.id}`}
                      value={draft.odooUserId}
                      onChange={(event) => updateDraft(user.id, "odooUserId", event.target.value)}
                    >
                      <option value="">Non lié</option>
                      {!linkedKnown && draft.odooUserId && (
                        <option value={draft.odooUserId}>#{draft.odooUserId}</option>
                      )}
                      {odooUsers.map((odooUser) => (
                        <option key={odooUser.id} value={odooUser.id}>
                          {odooUser.name} (#{odooUser.id})
                        </option>
                      ))}
                    </select>
                  </div>
                  <button className="act" type="button" onClick={() => saveUser(user.id)}>
                    Enregistrer
                  </button>
                  <button
                    className="act act-danger"
                    type="button"
                    onClick={() => setDeleteTarget(user)}
                  >
                    Supprimer
                  </button>
                </div>
              );
            })}
          </div>
        )}
        <ErrorBox message={error} />
        {success && <div className="success">{success}</div>}
      </section>

      {addOpen && (
        <Modal
          title="Ajouter un utilisateur"
          onClose={() => setAddOpen(false)}
          footer={
            <>
              <button className="ghost" type="button" onClick={() => setAddOpen(false)}>
                Annuler
              </button>
              <button className="act" type="submit" form="add-user-form" disabled={addBusy}>
                {addBusy ? "Création…" : "Créer"}
              </button>
            </>
          }
        >
          <form id="add-user-form" className="modal-form" onSubmit={submitAdd}>
            <div className="field">
              <label htmlFor="addNom">Nom complet</label>
              <input
                id="addNom"
                value={addForm.nom}
                onChange={(event) => setAddForm((prev) => ({ ...prev, nom: event.target.value }))}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="addEmail">Email</label>
              <input
                id="addEmail"
                type="email"
                value={addForm.email}
                onChange={(event) => setAddForm((prev) => ({ ...prev, email: event.target.value }))}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="addPassword">Mot de passe (min. 8 caractères)</label>
              <input
                id="addPassword"
                type="password"
                minLength={8}
                value={addForm.motDePasse}
                onChange={(event) =>
                  setAddForm((prev) => ({ ...prev, motDePasse: event.target.value }))
                }
                required
              />
            </div>
            <div className="field">
              <label htmlFor="addRole">Rôle</label>
              <select
                id="addRole"
                value={addForm.role}
                onChange={(event) => setAddForm((prev) => ({ ...prev, role: event.target.value }))}
              >
                {ROLE_OPTIONS.map((role) => (
                  <option key={role} value={role}>
                    {role}
                  </option>
                ))}
              </select>
            </div>
            <ErrorBox message={addError} />
          </form>
        </Modal>
      )}

      {deleteTarget && (
        <Modal
          title="Supprimer l'utilisateur"
          onClose={() => setDeleteTarget(null)}
          footer={
            <>
              <button className="ghost" type="button" onClick={() => setDeleteTarget(null)}>
                Annuler
              </button>
              <button
                className="act act-danger"
                type="button"
                onClick={confirmDelete}
                disabled={deleteBusy}
              >
                {deleteBusy ? "Suppression…" : "Supprimer"}
              </button>
            </>
          }
        >
          <p className="modal-text">
            Voulez-vous vraiment supprimer <strong>{deleteTarget.nom}</strong> (
            {deleteTarget.email}) ?
          </p>
        </Modal>
      )}
    </>
  );
}
