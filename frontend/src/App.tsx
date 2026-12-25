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
    "w-full rounded border border-gray-600 bg-gray-800 px-4 py-2.5 text-white outline-none transition-colors duration-150 placeholder:text-gray-500 focus:border-red-900 focus:ring-1 focus:ring-red-900";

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
          setMessage(
            "La partie avant @ de l'e-mail doit contenir 3 à 20 caractères (lettres, chiffres ou _).",
          );
          setMessageType("error");
          return;
        }

        if (!/^\+?[0-9]{7,15}$/.test(normalizedPhone)) {
          setMessage("Le numéro de téléphone est invalide.");
          setMessageType("error");
          return;
        }

        if (
          !/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$/.test(
            password,
          )
        ) {
          setMessage(
            "Le mot de passe doit contenir au moins 8 caractères, une majuscule, une minuscule, un chiffre et un caractère spécial (@$!%*?&).",
          );
          setMessageType("error");
          return;
        }

        const response = await fetch(
          "http://localhost:7000/api/auth/register",
          {
            method: "POST",
            headers: {
              "Content-Type": "application/json",
            },
            body: JSON.stringify({
              email: normalizedEmail,
              phone: normalizedPhone,
              password,
            }),
          },
        );

        const data = await response.json().catch(() => null);

        if (!response.ok) {
          setMessage(data?.message || "Échec de la création du compte.");
          setMessageType("error");
          return;
        }

        setMessage(
          data?.message ||
            "Compte créé avec succès ! Vous pouvez maintenant vous connecter.",
        );
        setMessageType("success");

        setIsRegister(false);
        setPassword("");
        setConfirmPassword("");
        setPhone("");
      } else {
        // validation for login
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail)) {
          setMessage("L'adresse e-mail est invalide.");
          setMessageType("error");
          return;
        }
        if (
          !/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$/.test(
            password,
          )
        ) {
          setMessage(
            "Le mot de passe doit contenir au moins 8 caractères, une majuscule, une minuscule, un chiffre et un caractère spécial (@$!%*?&).",
          );
          setMessageType("error");
          return;
        }
        const response = await fetch("http://localhost:7000/api/auth/login", {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            email: normalizedEmail,
            password,
          }),
        });

        const data = await response.json().catch(() => null);

        if (!response.ok) {
          setMessage(data?.message || "Échec de la connexion.");
          setMessageType("error");
          return;
        }

        setMessage(data?.message || "Connexion réussie ! Bienvenue.");
        setMessageType("success");
      }
    } catch {
      setMessage("Une erreur est survenue. Réessayez.");
      setMessageType("error");
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#000000] px-4 py-8 text-white font-sans">
      <div className="w-full max-w-md rounded-lg border border-gray-700 bg-[#0a0a0a] p-6 md:p-8 shadow-lg">
        {/* Header */}
        <div className="mb-6 text-center">
          <h1 className="text-2xl font-bold tracking-tight text-white">
            Pass<span className="text-red-900">Generator</span>
          </h1>
          <p className="mt-2 text-xs text-gray-400">
            {isRegister
              ? "Créez votre compte pour commencer"
              : "Bienvenue ! Connectez-vous à votre compte"}
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">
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
              <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">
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
            <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">
              Mot de passe
            </label>
            <input
              type="password"
              placeholder="Entrez votre mot de passe"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className={inputStyle}
              required
              minLength={8}
            />
          </div>

          {isRegister && (
            <div>
              <label className="mb-1.5 block text-xs font-semibold text-gray-400 uppercase tracking-wider">
                Confirmer le mot de passe
              </label>
              <input
                type="password"
                placeholder="Confirmez votre mot de passe"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                className={inputStyle}
                required
                minLength={8}
              />
            </div>
          )}

          {message && (
            <div
              className={`rounded border p-2 text-center text-xs font-medium ${
                messageType === "success"
                  ? "border-green-900/40 bg-green-900/10 text-green-400"
                  : "border-red-900/40 bg-red-900/10 text-red-400"
              }`}
            >
              {message}
            </div>
          )}

          <button
            type="submit"
            className="w-full rounded bg-red-900 py-3 font-bold text-white transition-colors duration-150 hover:bg-red-800 active:scale-[0.98] uppercase tracking-wide text-xs"
          >
            {isRegister ? "Créer le compte" : "Se connecter"}
          </button>
        </form>

        <p className="mt-6 text-center text-xs text-gray-500">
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
            className="ml-1 font-bold text-red-400 hover:text-red-300"
          >
            {isRegister ? "Se connecter" : "Créer un compte"}
          </button>
        </p>

        <p className="mt-6 text-center text-[10px] text-gray-600 uppercase tracking-wider">
          © 2026 PassGenerator.
        </p>
      </div>
    </div>
  );
}

export default App;
