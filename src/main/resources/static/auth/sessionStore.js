/* Phase 11 — real JWT session. Shape: { token, customer: { id, name, email, role } } */
const KEY = "BANK_SESSION";
export const ROLES = ["ADMIN", "TELLER", "CUSTOMER"];

export const sessionStore = {
  get() {
    try { return JSON.parse(localStorage.getItem(KEY)); } catch { return null; }
  },
  set(session) {
    localStorage.setItem(KEY, JSON.stringify(session));
    window.dispatchEvent(new CustomEvent("session-changed"));
  },
  clear() {
    localStorage.removeItem(KEY);
    window.dispatchEvent(new CustomEvent("session-changed"));
  },
  isAuthenticated() { return !!this.get()?.token; },
  getToken() { return this.get()?.token || null; },
  getCustomer() { return this.get()?.customer || null; },
  getRole() { return this.get()?.customer?.role || null; },
  hasRole(...roles) {
    if (!roles.length) return true;
    const r = this.getRole();
    return !!r && roles.includes(r);
  },
};
