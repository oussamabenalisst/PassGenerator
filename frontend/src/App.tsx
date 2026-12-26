import { useEffect, useState } from "react";
import "./App.css";
import { apiFetch, getStored, setStored } from "./api";
import AuthPage from "./components/AuthPage";
import DashboardPage from "./components/DashboardPage";
import type { Account, ConfirmDelete, MessageType, User } from "./types";

function App() {
  const [message, setMessage] = useState("");
  const [messageType, setMessageType] = useState<MessageType>("");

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
  const [confirmDelete, setConfirmDelete] = useState<ConfirmDelete>(null);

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

  async function handleAddOrUpdateAccount(form: { account_type: string; account_username: string; account_pass: string }, editingId: number | null) {
    if (editingId) {
      const { res, data } = await authFetch(`/api/user/accounts/${editingId}`, {
        method: "PUT",
        body: JSON.stringify(form),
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
        body: JSON.stringify(form),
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

  function handleLogin(access: string, refresh: string) {
    saveTokens(access, refresh);
    setMessage("");
  }

  async function refresh() {
    const u = await loadProfile();
    if (u && u.id_role === 1) await loadAdminData();
  }

  if (accessToken && currentUser) {
    return (
      <DashboardPage
        currentUser={currentUser}
        message={message}
        messageType={messageType}
        adminUsers={adminUsers}
        adminStats={adminStats}
        myAccounts={myAccounts}
        editingUser={editingUser}
        editUserForm={editUserForm}
        setEditUserForm={setEditUserForm}
        editingAccountId={editingAccountId}
        accountForm={accountForm}
        setAccountForm={setAccountForm}
        confirmDelete={confirmDelete}
        onRefresh={refresh}
        onLogout={logout}
        onStartEditUser={startEditUser}
        onCancelEditUser={() => setEditingUser(null)}
        onUpdateUser={handleUpdateUser}
        onDeleteUser={handleDeleteUser}
        onAddOrUpdateAccount={handleAddOrUpdateAccount}
        onDeleteAccount={handleDeleteAccount}
        onStartEditAccount={startEditAccount}
        onCancelEditAccount={() => { setEditingAccountId(null); setAccountForm({ account_type: "", account_username: "", account_pass: "" }); }}
        onAskDelete={(kind, id) => setConfirmDelete({ kind, id })}
        onCancelDelete={() => setConfirmDelete(null)}
        setMessage={setMessage}
        setMessageType={setMessageType}
      />
    );
  }

  return <AuthPage loading={loading} onLogin={handleLogin} />;
}

export default App;
