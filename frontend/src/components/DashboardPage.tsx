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
    <div className="min-h-dvh bg-black px-4 py-4 text-white sm:px-6 sm:py-6">
      <div className="mx-auto flex w-full max-w-7xl flex-col gap-4 sm:gap-6">
        <header className="flex flex-col gap-4 rounded-xl border border-gray-700 bg-[#0a0a0a] p-4 sm:p-5 lg:flex-row lg:items-center lg:justify-between">
          <div className="min-w-0">
            <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
              Pass<span className="text-red-900">Generator</span>
            </h1>
            <p className="mt-1 break-words text-sm text-gray-400">
              Connecté : <span className="text-gray-200">{currentUser.email}</span>
              <span className="ml-2 inline-flex rounded-full border border-gray-700 px-2 py-0.5 text-[11px] uppercase tracking-wide text-gray-300">
                {isAdmin ? "Admin" : "Utilisateur"}
              </span>
            </p>
          </div>
          <div className="flex flex-col gap-2 sm:flex-row sm:flex-wrap">
            <button className={btnGhost} onClick={props.onRefresh}>Actualiser</button>
            <button className={btn} onClick={props.onLogout}>Déconnexion</button>
          </div>
        </header>

        {props.message && (
          <div className={`rounded-md border px-4 py-3 text-center text-sm font-medium ${props.messageType === "success" ? "border-green-900/40 bg-green-900/10 text-green-400" : "border-red-900/40 bg-red-900/10 text-red-400"}`}>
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
