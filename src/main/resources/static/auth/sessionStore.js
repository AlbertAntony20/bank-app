/*
 * Phase 7 — Mock session store
 *
 * Session shape:
 * {
 *   token,
 *   customer: { id, name, email, role }
 * }
 *
 * Real JWT refresh is deferred to Phase 11.
 */

const KEY = "BANK_SESSION";

export const ROLES = ["ADMIN", "TELLER", "CUSTOMER"];

export const sessionStore = {
  get() {
    try {
      return JSON.parse(localStorage.getItem(KEY));
    } catch {
      return null;
    }
  },

  set(session) {
    localStorage.setItem(KEY, JSON.stringify(session));
    window.dispatchEvent(new CustomEvent("session-changed"));
  },

  clear() {
    localStorage.removeItem(KEY);
    window.dispatchEvent(new CustomEvent("session-changed"));
  },

  isAuthenticated() {
    return !!this.get()?.customer;
  },

  getCustomer() {
    return this.get()?.customer || null;
  },

  getRole() {
    return this.get()?.customer?.role || null;
  },

  hasRole(...roles) {
    if (!roles.length) return true;

    const role = this.getRole();
    return !!role && roles.includes(role);
  },
};