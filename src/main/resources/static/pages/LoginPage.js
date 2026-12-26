
/*
 * Phase 7 — Login Page
 *
 * Uses the Phase 6 mock API and form utilities.
 * Real authentication and JWT handling are deferred to Phase 11.
 */

import api from "../api/bankApi.js";
import forms from "../js/forms.js";
import { sessionStore } from "../auth/sessionStore.js";

export function LoginPage({ outlet, query, router }) {
  outlet.innerHTML = `
    <section class="auth-shell" style="min-height: auto;">
      <div class="auth-card">
        <div class="brand">
          <span class="brand-mark">O</span>
          OOP Bank
        </div>

        <h1>Welcome back</h1>
        <p>Sign in to access your banking dashboard.</p>

        <form id="login-form" novalidate>
          <div class="field">
            <label for="email">Email address</label>
            <input
              id="email"
              type="email"
              placeholder="alice@mail.com"
              autocomplete="username"
            />
          </div>

          <div class="field">
            <label for="password">Password</label>
            <input
              id="password"
              type="password"
              placeholder="Enter your password"
              autocomplete="current-password"
            />
            <span class="hint">Demo: alice@mail.com / alice123</span>
          </div>

          <div class="field">
            <label for="role">Session role (Milestone 1 switcher)</label>
            <select id="role">
              <option value="CUSTOMER">CUSTOMER</option>
              <option value="TELLER">TELLER</option>
              <option value="ADMIN">ADMIN</option>
            </select>
          </div>

          <div
            id="form-error"
            class="banner"
            role="alert"
            hidden
          ></div>

          <button class="btn block" type="submit">
            Sign in
          </button>
        </form>
      </div>
    </section>
  `;

  const form = outlet.querySelector("#login-form");
  const email = outlet.querySelector("#email");
  const pass = outlet.querySelector("#password");
  const role = outlet.querySelector("#role");
  const banner = outlet.querySelector("#form-error");
  const submit = form.querySelector("button[type=submit]");

  const fields = {
    email,
    password: pass,
  };

  const onSubmit = async (event) => {
    event.preventDefault();

    forms.showBanner(banner, "error", "");

    Object.values(fields).forEach((input) => {
      forms.setFieldError(input, null);
    });

    let valid = true;

    for (const [name, input] of Object.entries(fields)) {
      const error = forms.validateField(name, input.value);

      if (error) {
        forms.setFieldError(input, error);
        valid = false;
      }
    }

    if (!valid) {
      return forms.showBanner(
        banner,
        "error",
        "Fix the highlighted fields."
      );
    }

    form.dataset.state = "loading";
    forms.setLoading(submit, true);

    try {
      const response = await api.auth.login(
        email.value,
        pass.value
      );

      response.customer.role = role.value;

      sessionStore.set({
        token: response.token,
        customer: response.customer,
      });

      const next = query.get("next") || "/accounts";

      router.navigate(
        next.startsWith("/") ? next : "/" + next,
        { replace: true }
      );
    } catch (error) {
      form.dataset.state = "error";

      const message = forms.messageFor(
        error.code,
        error.message
      );

      forms.showBanner(banner, "error", message);

      if (error.field && fields[error.field]) {
        forms.setFieldError(fields[error.field], message);
      }
    } finally {
      forms.setLoading(submit, false);
    }
  };

  form.addEventListener("submit", onSubmit);

  return () => {
    form.removeEventListener("submit", onSubmit);
  };
}
