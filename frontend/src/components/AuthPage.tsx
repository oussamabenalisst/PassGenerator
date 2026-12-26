import { useState } from "react";
import { apiFetch } from "../api";
import { inputStyle } from "../ui";
import type { MessageType } from "../types";

type Props = {
  loading: boolean;
  onLogin: (access: string, refresh: string) => void;
};

export default function AuthPage({ loading: externalLoading, onLogin }: Props) {
  const [isRegister, setIsRegister] = useState(false);
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [message, setMessage] = useState("");
  const [messageType, setMessageType] = useState<MessageType>("");
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    setMessage("");
    setMessageType("");
    const normalizedEmail = email.trim().toLowerCase();
    const normalizedPhone = phone.replace(/[\s-]/g, "").trim();

    try {
      setSubmitting(true);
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
        onLogin(access, refresh || "");
        setMessage("");
        setPassword("");
      }
    } catch {
      setMessage("Une erreur est survenue. Réessayez.");
      setMessageType("error");
    } finally {
      setSubmitting(false);
    }
  }

  const busy = submitting || externalLoading;

  return (
    <div className="flex min-h-dvh items-center justify-center bg-black px-4 py-8 text-white sm:px-6">
      <div className="w-full max-w-md rounded-xl border border-gray-700 bg-[#0a0a0a] p-5 shadow-lg sm:p-8">
        <div className="mb-6 text-center">
          <h1 className="text-2xl font-bold tracking-tight text-white sm:text-3xl">
            Pass<span className="text-red-900">Generator</span>
          </h1>
          <p className="mt-2 text-sm text-gray-400">
            {isRegister ? "Créez votre compte pour commencer" : "Bienvenue ! Connectez-vous à votre compte"}
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-semibold uppercase tracking-wider text-gray-400">Adresse e-mail</label>
            <input type="email" placeholder="exemple@email.com" value={email} onChange={(e) => setEmail(e.target.value)} className={inputStyle} required />
          </div>

          {isRegister && (
            <div>
              <label className="mb-1.5 block text-xs font-semibold uppercase tracking-wider text-gray-400">Numéro de téléphone</label>
              <input type="tel" placeholder="+216 XX XXX XXX" value={phone} onChange={(e) => setPhone(e.target.value)} className={inputStyle} required />
            </div>
          )}

          <div>
            <label className="mb-1.5 block text-xs font-semibold uppercase tracking-wider text-gray-400">Mot de passe</label>
            <input type="password" placeholder="Entrez votre mot de passe" value={password} onChange={(e) => setPassword(e.target.value)} className={inputStyle} required minLength={8} />
          </div>

          {isRegister && (
            <div>
              <label className="mb-1.5 block text-xs font-semibold uppercase tracking-wider text-gray-400">Confirmer le mot de passe</label>
              <input type="password" placeholder="Confirmez votre mot de passe" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} className={inputStyle} required minLength={8} />
            </div>
          )}

          {message && (
            <div className={`rounded-md border p-3 text-center text-sm font-medium ${messageType === "success" ? "border-green-900/40 bg-green-900/10 text-green-400" : "border-red-900/40 bg-red-900/10 text-red-400"}`}>
              {message}
            </div>
          )}

          <button type="submit" className="w-full rounded-md bg-red-900 py-3 text-xs font-bold uppercase tracking-wide text-white transition-colors duration-150 hover:bg-red-800 active:scale-[0.98] disabled:opacity-50" disabled={busy}>
            {busy ? "..." : isRegister ? "Créer le compte" : "Se connecter"}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-gray-500">
          {isRegister ? "Vous avez déjà un compte ?" : "Vous n'avez pas de compte ?"}
          <button type="button" onClick={() => { setIsRegister(!isRegister); setMessage(""); setMessageType(""); }} className="ml-1 font-bold text-red-400 hover:text-red-300">
            {isRegister ? "Se connecter" : "Créer un compte"}
          </button>
        </p>

        <p className="mt-6 text-center text-[10px] uppercase tracking-wider text-gray-600">© 2026 PassGenerator.</p>
      </div>
    </div>
  );
}
