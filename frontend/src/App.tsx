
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
    "w-full rounded-xl border border-gray-700 bg-gray-900/80 px-4 py-3 text-white outline-none transition placeholder:text-gray-500 focus:border-violet-500 focus:ring-2 focus:ring-violet-500/20";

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
        localStorage.getItem("passgenerator_accounts") || "{}"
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
          JSON.stringify(accounts)
        );

        setMessage("Compte créé avec succès ! Vous pouvez maintenant vous connecter.");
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
    <div className="flex min-h-screen items-center justify-center bg-[#09090f] px-4 py-10 text-white">
      <div className="w-full max-w-md rounded-3xl border border-gray-800 bg-[#12121c] p-8 shadow-2xl shadow-violet-950/30">

        <div className="mb-8 text-center">
          <h1 className="text-3xl font-bold tracking-tight">
            PassGenerator
          </h1>

          <p className="mt-2 text-sm text-gray-400">
            {isRegister
              ? "Create your account to get started"
              : "Welcome back! Please login to your account"}
          </p>
        </div>

        <form onSubmit={handleSubmit} className="space-y-5">

          <div>
            <label className="mb-2 block text-sm font-medium text-gray-300">
              Email Address
            </label>

            <input
              type="email"
              placeholder="example@email.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className={inputStyle}
              required
            />
          </div>

          {isRegister && (
            <div>
              <label className="mb-2 block text-sm font-medium text-gray-300">
                Phone Number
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
            <label className="mb-2 block text-sm font-medium text-gray-300">
              Password
            </label>

            <input
              type="password"
              placeholder="Enter your password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className={inputStyle}
              required
              minLength={6}
            />
          </div>

          {isRegister && (
            <div>
              <label className="mb-2 block text-sm font-medium text-gray-300">
                Confirm Password
              </label>

              <input
                type="password"
                placeholder="Confirm your password"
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
              className={`rounded-xl border p-3 text-center text-sm ${
                messageType === "success"
                  ? "border-green-500/30 bg-green-500/10 text-green-300"
                  : "border-red-500/30 bg-red-500/10 text-red-300"
              }`}
            >
              {message}
            </div>
          )}

          <button
            type="submit"
            className="w-full rounded-xl bg-violet-600 py-3.5 font-semibold text-white shadow-lg shadow-violet-600/20 transition hover:bg-violet-500 active:scale-[0.98]"
          >
            {isRegister ? "Create Account" : "Login"}
          </button>

        </form>

        <p className="mt-7 text-center text-sm text-gray-400">
          {isRegister
            ? "Already have an account?"
            : "Don't have an account?"}

          <button
            type="button"
            onClick={() => {
              setIsRegister(!isRegister);
              setMessage("");
              setMessageType("");
            }}
            className="ml-1 font-semibold text-violet-400 hover:text-violet-300"
          >
            {isRegister ? "Login" : "Register"}
          </button>
        </p>

        <p className="mt-6 text-center text-xs text-gray-600">
          © 2026 PassGenerator. All rights reserved.
        </p>

      </div>
    </div>
  );
}

export default App;
