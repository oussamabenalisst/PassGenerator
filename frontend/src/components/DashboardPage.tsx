import { btn, btnGhost } from "../ui";
import type { User } from "../types";
import AdminPanel from "./AdminPanel";
import AccountsPanel from "./AccountsPanel";
import type { Account, ConfirmDelete, MessageType } from "../types";

type Props = {
  currentUser: User;
  message: string;
  messageType: MessageType;
  adminUsers: User[];
  adminStats: { users: number; accounts: number } | null;
  myAccounts: Account[];
  editingUser: User | null;
  editUserForm: { email: string; username: string; phone: string; password: string; id_role: string };
  setEditUserForm: (f: { email: string; username: string; phone: string; password: string; id_role: string }) => void;
  editingAccountId: number | null;
  accountForm: { account_type: string; account_username: string; account_pass: string };
  setAccountForm: (f: { account_type: string; account_username: string; account_pass: string }) => void;
  confirmDelete: ConfirmDelete;
  onRefresh: () => void;
  onLogout: () => void;
  onStartEditUser: (u: User) => void;
  onCancelEditUser: () => void;
  onUpdateUser: (e: React.FormEvent) => Promise<void>;
  onDeleteUser: (id: number) => Promise<void>;
  onAddOrUpdateAccount: (form: { account_type: string; account_username: string; account_pass: string }, editingId: number | null) => Promise<void>;
  onDeleteAccount: (id: number) => Promise<void>;
  onStartEditAccount: (acc: Account) => Promise<void>;
  onCancelEditAccount: () => void;
  onAskDelete: (kind: "user" | "account", id: number) => void;
  onCancelDelete: () => void;
  setMessage: (m: string) => void;
  setMessageType: (t: MessageType) => void;
};

export default function DashboardPage(props: Props) {
  const { currentUser } = props;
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
            <button className={btnGhost} onClick={props.onRefresh}>Actualiser</button>
            <button className={btn} onClick={props.onLogout}>Déconnexion</button>
          </div>
        </div>

        {props.message && (
          <div className={`rounded border p-2 text-center text-xs font-medium ${props.messageType === "success" ? "border-green-900/40 bg-green-900/10 text-green-400" : "border-red-900/40 bg-red-900/10 text-red-400"}`}>
            {props.message}
          </div>
        )}

        {isAdmin && (
          <AdminPanel
            adminUsers={props.adminUsers}
            adminStats={props.adminStats}
            myAccountsCount={props.myAccounts.length}
            editingUser={props.editingUser}
            editUserForm={props.editUserForm}
            setEditUserForm={props.setEditUserForm}
            onStartEdit={props.onStartEditUser}
            onCancelEdit={props.onCancelEditUser}
            onUpdateUser={props.onUpdateUser}
            onDeleteUser={props.onDeleteUser}
            confirmDelete={props.confirmDelete}
            onAskDelete={(id) => props.onAskDelete("user", id)}
            onCancelDelete={props.onCancelDelete}
          />
        )}

        <AccountsPanel
          accounts={props.myAccounts}
          confirmDelete={props.confirmDelete}
          onAddOrUpdate={props.onAddOrUpdateAccount}
          onDelete={props.onDeleteAccount}
          onStartEdit={props.onStartEditAccount}
          onCancelEdit={props.onCancelEditAccount}
          onAskDelete={(id) => props.onAskDelete("account", id)}
          onCancelDelete={props.onCancelDelete}
          setMessage={props.setMessage}
          setMessageType={props.setMessageType}
          editingAccountId={props.editingAccountId}
          accountForm={props.accountForm}
          setAccountForm={props.setAccountForm}
        />
      </div>
    </div>
  );
}
