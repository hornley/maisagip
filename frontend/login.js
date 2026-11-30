const form = document.getElementById("login-form");
const username = document.getElementById("username");
const password = document.getElementById("password");
const submit = document.getElementById("login-submit");
const error = document.getElementById("login-error");

async function isSignedIn() {
  try {
    const response = await fetch("/auth/me", { cache: "no-store" });
    return response.ok;
  } catch {
    return false;
  }
}

void isSignedIn().then((signedIn) => {
  if (signedIn) window.location.replace("/");
});

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  error.classList.add("hidden");
  submit.disabled = true;
  submit.textContent = "Signing in…";
  try {
    const response = await fetch("/auth/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username: username.value, password: password.value }),
    });
    if (!response.ok) throw new Error("invalid credentials");
    // Credentials and the returned CSRF token stay in this request/page only.
    await response.json();
    password.value = "";
    window.location.assign("/");
  } catch {
    password.value = "";
    error.classList.remove("hidden");
    password.focus();
  } finally {
    submit.disabled = false;
    submit.innerHTML = 'Sign in <span aria-hidden="true">→</span>';
  }
});
