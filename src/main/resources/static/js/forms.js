(function () {
  "use strict";

  // Error code → user-facing message
  const ERROR_MESSAGES = {
    ACCOUNT_NOT_FOUND: "That account number doesn't exist.",
    INSUFFICIENT_FUNDS:
      "Not enough funds — minimum balance or overdraft limit would be exceeded.",
    INVALID_AMOUNT:
      "Amount must be a positive number with at most two decimals.",
    VALIDATION_ERROR: "Please check the highlighted field.",
    DUPLICATE_EMAIL:
      "A customer with this email already exists.",
    UNAUTHORIZED: "Invalid email or password.",
    NETWORK_ERROR:
      "Cannot reach the server. Check your connection.",
    NOT_IMPLEMENTED: "This action is not available yet.",
    HTTP_500: "Server error. Please try again."
  };

  function messageFor(code, fallback) {
    return ERROR_MESSAGES[code] ||
      fallback ||
      "Something went wrong.";
  }

  // Field validation rules
  const rules = {
    amount: v => {
      if (v === "" || v == null) {
        return "Amount is required.";
      }

      const n = Number(v);

      if (!isFinite(n) || n <= 0) {
        return "Amount must be greater than 0.";
      }

      if (Math.round(n * 100) !== n * 100) {
        return "At most 2 decimal places.";
      }

      return null;
    },

    accountNumber: v => {
      if (!v) {
        return "Account number is required.";
      }

      if (!/^ACC\d{4,}$/.test(v)) {
        return "Format: ACC1000 (ACC + 4+ digits).";
      }

      return null;
    },

    email: v => {
      if (!v) {
        return "Email is required.";
      }

      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v)) {
        return "Enter a valid email.";
      }

      return null;
    },

    password: v => {
      if (!v) {
        return "Password is required.";
      }

      if (v.length < 8) {
        return "At least 8 characters.";
      }

      return null;
    }
  };

  function validateField(field, value) {
    return rules[field] ? rules[field](value) : null;
  }

  function setFieldError(input, message) {
    if (!input) return;

    const wrap = input.closest(".field");
    if (!wrap) return;

    let el = wrap.querySelector(".field-error");

    if (!el) {
      el = document.createElement("div");
      el.className = "field-error";
      el.setAttribute("role", "alert");
      el.id = (input.id || "field") + "-error";

      wrap.appendChild(el);
      input.setAttribute("aria-describedby", el.id);
    }

    if (message) {
      el.textContent = message;
      el.hidden = false;
      input.setAttribute("aria-invalid", "true");
    } else {
      el.textContent = "";
      el.hidden = true;
      input.removeAttribute("aria-invalid");
    }
  }

  function showBanner(el, kind, text) {
    if (!el) return;

    el.className = "banner banner--" + kind;
    el.textContent = text || "";
    el.hidden = !text;
  }

  function setLoading(button, loading) {
    if (!button) return;

    button.disabled = loading;

    if (!button.dataset.label) {
      button.dataset.label = button.textContent;
    }

    button.textContent = loading
      ? "Working…"
      : button.dataset.label;
  }

  function newIdempotencyKey() {
    if (crypto.randomUUID) {
      return crypto.randomUUID();
    }

    return "idem-" + Date.now() + "-" +
      Math.random().toString(36).slice(2);
  }

  window.forms = {
    ERROR_MESSAGES,
    messageFor,
    validateField,
    setFieldError,
    showBanner,
    setLoading,
    newIdempotencyKey
  };
})();