import { useState } from "react";
import { btn, btnGhost, smallInput } from "../ui";
import type { Account, ConfirmDelete, MessageType } from "../types";

type Props = {
  accounts: Account[];
  confirmDelete: ConfirmDelete;
  onAddOrUpdate: (form: { account_type: string; account_username: string; account_pass: string }, editingId: number | null) => Promise<void>;
  onDelete: (id: number) => Promise<void>;
  onStartEdit: (acc: Account) => Promise<void>;
  onCancelEdit: () => void;
  onAskDelete: (id: number) => void;
  onCancelDelete: () => void;
  setMessage: (m: string) => void;
  setMessageType: (t: MessageType) => void;
  editingAccountId: number | null;
  accountForm: { account_type: string; account_username: string; account_pass: string };
  setAccountForm: (f: { account_type: string; account_username: string; account_pass: string }) => void;
};

function rand(max: number) {
  if (typeof crypto !== "undefined" && crypto.getRandomValues) {
    const buf = new Uint32Array(1);
    crypto.getRandomValues(buf);
    return buf[0] % max;
  }
  return Math.floor(Math.random() * max);
}

function buildPassword(length: number) {
  const len = Math.min(255, Math.max(10, Math.floor(length) || 16));
  const lower = "abcdefghijklmnopqrstuvwxyz";
  const upper = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
  const digits = "0123456789";
  const symbols = "!@#$%^&*()-_=+[]{};:,.<>?/\\|`~\"'";
  const all = lower + upper + digits + symbols;
  const pick = (s: string) => s[rand(s.length)];
  const chars = [pick(lower), pick(upper), pick(digits), pick(symbols)];
  for (let i = chars.length; i < len; i++) chars.push(pick(all));
  for (let i = chars.length - 1; i > 0; i--) {
    const j = rand(i + 1);
    [chars[i], chars[j]] = [chars[j], chars[i]];
  }
  return chars.join("");
}

export default function AccountsPanel({
  accounts,
  confirmDelete,
  onAddOrUpdate,
  onDelete,
  onStartEdit,
  onCancelEdit,
  onAskDelete,
  onCancelDelete,
  editingAccountId,
  accountForm,
  setAccountForm,
}: Props) {
  const [showAccountPass, setShowAccountPass] = useState<number | null>(null);
  const [passLen, setPassLen] = useState(16);

  function generatePassword() {
    const len = Math.min(255, Math.max(10, Number(passLen) || 16));
    setPassLen(len);
    setAccountForm({ ...accountForm, account_pass: buildPassword(len) });
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!accountForm.account_type || !accountForm.account_username || !accountForm.account_pass) return;
    await onAddOrUpdate(accountForm, editingAccountId);
  }

  return (
    <section className="rounded-xl border border-gray-700 bg-[#0a0a0a] p-4 sm:p-5">
      <div className="mb-4 flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <h2 className="text-lg font-semibold">Mes comptes enregistrés</h2>
        <span className="text-xs text-gray-400">{accounts.length} compte(s)</span>
      </div>

      <form onSubmit={handleSubmit} className="mb-4 grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-4">
        <label className="block min-w-0">
          <span className="mb-1 block text-xs font-semibold uppercase tracking-wider text-gray-400">Type</span>
          <input className={smallInput} placeholder="Ex: Gmail" value={accountForm.account_type} onChange={(e) => setAccountForm({ ...accountForm, account_type: e.target.value })} required />
        </label>
        <label className="block min-w-0">
          <span className="mb-1 block text-xs font-semibold uppercase tracking-wider text-gray-400">Identifiant</span>
          <input className={smallInput} placeholder="Identifiant / username" value={accountForm.account_username} onChange={(e) => setAccountForm({ ...accountForm, account_username: e.target.value })} required />
        </label>
        <div className="block min-w-0 md:col-span-2 xl:col-span-1">
          <span className="mb-1 block text-xs font-semibold uppercase tracking-wider text-gray-400">Mot de passe</span>
          <input className={smallInput} placeholder="Mot de passe du compte" value={accountForm.account_pass} onChange={(e) => setAccountForm({ ...accountForm, account_pass: e.target.value })} required maxLength={255} />
          <div className="mt-2 flex flex-col gap-2 sm:flex-row sm:items-center">
            <label className="flex items-center gap-2 text-xs text-gray-400">
              <span className="whitespace-nowrap">Longueur</span>
              <input
                type="number"
                min={10}
                max={255}
                value={passLen}
                onChange={(e) => setPassLen(Number(e.target.value))}
                className={smallInput + " max-w-24"}
                title="Longueur (10-255)"
              />
            </label>
            <button type="button" className={btnGhost} onClick={generatePassword}>Générer</button>
          </div>
        </div>
        <div className="flex flex-col gap-2 sm:flex-row md:items-end xl:flex-col xl:justify-end">
          <button type="submit" className={btn}>{editingAccountId ? "Mettre à jour" : "Ajouter"}</button>
          {editingAccountId && (
            <button type="button" className={btnGhost} onClick={onCancelEdit}>Annuler</button>
          )}
        </div>
      </form>

      <div className="overflow-x-auto">
        <table className="min-w-[760px] w-full text-left text-sm">
          <thead className="border-b border-gray-700 text-xs uppercase text-gray-400">
            <tr>
              <th className="px-2 py-3">Type</th>
              <th className="px-2 py-3">Username</th>
              <th className="px-2 py-3">Mot de passe</th>
              <th className="px-2 py-3">Créé</th>
              <th className="px-2 py-3">Actions</th>
            </tr>
          </thead>
          <tbody>
            {accounts.map((a) => (
              <tr key={a.id_account} className="border-b border-gray-800 align-top">
                <td className="px-2 py-3">{a.account_type}</td>
                <td className="px-2 py-3 break-all">{a.account_username}</td>
                <td className="px-2 py-3 font-mono text-xs">
                  <div className="flex min-w-[180px] flex-col gap-1 sm:flex-row sm:items-center sm:gap-2">
                    <span className="break-all">{showAccountPass === a.id_account ? (a.account_pass || "—") : "••••••••"}</span>
                    <button className="self-start text-red-400 hover:text-red-300" type="button" onClick={() => setShowAccountPass(showAccountPass === a.id_account ? null : a.id_account)}>
                      {showAccountPass === a.id_account ? "Masquer" : "Voir"}
                    </button>
                  </div>
                </td>
                <td className="px-2 py-3 text-xs text-gray-400 whitespace-nowrap">{a.date_created ? String(a.date_created) : "-"}</td>
                <td className="px-2 py-3">
                  <div className="flex flex-wrap gap-2">
                    <button className={btnGhost} onClick={() => onStartEdit(a)}>Modifier</button>
                    {confirmDelete?.kind === "account" && confirmDelete.id === a.id_account ? (
                      <>
                        <button className={btn} onClick={() => onDelete(a.id_account)}>Confirmer</button>
                        <button className={btnGhost} onClick={onCancelDelete}>Annuler</button>
                      </>
                    ) : (
                      <button className={btn} onClick={() => onAskDelete(a.id_account)}>Supprimer</button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
            {accounts.length === 0 && (
              <tr><td className="px-2 py-6 text-gray-500" colSpan={5}>Aucun compte enregistré.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </section>
  );
}
