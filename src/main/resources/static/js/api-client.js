
/* Phase 5 — typed API client with mock/http switch.
 *
 * @typedef {Object} Account
 * @property {string} accountNumber
 * @property {string} customerId
 * @property {"SAVINGS"|"CURRENT"} accountType
 * @property {number} balance
 * @property {number|null} overdraftLimit
 *
 * @typedef {Object} Transaction
 * @property {number} id
 * @property {string} accountNumber
 * @property {"DEPOSIT"|"WITHDRAW"|"TRANSFER_IN"|"TRANSFER_OUT"|"INTEREST"} type
 * @property {number} amount
 * @property {number} balanceAfter
 * @property {string} description
 * @property {string} createdAt
 *
 * @typedef {Object} ApiErrorPayload
 * @property {string} code
 * @property {string} message
 * @property {string|null} field
 */

(function () {
  "use strict";

  const API_MODE = new URLSearchParams(location.search).get("mode")
                || localStorage.getItem("API_MODE")
                || "mock";

  const API_BASE = "/api";
  const idempotencyCache = new Map();

  class ApiError extends Error {
    constructor(code, message, field = null, status = 0) {
      super(message);
      this.name = "ApiError";
      this.code = code;
      this.field = field;
      this.status = status;
    }
  }

  // Save mock database changes to sessionStorage.
  function persistMockDb() {
    if (
      API_MODE === "mock" &&
      typeof window.saveMockDb === "function"
    ) {
      window.saveMockDb();
    }
  }

  // Mock router
  function mockRequest(method, path, body, headers) {
    const [p, qs] = path.split("?");
    const q = new URLSearchParams(qs || "");
    const db = window.MOCK_DB;
    const m = method.toUpperCase();

    const findAcc = n =>
      db.accounts.find(a => a.accountNumber === n);

    if (m === "POST" && p === "/auth/login") {
      const c = db.customers.find(x => x.email === body.email);

      if (!c || body.password !== "alice123") {
        throw new ApiError(
          "UNAUTHORIZED",
          "Invalid email or password",
          "password",
          401
        );
      }

      return {
        token: "mock-token-" + c.id,
        customer: {
          id: c.id,
          name: c.name,
          email: c.email,
          role: c.role
        }
      };
    }

    if (m === "GET" && p === "/accounts") {
      return db.accounts.map(withCustomer);
    }

    if (m === "GET" && /^\/accounts\/[^/]+$/.test(p)) {
      const num = p.split("/")[2];
      const acc = findAcc(num);

      if (!acc) {
        throw new ApiError(
          "ACCOUNT_NOT_FOUND",
          `Account not found: ${num}`,
          "accountNumber",
          404
        );
      }

      return withCustomer(acc);
    }

    if (m === "GET" && /^\/accounts\/[^/]+\/transactions$/.test(p)) {
      const num = p.split("/")[2];

      if (!findAcc(num)) {
        throw new ApiError(
          "ACCOUNT_NOT_FOUND",
          `Account not found: ${num}`,
          "accountNumber",
          404
        );
      }

      return db.transactions.filter(t => t.accountNumber === num);
    }

    // Deposit
    if (m === "POST" && p === "/transactions/deposit") {
      const acc = findAcc(body.accountNumber);

      if (!acc) {
        throw new ApiError(
          "ACCOUNT_NOT_FOUND",
          `Account not found: ${body.accountNumber}`,
          "accountNumber",
          404
        );
      }

      validateAmount(body.amount);
      acc.balance += body.amount;

      const tx = record(acc, "DEPOSIT", body.amount, "Deposit");

      persistMockDb();

      return { account: acc, transaction: tx };
    }

    // Withdrawal
    if (m === "POST" && p === "/transactions/withdraw") {
      const acc = findAcc(body.accountNumber);

      if (!acc) {
        throw new ApiError(
          "ACCOUNT_NOT_FOUND",
          `Account not found: ${body.accountNumber}`,
          "accountNumber",
          404
        );
      }

      validateAmount(body.amount);

      const minBal = acc.accountType === "SAVINGS"
        ? 1000
        : -(acc.overdraftLimit || 0);

      if (acc.balance - body.amount < minBal) {
        throw new ApiError(
          "INSUFFICIENT_FUNDS",
          acc.accountType === "SAVINGS"
            ? `Withdrawal denied: minimum balance of ${minBal} must be maintained`
            : `Overdraft limit of ${acc.overdraftLimit} exceeded`,
          "amount",
          422
        );
      }

      acc.balance -= body.amount;

      const tx = record(acc, "WITHDRAW", body.amount, "Withdrawal");

      persistMockDb();

      return { account: acc, transaction: tx };
    }

    // Transfer
    if (m === "POST" && p === "/transactions/transfer") {
      const key = headers && headers["Idempotency-Key"];

      if (key && idempotencyCache.has(key)) {
        return idempotencyCache.get(key);
      }

      const from = findAcc(body.fromAccount);
      const to = findAcc(body.toAccount);

      if (!from) {
        throw new ApiError(
          "ACCOUNT_NOT_FOUND",
          `Account not found: ${body.fromAccount}`,
          "fromAccount",
          404
        );
      }

      if (!to) {
        throw new ApiError(
          "ACCOUNT_NOT_FOUND",
          `Account not found: ${body.toAccount}`,
          "toAccount",
          404
        );
      }

      if (from.accountNumber === to.accountNumber) {
        throw new ApiError(
          "VALIDATION_ERROR",
          "Cannot transfer to the same account",
          "toAccount",
          400
        );
      }

      validateAmount(body.amount);

      const minBal = from.accountType === "SAVINGS"
        ? 1000
        : -(from.overdraftLimit || 0);

      if (from.balance - body.amount < minBal) {
        throw new ApiError(
          "INSUFFICIENT_FUNDS",
          "Insufficient funds for transfer",
          "amount",
          422
        );
      }

      from.balance -= body.amount;
      to.balance += body.amount;

      const txOut = record(
        from,
        "TRANSFER_OUT",
        body.amount,
        `Transfer to ${to.accountNumber}`
      );

      const txIn = record(
        to,
        "TRANSFER_IN",
        body.amount,
        `Transfer from ${from.accountNumber}`
      );

      persistMockDb();

      const result = { from, to, txOut, txIn };

      if (key) {
        idempotencyCache.set(key, result);
      }

      return result;
    }

    // Savings interest
    if (m === "POST" && /^\/accounts\/[^/]+\/interest$/.test(p)) {
      const num = p.split("/")[2];
      const acc = findAcc(num);

      if (!acc) {
        throw new ApiError(
          "ACCOUNT_NOT_FOUND",
          `Account not found: ${num}`,
          "accountNumber",
          404
        );
      }

      if (acc.accountType !== "SAVINGS") {
        throw new ApiError(
          "VALIDATION_ERROR",
          "Interest applies only to savings accounts",
          "accountNumber",
          400
        );
      }

      const interest = acc.balance * 0.04;
      acc.balance += interest;

      const tx = record(
        acc,
        "INTEREST",
        interest,
        "Annual interest @ 4%"
      );

      persistMockDb();

      return { account: acc, interest, transaction: tx };
    }

    // High-value accounts
    if (m === "GET" && p === "/reports/high-value") {
      const t = parseFloat(q.get("threshold") || "0");

      return db.accounts
        .filter(a => a.balance >= t)
        .sort((a, b) => b.balance - a.balance)
        .map(withCustomer);
    }

    // Totals by account type
    if (m === "GET" && p === "/reports/totals-by-type") {
      return db.accounts.reduce((acc, a) => {
        acc[a.accountType] =
          (acc[a.accountType] || 0) + a.balance;

        return acc;
      }, {});
    }

    // Deposits by account type
    if (m === "GET" && p === "/reports/deposits-by-type") {
      const out = {};

      db.transactions
        .filter(t => t.type === "DEPOSIT")
        .forEach(t => {
          const acc = findAcc(t.accountNumber);

          if (acc) {
            out[acc.accountType] =
              (out[acc.accountType] || 0) + t.amount;
          }
        });

      return out;
    }

    // Top transactions
    if (m === "GET" && p === "/reports/top-transactions") {
      const n = parseInt(q.get("n") || "5", 10);

      return [...db.transactions]
        .sort((a, b) => b.amount - a.amount)
        .slice(0, n);
    }

    throw new ApiError(
      "NOT_IMPLEMENTED",
      `Mock route missing: ${method} ${path}`,
      null,
      501
    );
  }

  // Amount validation
  function validateAmount(amount) {
    if (
      typeof amount !== "number" ||
      !isFinite(amount) ||
      amount <= 0
    ) {
      throw new ApiError(
        "INVALID_AMOUNT",
        "Amount must be positive",
        "amount",
        400
      );
    }

    if (Math.round(amount * 100) !== amount * 100) {
      throw new ApiError(
        "INVALID_AMOUNT",
        "Amount can have at most 2 decimal places",
        "amount",
        400
      );
    }
  }

  // Record transaction
  function record(acc, type, amount, desc) {
    const tx = {
      id: window.MOCK_DB.nextTxId++,
      accountNumber: acc.accountNumber,
      type,
      amount,
      balanceAfter: acc.balance,
      description: desc,
      createdAt: new Date().toISOString()
    };

    window.MOCK_DB.transactions.push(tx);

    return tx;
  }

  // Attach customer details to account
  function withCustomer(a) {
    const c = window.MOCK_DB.customers.find(
      x => x.id === a.customerId
    );

    return {
      ...a,
      customerName: c ? c.name : "?",
      customerEmail: c ? c.email : "?"
    };
  }

  // HTTP router (used in later integration phases)
  async function httpRequest(method, path, body, headers) {
    let res;

    try {
      res = await fetch(API_BASE + path, {
        method,
        headers: {
          "Content-Type": "application/json",
          ...(headers || {})
        },
        body: body ? JSON.stringify(body) : undefined
      });
    } catch (_) {
      throw new ApiError(
        "NETWORK_ERROR",
        "Cannot reach server",
        null,
        0
      );
    }

    let data = {};

    try {
      data = await res.json();
    } catch (_) {}

    if (!res.ok) {
      throw new ApiError(
        data.code || ("HTTP_" + res.status),
        data.message || res.statusText,
        data.field,
        res.status
      );
    }

    return data;
  }

  // Request dispatcher with logging
  function request(method, path, body, headers) {
    const debug =
      API_MODE !== "mock" || localStorage.getItem("API_DEBUG");

    if (debug) {
      console.log(
        `[api:${API_MODE}] → ${method} ${path}`,
        body || ""
      );
    }

    const promise = API_MODE === "mock"
      ? Promise.resolve().then(
          () => mockRequest(method, path, body, headers)
        )
      : httpRequest(method, path, body, headers);

    return promise.then(result => {
      if (debug) {
        console.log(
          `[api:${API_MODE}] ← ${method} ${path}`,
          result
        );
      }

      return result;
    });
  }

  // Public API surface
  window.api = {
    mode: API_MODE,
    ApiError,

    auth: {
      login: (email, password) =>
        request("POST", "/auth/login", { email, password })
    },

    accounts: {
      list: () =>
        request("GET", "/accounts"),

      get: num =>
        request(
          "GET",
          `/accounts/${encodeURIComponent(num)}`
        ),

      transactions: num =>
        request(
          "GET",
          `/accounts/${encodeURIComponent(num)}/transactions`
        ),

      applyInterest: num =>
        request(
          "POST",
          `/accounts/${encodeURIComponent(num)}/interest`,
          {}
        )
    },

    transactions: {
      deposit: (accountNumber, amount) =>
        request(
          "POST",
          "/transactions/deposit",
          { accountNumber, amount }
        ),

      withdraw: (accountNumber, amount) =>
        request(
          "POST",
          "/transactions/withdraw",
          { accountNumber, amount }
        ),

      transfer: (fromAccount, toAccount, amount, idemKey) =>
        request(
          "POST",
          "/transactions/transfer",
          { fromAccount, toAccount, amount },
          idemKey
            ? { "Idempotency-Key": idemKey }
            : undefined
        )
    },

    reports: {
      highValue: t =>
        request(
          "GET",
          `/reports/high-value?threshold=${encodeURIComponent(t)}`
        ),

      totalsByType: () =>
        request("GET", "/reports/totals-by-type"),

      depositsByType: () =>
        request("GET", "/reports/deposits-by-type"),

      topTransactions: n =>
        request(
          "GET",
          `/reports/top-transactions?n=${n || 5}`
        )
    }
  };
})();
