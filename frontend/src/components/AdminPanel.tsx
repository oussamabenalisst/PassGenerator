import { btn, btnGhost, smallInput } from "../ui";
import type { ConfirmDelete, User } from "../types";

type Props = {
  adminUsers: User[];
  adminStats: { users: number; accounts: number } | null;
  myAccountsCount: number;
  editingUser: User | null;
  editUserForm: { email: string; username: string; phone: string; password: string; id_role: string };
  setEditUserForm: (f: { email: string; username: string; phone: string; password: string; id_role: string }) => void;
  onStartEdit: (u: User) => void;
  onCancelEdit: () => void;
  onUpdateUser: (e: React.FormEvent) => Promise<void>;
  onDeleteUser: (id: number) => Promise<void>;
  confirmDelete: ConfirmDelete;
  onAskDelete: (id: number) => void;
  onCancelDelete: () => void;
};

export default function AdminPanel({
  adminUsers,
  adminStats,
  myAccountsCount,
  editingUser,
  editUserForm,
  setEditUserForm,
  onStartEdit,
  onCancelEdit,
  onUpdateUser,
  onDeleteUser,
  confirmDelete,
  onAskDelete,
  onCancelDelete,
}: Props) {
  return (
    <>
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <div className="rounded-xl border border-gray-700 bg-[#0a0a0a] p-4 sm:p-5">
          <p className="text-xs uppercase tracking-wider text-gray-400">Utilisateurs</p>
          <p className="mt-2 text-3xl font-bold text-red-400">{adminStats?.users ?? adminUsers.length}</p>
        </div>
        <div className="rounded-xl border border-gray-700 bg-[#0a0a0a] p-4 sm:p-5">
          <p className="text-xs uppercase tracking-wider text-gray-400">Comptes enregistrés</p>
          <p className="mt-2 text-3xl font-bold text-red-400">{adminStats?.accounts ?? 0}</p>
        </div>
        <div className="rounded-xl border border-gray-700 bg-[#0a0a0a] p-4 sm:p-5 sm:col-span-2 xl:col-span-1">
          <p className="text-xs uppercase tracking-wider text-gray-400">Mes comptes</p>
          <p className="mt-2 text-3xl font-bold text-red-400">{myAccountsCount}</p>
        </div>
      </div>

      <section className="rounded-xl border border-gray-700 bg-[#0a0a0a] p-4 sm:p-5">
        <div className="mb-4 flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
          <h2 className="text-lg font-semibold">Gestion des utilisateurs</h2>
          <span className="text-xs text-gray-400">{adminUsers.length} utilisateur(s)</span>
        </div>

        {editingUser && (
          <form onSubmit={onUpdateUser} className="mb-4 grid grid-cols-1 gap-3 rounded-lg border border-gray-700 bg-black/40 p-3 sm:grid-cols-2 xl:grid-cols-6">
            <input className={smallInput} placeholder="Email" value={editUserForm.email} onChange={(e) => setEditUserForm({ ...editUserForm, email: e.target.value })} />
            <input className={smallInput} placeholder="Username" value={editUserForm.username} onChange={(e) => setEditUserForm({ ...editUserForm, username: e.target.value })} />
            <input className={smallInput} placeholder="Phone" value={editUserForm.phone} onChange={(e) => setEditUserForm({ ...editUserForm, phone: e.target.value })} />
            <input className={smallInput} placeholder="Nouveau mot de passe (optionnel)" type="password" value={editUserForm.password} onChange={(e) => setEditUserForm({ ...editUserForm, password: e.target.value })} />
            <select className={smallInput} value={editUserForm.id_role} onChange={(e) => setEditUserForm({ ...editUserForm, id_role: e.target.value })}>
              <option value="1">Admin</option>
              <option value="2">User</option>
            </select>
            <div className="flex flex-col gap-2 sm:flex-row xl:flex-col">
              <button type="submit" className={btn}>Enregistrer</button>
              <button type="button" className={btnGhost} onClick={onCancelEdit}>Annuler</button>
            </div>
          </form>
        )}

        <div className="overflow-x-auto">
          <table className="min-w-[860px] w-full text-left text-sm">
            <thead className="border-b border-gray-700 text-xs uppercase text-gray-400">
              <tr>
                <th className="px-2 py-3">ID</th>
                <th className="px-2 py-3">Email</th>
                <th className="px-2 py-3">Username</th>
                <th className="px-2 py-3">Téléphone</th>
                <th className="px-2 py-3">Rôle</th>
                <th className="px-2 py-3">Créé</th>
                <th className="px-2 py-3">Actions</th>
              </tr>
            </thead>
            <tbody>
              {adminUsers.map((u) => (
                <tr key={u.id_user} className="border-b border-gray-800 align-top">
                  <td className="px-2 py-3 text-gray-300">{u.id_user}</td>
                  <td className="px-2 py-3 break-all">{u.email}</td>
                  <td className="px-2 py-3 break-words">{u.username}</td>
                  <td className="px-2 py-3 whitespace-nowrap">{u.phone}</td>
                  <td className="px-2 py-3">{u.id_role === 1 ? "Admin" : "User"}</td>
                  <td className="px-2 py-3 text-xs text-gray-400 whitespace-nowrap">{u.date_created ? String(u.date_created) : "-"}</td>
                  <td className="px-2 py-3">
                    <div className="flex flex-wrap gap-2">
                      <button className={btnGhost} onClick={() => onStartEdit(u)}>Modifier</button>
                      {confirmDelete?.kind === "user" && confirmDelete.id === u.id_user ? (
                        <>
                          <button className={btn} onClick={() => onDeleteUser(u.id_user)}>Confirmer</button>
                          <button className={btnGhost} onClick={onCancelDelete}>Annuler</button>
                        </>
                      ) : (
                        <button className={btn} onClick={() => onAskDelete(u.id_user)}>Supprimer</button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
              {adminUsers.length === 0 && (
                <tr><td className="px-2 py-6 text-gray-500" colSpan={7}>Aucun utilisateur.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
