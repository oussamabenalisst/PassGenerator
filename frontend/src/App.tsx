import { useEffect, useState } from "react";
import "./App.css";

type Role = number;
type User = {
  id_user: number;
  email: string;
  username: string;
  phone: string;
  date_created?: string | null;
  id_role: Role;
};
type Account = {
  id_account: number;
  account_type: string;
  account_username: string;
  account_pass?: string;
  date_created?: string | null;
  date_updated?: string | null;
};

const API = "http://localhost:7000";

function getStored(key: string) {
  return localStorage.getItem(key) || "";
}
function setStored(key: string, value: string) {
  if (value) localStorage.setItem(key, value);
  else localStorage.removeItem(key);
}

async function apiFetch(path: string, options: RequestInit = {}, token?: string) {
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
    ...(options.headers as Record<string, string> | undefined),
  };
  if (token) headers["Authorization"] = `Bearer ${token}`;
  const res = await fetch(`${API}${path}`, { ...options, headers });
  const data = await res.json().catch(() => null);
  return { res, data };
}

function App() {
  const [isRegister, setIsRegister] = useState(false);
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [message, setMessage] = useState("");
  const [messageType, setMessageType] = useState<"success" | "error" | "">("");

  const [accessToken, setAccessToken] = useState(getStored("pg_access"));
  const [refreshToken, setRefreshToken] = useState(getStored("pg_refresh"));
  const [currentUser, setCurrentUser] = useState<User | null>(null);
  const [myAccounts, setMyAccounts] = useState<Account[]>([]);
  const [loading, setLoading] = useState(false);

  const [adminUsers, setAdminUsers] = useState<User[]>([]);
  const [adminStats, setAdminStats] = useState<{ users: number; accounts: number } | null>(null);
  const [editingUser, setEditingUser] = useState<User | null>(null);
  const [editUserForm, setEditUserForm] = useState({ email: "", username: "", phone: "", password: "", id_role: "2" });

  const [accountForm, setAccountForm] = useState({ account_type: "", account_username: "", account_pass: "" });
  const [editingAccountId, setEditingAccountId] = useState<number | null>(null);
  const [showAccountPass, setShowAccountPass] = useState<number | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<{ kind: "user" | "account"; id: number } | null>(null);

  const inputStyle =
    "w-full rounded border border-gray-600 bg-gray-800 px-4 py-2.5 text-white outline-none transition-colors duration-150 placeholder:text-gray-500 focus:border-red-900 focus:ring-1 focus:ring-red-900";
  const smallInput =
    "w-full rounded border border-gray-600 bg-gray-800 px-2 py-1.5 text-sm text-white outline-none placeholder:text-gray-500 focus:border-red-900";
  const btn =
    "rounded bg-red-900 px-3 py-2 text-xs font-bold uppercase tracking-wide text-white transition-colors hover:bg-red-800 active:scale-[0.98] disabled:opacity-50";
  const btnGhost =
    "rounded border border-gray-600 px-3 py-2 text-xs font-bold uppercase tracking-wide text-gray-200 transition-colors hover:bg-gray-800 active:scale-[0.98]";

  function saveTokens(access: string, refresh: string) {
    setAccessToken(access);
    setRefreshToken(refresh);
    setStored("pg_access", access);
    setStored("pg_refresh", refresh);
  }

  function logout() {
    saveTokens("", "");
    setCurrentUser(null);
    setMyAccounts([]);
    setAdminUsers([]);
    setAdminStats(null);
    setMessage("");
    setMessageType("");
  }

  async function authFetch(path: string, options: RequestInit = {}) {
    let { res, data } = await apiFetch(path, options, accessToken);
    if (res.status === 401 && refreshToken) {
      const refresh = await apiFetch("/api/auth/refresh", {
        method: "POST",
        body: JSON.stringify({ refreshToken }),
      });
      if (refresh.res.ok && refresh.data?.accessToken) {
        const newAccess = refresh.data.accessToken as string;
        const newRefresh = (refresh.data.refreshToken as string) || refreshToken;
        saveTokens(newAccess, newRefresh);
        ({ res, data } = await apiFetch(path, options, newAccess));
      } else {
        logout();
      }
    }
    return { res, data };
  }

  async function loadProfile() {
    const { res, data } = await authFetch("/api/user/profile");
    if (!res.ok) {
      if (res.status === 401) logout();
      return null;
    }
    const u = data?.data?.user as User | undefined;
    const accounts = (data?.data?.accounts as Account[] | undefined) || [];
    if (u) {
      setCurrentUser(u);
      setMyAccounts(accounts);
      return u;
    }
    return null;
  }

  async function loadAdminData() {
    const [usersRes, statsRes] = await Promise.all([
      authFetch("/api/admin/users"),
      authFetch("/api/admin/accounts/number"),
    ]);
    if (usersRes.res.ok) setAdminUsers((usersRes.data?.users as User[]) || []);
    if (statsRes.res.ok) {
      const accountsCount = Number(statsRes.data?.number_of_accounts ?? 0);
      const usersCount = usersRes.res.ok ? ((usersRes.data?.users as User[]) || []).length : 0;
      setAdminStats({ users: usersCount, accounts: accountsCount });
    }
  }

  useEffect(() => {
    if (!accessToken) return;
    (async () => {
      setLoading(true);
      const u = await loadProfile();
      if (u && u.id_role === 1) await loadAdminData();
      setLoading(false);
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [accessToken]);

  async function handleSubmit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setMessage("");
    setMessageType("");
    const normalizedEmail = email.trim().toLowerCase();
    const normalizedPhone = phone.replace(/[\s-]/g, "").trim();

    try {
      if (isRegister) {
        if (password !== confirmPassword) {
          setMessage("Les mots de passe ne correspondent pas.");
          setMessageType("error");
          return;
        }
        const emailPrefix = normalizedEmail.split("@")[0] || "";
        if (!/^[a-zA-Z0-9_]{3,20}$/.test(emailPrefix)) {
          setMessage("La partie avant @ de l'e-mail doit contenir 3 à 20 caractères (lettres, chiffres ou _).");
          setMessageType("error");
          return;
        }
        if (!/^\+?[0-9]{7,15}$/.test(normalizedPhone)) {
          setMessage("Le numéro de téléphone est invalide.");
          setMessageType("error");
          return;
        }
        if (!/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$/.test(password)) {
          setMessage("Le mot de passe doit contenir au moins 8 caractères, une majuscule, une minuscule, un chiffre et un caractère spécial (@$!%*?&).");
          setMessageType("error");
          return;
        }
        const { res, data } = await apiFetch("/api/auth/register", {
          method: "POST",
          body: JSON.stringify({ email: normalizedEmail, phone: normalizedPhone, password }),
        });
        if (!res.ok) {
          setMessage(data?.message || "Échec de la création du compte.");
          setMessageType("error");
          return;
        }
        setMessage(data?.message || "Compte créé avec succès ! Vous pouvez maintenant vous connecter.");
        setMessageType("success");
        setIsRegister(false);
        setPassword("");
        setConfirmPassword("");
        setPhone("");
      } else {
        const { res, data } = await apiFetch("/api/auth/login", {
          method: "POST",
          body: JSON.stringify({ email: normalizedEmail, password }),
        });
        if (!res.ok) {
          setMessage(data?.message || "Échec de la connexion.");
          setMessageType("error");
          return;
        }
        const access = data?.accessToken as string;
        const refresh = data?.refreshToken as string;
        if (!access) {
          setMessage("Réponse de connexion invalide.");
          setMessageType("error");
          return;
        }
        saveTokens(access, refresh || "");
        setMessage("");
        setPassword("");
      }
    } catch {
      setMessage("Une erreur est survenue. Réessayez.");
      setMessageType("error");
    }
  }

  async function handleAddOrUpdateAccount(e: React.FormEvent) {
    e.preventDefault();
    if (!accountForm.account_type || !accountForm.account_username || !accountForm.account_pass) return;
    if (editingAccountId) {
      const { res, data } = await authFetch(`/api/user/accounts/${editingAccountId}`, {
        method: "PUT",
        body: JSON.stringify(accountForm),
      });
      if (!res.ok) {
        setMessage(data?.message || "Échec de la mise à jour du compte.");
        setMessageType("error");
        return;
      }
      setMessage("Compte mis à jour.");
      setMessageType("success");
    } else {
      const { res, data } = await authFetch("/api/user/accounts", {
        method: "POST",
        body: JSON.stringify(accountForm),
      });
      if (!res.ok) {
        setMessage(data?.message || "Échec de l'ajout du compte.");
        setMessageType("error");
        return;
      }
      setMessage("Compte ajouté.");
      setMessageType("success");
    }
    setAccountForm({ account_type: "", account_username: "", account_pass: "" });
    setEditingAccountId(null);
    await loadProfile();
  }

  async function handleDeleteAccount(id: number) {
    const { res, data } = await authFetch(`/api/user/accounts/${id}`, { method: "DELETE" });
    if (!res.ok) {
      setMessage(data?.message || "Échec de la suppression.");
      setMessageType("error");
      return;
    }
    if (editingAccountId === id) {
      setEditingAccountId(null);
      setAccountForm({ account_type: "", account_username: "", account_pass: "" });
    }
    setConfirmDelete(null);
    setMessage("Compte supprimé.");
    setMessageType("success");
    await loadProfile();
  }

  async function startEditAccount(acc: Account) {
    const { res, data } = await authFetch(`/api/user/accounts/${acc.id_account}`);
    if (res.ok && data?.data) {
      const d = data.data as Account;
      setEditingAccountId(d.id_account);
      setAccountForm({
        account_type: d.account_type || "",
        account_username: d.account_username || "",
        account_pass: d.account_pass || "",
      });
    } else {
      setEditingAccountId(acc.id_account);
      setAccountForm({
        account_type: acc.account_type || "",
        account_username: acc.account_username || "",
        account_pass: "",
      });
    }
  }

  function startEditUser(u: User) {
    setEditingUser(u);
    setEditUserForm({
      email: u.email || "",
      username: u.username || "",
      phone: u.phone || "",
      password: "",
      id_role: String(u.id_role ?? 2),
    });
  }

  async function handleUpdateUser(e: React.FormEvent) {
    e.preventDefault();
    if (!editingUser) return;
    const { res, data } = await authFetch(`/api/admin/users/${editingUser.id_user}`, {
      method: "PUT",
      body: JSON.stringify({
        email: editUserForm.email,
        username: editUserForm.username,
        phone: editUserForm.phone,
        password: editUserForm.password,
        id_role: Number(editUserForm.id_role),
      }),
    });
    if (!res.ok) {
      setMessage(data?.message || "Échec de la mise à jour de l'utilisateur.");
      setMessageType("error");
      return;
    }
    setMessage("Utilisateur mis à jour.");
    setMessageType("success");
    setEditingUser(null);
    await loadAdminData();
    await loadProfile();
  }

  async function handleDeleteUser(id: number) {
    const { res, data } = await authFetch(`/api/admin/users/${id}`, { method: "DELETE" });
    if (!res.ok) {
      setMessage(data?.message || "Échec de la suppression de l'utilisateur.");
      setMessageType("error");
      return;
    }
    setConfirmDelete(null);
    setMessage("Utilisateur supprimé.");
    setMessageType("success");
    await loadAdminData();
  }

  if (accessToken && currentUser) {
    const isAdmin = currentUser.id_role === 1;
    return (
      <div className="min-h-screen bg-[#000000] px-4 py-6 text-white font-sans">
        <div className="mx-auto max-w-6xl space-y-6">
          <div className="flex flex-col gap-3 rounded-lg border border-gray-700 bg-[#0a0a0a] p-4 md:flex-row md:items-center md:justify-between">
            <div>
              <h1 className="text-2xl font-bold tracking-tight">
                Pass<span className="text-red-900">Generator</span>
              </h1>
              <p className="text-xs text-gray-400">
                Connecté: <span className="text-gray-200">{currentUser.email}</span> ({isAdmin ? "Admin" : "Utilisateur"})
              </p>
            </div>
            <div className="flex gap-2">
              <button className={btnGhost} onClick={() => { loadProfile(); if (isAdmin) loadAdminData(); }}>Actualiser</button>
              <button className={btn} onClick={logout}>Déconnexion</button>
            </div>
          </div>

          {message && (
            <div className={`rounded border p-2 text-center text-xs font-medium ${messageType === "success" ? "border-green-900/40 bg-green-900/10 text-green-400" : "border-red-900/40 bg-red-900/10 text-red-400"}`}>
              {message}
            </div>
          )}

          {isAdmin && (
            <div className="grid gap-4 md:grid-cols-3">
              <div className="rounded-lg border border-gray-700 bg-[#0a0a0a] p-4">
                <p className="text-xs uppercase tracking-wider text-gray-400">Utilisateurs</p>
                <p className="mt-2 text-3xl font-bold text-red-400">{adminStats?.users ?? adminUsers.length}</p>
              </div>
              <div className="rounded-lg border border-gray-700 bg-[#0a0a0a] p-4">
                <p className="text-xs uppercase tracking-wider text-gray-400">Comptes enregistrés</p>
                <p className="mt-2 text-3xl font-bold text-red-400">{adminStats?.accounts ?? 0}</p>
              </div>
              <div className="rounded-lg border border-gray-700 bg-[#0a0a0a] p-4">
                <p className="text-xs uppercase tracking-wider text-gray-400">Mes comptes</p>
                <p className="mt-2 text-3xl font-bold text-red-400">{myAccounts.length}</p>
              </div>
            </div>
          )}

          {isAdmin && (
            <div className="rounded-lg border border-gray-700 bg-[#0a0a0a] p-4">
              <div className="mb-4 flex items-center justify-between">
                <h2 className="text-lg font-semibold">Gestion des utilisateurs</h2>
                <span className="text-xs text-gray-400">{adminUsers.length} utilisateur(s)</span>
              </div>

              {editingUser && (
                <form onSubmit={handleUpdateUser} className="mb-4 grid gap-2 rounded border border-gray-700 bg-black/40 p-3 md:grid-cols-6">
                  <input className={smallInput} placeholder="Email" value={editUserForm.email} onChange={(e) => setEditUserForm({ ...editUserForm, email: e.target.value })} />
                  <input className={smallInput} placeholder="Username" value={editUserForm.username} onChange={(e) => setEditUserForm({ ...editUserForm, username: e.target.value })} />
                  <input className={smallInput} placeholder="Phone" value={editUserForm.phone} onChange={(e) => setEditUserForm({ ...editUserForm, phone: e.target.value })} />
                  <input className={smallInput} placeholder="Nouveau mot de passe (optionnel)" type="password" value={editUserForm.password} onChange={(e) => setEditUserForm({ ...editUserForm, password: e.target.value })} />
                  <select className={smallInput} value={editUserForm.id_role} onChange={(e) => setEditUserForm({ ...editUserForm, id_role: e.target.value })}>
                    <option value="1">Admin</option>
                    <option value="2">User</option>
                  </select>
                  <div className="flex gap-2">
                    <button type="submit" className={btn}>Enregistrer</button>
                    <button type="button" className={btnGhost} onClick={() => setEditingUser(null)}>Annuler</button>
                  </div>
                </form>
              )}

              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-gray-700 text-xs uppercase text-gray-400">
                    <tr>
                      <th className="py-2 pr-2">ID</th>
                      <th className="py-2 pr-2">Email</th>
                      <th className="py-2 pr-2">Username</th>
                      <th className="py-2 pr-2">Téléphone</th>
                      <th className="py-2 pr-2">Rôle</th>
                      <th className="py-2 pr-2">Créé</th>
                      <th className="py-2">Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {adminUsers.map((u) => (
                      <tr key={u.id_user} className="border-b border-gray-800 align-top">
                        <td className="py-2 pr-2 text-gray-300">{u.id_user}</td>
                        <td className="py-2 pr-2">{u.email}</td>
                        <td className="py-2 pr-2">{u.username}</td>
                        <td className="py-2 pr-2">{u.phone}</td>
                        <td className="py-2 pr-2">{u.id_role === 1 ? "Admin" : "User"}</td>
                        <td className="py-2 pr-2 text-xs text-gray-400">{u.date_created ? String(u.date_created) : "-"}</td>
                          <td className="py-2">
                            <div className="flex gap-2">
                              <button className={btnGhost} onClick={() => startEditUser(u)}>Modifier</button>
                              {confirmDelete?.kind === "user" && confirmDelete.id === u.id_user ? (
                                <>
                                  <button className={btn} onClick={() => handleDeleteUser(u.id_user)}>Confirmer</button>
                                  <button className={btnGhost} onClick={() => setConfirmDelete(null)}>Annuler</button>
                                </>
                              ) : (
                                <button className={btn} onClick={() => setConfirmDelete({ kind: "user", id: u.id_user })}>Supprimer</button>
                              )}
                            </div>
                          </td>
                      </tr>
                    ))}
                    {adminUsers.length === 0 && (
                      <tr><td className="py-4 text-gray-500" colSpan={7}>Aucun utilisateur.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          <div className="rounded-lg border border-gray-700 bg-[#0a0a0a] p-4">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-lg font-semibold">Mes comptes enregistrés</h2>
              <span className="text-xs text-gray-400">{myAccounts.length} compte(s)</span>
            </div>

            <form onSubmit={handleAddOrUpdateAccount} className="mb-4 grid gap-2 md:grid-cols-4">
              <input className={smallInput} placeholder="Type (ex: Gmail)" value={accountForm.account_type} onChange={(e) => setAccountForm({ ...accountForm, account_type: e.target.value })} required />
              <input className={smallInput} placeholder="Identifiant / username" value={accountForm.account_username} onChange={(e) => setAccountForm({ ...accountForm, account_username: e.target.value })} required />
              <input className={smallInput} placeholder="Mot de passe du compte" value={accountForm.account_pass} onChange={(e) => setAccountForm({ ...accountForm, account_pass: e.target.value })} required />
              <div className="flex gap-2">
                <button type="submit" className={btn}>{editingAccountId ? "Mettre à jour" : "Ajouter"}</button>
                {editingAccountId && (
                  <button type="button" className={btnGhost} onClick={() => { setEditingAccountId(null); setAccountForm({ account_type: "", account_username: "", account_pass: "" }); }}>Annuler</button>
                )}
              </div>
            </form>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-gray-700 text-xs uppercase text-gray-400">
                  <tr>
                    <th className="py-2 pr-2">Type</th>
                    <th className="py-2 pr-2">Username</th>
                    <th className="py-2 pr-2">Mot de passe</th>
                    <th className="py-2 pr-2">Créé</th>
                    <th className="py-2">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {myAccounts.map((a) => (
                    <tr key={a.id_account} className="border-b border-gray-800 align-top">
                      <td className="py-2 pr-2">{a.account_type}</td>
                      <td className="py-2 pr-2">{a.account_username}</td>
                      <td className="py-2 pr-2 font-mono text-xs">
                        {showAccountPass === a.id_account ? (a.account_pass || "—") : "••••••••"}
                        <button className="ml-2 text-red-400 hover:text-red-300" type="button" onClick={() => setShowAccountPass(showAccountPass === a.id_account ? null : a.id_account)}>
                          {showAccountPass === a.id_account ? "Masquer" : "Voir"}
                        </button>
                      </td>
                      <td className="py-2 pr-2 text-xs text-gray-400">{a.date_created ? String(a.date_created) : "-"}</td>
                        <td className="py-2">
                          <div className="flex gap-2">
                            <button className={btnGhost} onClick={() => startEditAccount(a)}>Modifier</button>
                            {confirmDelete?.kind === "account" && confirmDelete.id === a.id_account ? (
                              <>
                                <button className={btn} onClick={() => handleDeleteAccount(a.id_account)}>Confirmer</button>
                                <button className={btnGhost} onClick={() => setConfirmDelete(null)}>Annuler</button>
                              </>
                            ) : (
                              <button className={btn} onClick={() => setConfirmDelete({ kind: "account", id: a.id_account })}>Supprimer</button>
                            )}
                          </div>
                        </td>
                    </tr>
                  ))}
                  {myAccounts.length === 0 && (
                    <tr><td className="py-4 text-gray-500" colSpan={5}>Aucun compte enregistré.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#000000] px-4 py-8 text-white font-sans">
      <div className="w-full max-w-md rounded-lg border border-gray-700 bg-[#0a0a0a] p-6 md:p-8 shadow-lg">
        <div className="mb-6 text-center">
          <h1 className="text-2xl font-bold tracking-tight text-white">
            Pass<span className="text-red-900">Generator</span>
          </h1>
          <p className="mt-2 text-xs text-gray-400">
            {isRegister ? "Créez votre compte pour commencer" : "Bienvenue ! Connectez-vous à votre compte"}
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">Adresse e-mail</label>
            <input type="email" placeholder="exemple@email.com" value={email} onChange={(e) => setEmail(e.target.value)} className={inputStyle} required />
          </div>

          {isRegister && (
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">Numéro de téléphone</label>
              <input type="tel" placeholder="+216 XX XXX XXX" value={phone} onChange={(e) => setPhone(e.target.value)} className={inputStyle} required />
            </div>
          )}

          <div>
            <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">Mot de passe</label>
            <input type="password" placeholder="Entrez votre mot de passe" value={password} onChange={(e) => setPassword(e.target.value)} className={inputStyle} required minLength={8} />
          </div>

          {isRegister && (
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">Confirmer le mot de passe</label>
              <input type="password" placeholder="Confirmez votre mot de passe" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} className={inputStyle} required minLength={8} />
            </div>
          )}

          {message && (
            <div className={`rounded border p-2 text-center text-xs font-medium ${messageType === "success" ? "border-green-900/40 bg-green-900/10 text-green-400" : "border-red-900/40 bg-red-900/10 text-red-400"}`}>
              {message}
            </div>
          )}

          <button type="submit" className="w-full rounded bg-red-900 py-3 font-bold text-white transition-colors duration-150 hover:bg-red-800 active:scale-[0.98] uppercase tracking-wide text-xs" disabled={loading}>
            {loading ? "..." : isRegister ? "Créer le compte" : "Se connecter"}
          </button>
        </form>

        <p className="mt-6 text-center text-xs text-gray-500">
          {isRegister ? "Vous avez déjà un compte ?" : "Vous n'avez pas de compte ?"}
          <button type="button" onClick={() => { setIsRegister(!isRegister); setMessage(""); setMessageType(""); }} className="ml-1 font-bold text-red-400 hover:text-red-300">
            {isRegister ? "Se connecter" : "Créer un compte"}
          </button>
        </p>

        <p className="mt-6 text-center text-[10px] text-gray-600 uppercase tracking-wider">© 2026 PassGenerator.</p>
      </div>
    </div>
  );
}

export default App;
