import { useState } from "react";
import "./App.css";

function App() {
  const [isRegister, setIsRegister] = useState(false);
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [message, setMessage] = useState("");
  const [messageType, setMessageType] = useState<"success" | "error" | "">("");

  const inputStyle =
    "w-full rounded-xl border border-gray-700 bg-gray-900/60 px-4 py-3.5 text-white outline-none transition-all duration-200 placeholder:text-gray-500 focus:border-red-900 focus:ring-2 focus:ring-red-900/20 focus:bg-gray-900/90";

  async function hashPassword(value: string) {
    const data = new TextEncoder().encode(value);
    const hash = await crypto.subtle.digest("SHA-256", data);

    return Array.from(new Uint8Array(hash))
      .map((byte) => byte.toString(16).padStart(2, "0"))
      .join("");
  }

  async function handleSubmit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();

    setMessage("");
    setMessageType("");

    const normalizedEmail = email.trim().toLowerCase();

    try {
      const accounts = JSON.parse(
        localStorage.getItem("passgenerator_accounts") || "{}",
      );

      if (isRegister) {
        if (password !== confirmPassword) {
          setMessage("Les mots de passe ne correspondent pas.");
          setMessageType("error");
          return;
        }

        if (accounts[normalizedEmail]) {
          setMessage("Ce compte existe déjà. Connectez-vous.");
          setMessageType("error");
          return;
        }

        accounts[normalizedEmail] = {
          phone,
          passwordHash: await hashPassword(password),
        };

        localStorage.setItem(
          "passgenerator_accounts",
          JSON.stringify(accounts),
        );

        setMessage(
          "Compte créé avec succès ! Vous pouvez maintenant vous connecter.",
        );
        setMessageType("success");

        setIsRegister(false);
        setPassword("");
        setConfirmPassword("");
        setPhone("");
      } else {
        const account = accounts[normalizedEmail];

        if (!account) {
          setMessage("Aucun compte trouvé. Veuillez créer un compte d'abord.");
          setMessageType("error");
          return;
        }

        const enteredPasswordHash = await hashPassword(password);

        if (account.passwordHash !== enteredPasswordHash) {
          setMessage("Mot de passe incorrect.");
          setMessageType("error");
          return;
        }

        setMessage("Connexion réussie ! Bienvenue.");
        setMessageType("success");
      }
    } catch {
      setMessage("Une erreur est survenue. Réessayez.");
      setMessageType("error");
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#050505] px-4 py-12 text-white font-sans">
      {/* Decorative background elements */}
      <div className="fixed top-0 left-0 w-full h-full overflow-hidden pointer-events-none z-0">
        <div className="absolute top-[-10%] left-[-10%] w-[40%] h-[40%] bg-red-900/10 rounded-full blur-[120px]"></div>
        <div className="absolute bottom-[-10%] right-[-10%] w-[40%] h-[40%] bg-red-900/5 rounded-full blur-[120px]"></div>
      </div>

      <div className="relative z-10 w-full max-w-md rounded-[2rem] border border-red-900/40 bg-[#0a0a0a]/80 p-8 md:p-12 shadow-2xl shadow-red-900/20 backdrop-blur-md">
        {/* Header */}
        <div className="mb-10 text-center">
          <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-red-900 text-white mb-4 shadow-lg shadow-red-900/40">
            <span className="text-2xl font-bold">P</span>
          </div>
          <h1 className="text-3xl font-extrabold tracking-tight text-white">
            Pass<span className="text-red-900">Generator</span>
          </h1>
          <p className="mt-3 text-sm text-gray-400">
            {isRegister
              ? "Créez votre compte pour commencer"
              : "Bienvenue ! Connectez-vous à votre compte"}
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-6">
          <div>
            <label className="mb-2 block text-sm font-semibold text-gray-300 uppercase tracking-wider">
              Adresse e-mail
            </label>
            <input
              type="email"
              placeholder="exemple@email.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className={inputStyle}
              required
            />
          </div>

          {isRegister && (
            <div>
              <label className="mb-2 block text-sm font-semibold text-gray-300 uppercase tracking-wider">
                Numéro de téléphone
              </label>
              <input
                type="tel"
                placeholder="+216 XX XXX XXX"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className={inputStyle}
                required
              />
            </div>
          )}

          <div>
            <label className="mb-2 block text-sm font-semibold text-gray-300 uppercase tracking-wider">
              Mot de passe
            </label>
            <input
              type="password"
              placeholder="Entrez votre mot de passe"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className={inputStyle}
              required
              minLength={6}
            />
          </div>

          {isRegister && (
            <div>
              <label className="mb-2 block text-sm font-semibold text-gray-300 uppercase tracking-wider">
                Confirmer le mot de passe
              </label>
              <input
                type="password"
                placeholder="Confirmez votre mot de passe"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                className={inputStyle}
                required
                minLength={6}
              />
            </div>
          )}

          {message && (
            <div
              className={`rounded-xl border p-3.5 text-center text-sm font-medium transition-all duration-200 ${
                messageType === "success"
                  ? "border-red-900/30 bg-red-900/5 text-red-400"
                  : "border-red-900/30 bg-red-900/5 text-red-400"
              }`}
            >
              {message}
            </div>
          )}

          <button
            type="submit"
            className="w-full rounded-xl bg-red-900 py-4 font-bold text-white shadow-lg shadow-red-900/25 transition-all duration-200 hover:bg-red-800 hover:shadow-red-900/40 active:scale-[0.97] uppercase tracking-wide text-sm"
          >
            {isRegister ? "Créer le compte" : "Se connecter"}
          </button>
        </form>

        <p className="mt-10 text-center text-sm text-gray-500">
          {isRegister
            ? "Vous avez déjà un compte ?"
            : "Vous n'avez pas de compte ?"}
          <button
            type="button"
            onClick={() => {
              setIsRegister(!isRegister);
              setMessage("");
              setMessageType("");
            }}
            className="ml-2 font-bold text-red-400 hover:text-red-300 transition-colors"
          >
            {isRegister ? "Se connecter" : "Créer un compte"}
          </button>
        </p>

        <p className="mt-8 text-center text-xs text-gray-600 uppercase tracking-wider">
          © 2026 PassGenerator. Tous droits réservés.
        </p>
      </div>
    </div>
  );
}

export default App;
