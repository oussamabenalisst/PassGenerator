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
          <p className="mt-2 text-3xl font-bold text-red-400">{myAccountsCount}</p>
        </div>
      </div>

      <div className="rounded-lg border border-gray-700 bg-[#0a0a0a] p-4">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-semibold">Gestion des utilisateurs</h2>
          <span className="text-xs text-gray-400">{adminUsers.length} utilisateur(s)</span>
        </div>

        {editingUser && (
          <form onSubmit={onUpdateUser} className="mb-4 grid gap-2 rounded border border-gray-700 bg-black/40 p-3 md:grid-cols-6">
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
              <button type="button" className={btnGhost} onClick={onCancelEdit}>Annuler</button>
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
                <tr><td className="py-4 text-gray-500" colSpan={7}>Aucun utilisateur.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}
