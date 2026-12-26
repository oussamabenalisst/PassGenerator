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
    <div className="rounded-lg border border-gray-700 bg-[#0a0a0a] p-4">
      <div className="mb-4 flex items-center justify-between">
        <h2 className="text-lg font-semibold">Mes comptes enregistrés</h2>
        <span className="text-xs text-gray-400">{accounts.length} compte(s)</span>
      </div>

      <form onSubmit={handleSubmit} className="mb-4 grid gap-2 md:grid-cols-4">
        <input className={smallInput} placeholder="Type (ex: Gmail)" value={accountForm.account_type} onChange={(e) => setAccountForm({ ...accountForm, account_type: e.target.value })} required />
        <input className={smallInput} placeholder="Identifiant / username" value={accountForm.account_username} onChange={(e) => setAccountForm({ ...accountForm, account_username: e.target.value })} required />
        <div className="space-y-1">
          <input className={smallInput} placeholder="Mot de passe du compte" value={accountForm.account_pass} onChange={(e) => setAccountForm({ ...accountForm, account_pass: e.target.value })} required maxLength={255} />
          <div className="flex items-center gap-2">
            <input
              type="number"
              min={10}
              max={255}
              value={passLen}
              onChange={(e) => setPassLen(Number(e.target.value))}
              className={smallInput + " w-24"}
              title="Longueur (10-255)"
            />
            <button type="button" className={btnGhost} onClick={generatePassword}>Générer</button>
          </div>
        </div>
        <div className="flex gap-2">
          <button type="submit" className={btn}>{editingAccountId ? "Mettre à jour" : "Ajouter"}</button>
          {editingAccountId && (
            <button type="button" className={btnGhost} onClick={onCancelEdit}>Annuler</button>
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
            {accounts.map((a) => (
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
              <tr><td className="py-4 text-gray-500" colSpan={5}>Aucun compte enregistré.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
