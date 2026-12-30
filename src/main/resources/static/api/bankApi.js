import MOCK_DB, { saveMockDb } from "../js/fixtures.js";
import { sessionStore } from "../auth/sessionStore.js";

const API_MODE =
  new URLSearchParams(location.search).get("mode") ||
  localStorage.getItem("API_MODE") ||
  "live";

const API_BASE = "/api/v1";
const idempotencyCache = new Map();

/**
 * Supports raw arrays, paginated PageResponse objects,
 * and legacy responses containing a value array.
 */
function listItems(data) {
  if (Array.isArray(data)) return data;

  if (data && Array.isArray(data.content)) {
    return data.content;
  }

  if (data && Array.isArray(data.value)) {
    return data.value;
  }

  return [];
}

/**
 * Creates a PageResponse-compatible object for mock mode.
 */
function pageResponse(items, page = 0, size = 20) {
  const safePage = Math.max(0, Number(page) || 0);
  const safeSize = Math.max(1, Number(size) || 20);
  const totalElements = items.length;
  const totalPages = Math.ceil(totalElements / safeSize);

  return {
    content: items.slice(
      safePage * safeSize,
      (safePage + 1) * safeSize
    ),
    page: safePage,
    size: safeSize,
    totalElements,
    totalPages,
    first: safePage === 0,
    last: safePage >= totalPages - 1
  };
}

export class ApiError extends Error {
  constructor(code, message, field = null, status = 0) {
    super(message);
    this.name = "ApiError";
    this.code = code;
    this.field = field;
    this.status = status;
  }
}

function validateAmount(amount) {
  if (
    typeof amount !== "number" ||
    !Number.isFinite(amount) ||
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

function record(acc, type, amount, desc) {
  const tx = {
    id: MOCK_DB.nextTxId++,
    accountNumber: acc.accountNumber,
    type,
    amount,
    balanceAfter: acc.balance,
    description: desc,
    createdAt: new Date().toISOString()
  };

  MOCK_DB.transactions.push(tx);
  return tx;
}

function withCustomer(account) {
  const customer = MOCK_DB.customers.find(
    item => item.id === account.customerId
  );

  return {
    ...account,
    version: account.version ?? 0,
    customerName: customer ? customer.name : "?",
    customerEmail: customer ? customer.email : "?"
  };
}

function accountNotFound(number) {
  return new ApiError(
    "ACCOUNT_NOT_FOUND",
    `Account not found: ${number}`,
    "accountNumber",
    404
  );
}

function findAccount(number) {
  return MOCK_DB.accounts.find(
    account => account.accountNumber === number
  );
}

function filterAccounts(accounts, query) {
  let result = [...accounts];

  const type = query.get("type");
  const customerId = query.get("customerId");
  const minBalance = query.get("minBalance");
  const search = query.get("search");
  const sort = query.get("sort");

  if (type) {
    result = result.filter(
      account => account.accountType === type.toUpperCase()
    );
  }

  if (customerId) {
    result = result.filter(
      account => account.customerId === customerId
    );
  }

  if (minBalance !== null && minBalance !== "") {
    const minimum = Number(minBalance);

    if (!Number.isFinite(minimum)) {
      throw new ApiError(
        "INVALID_PARAM",
        "Invalid value for parameter: minBalance",
        "minBalance",
        400
      );
    }

    result = result.filter(
      account => account.balance >= minimum
    );
  }

  if (search) {
    const term = search.toLowerCase();

    result = result.filter(account => {
      const customer = MOCK_DB.customers.find(
        item => item.id === account.customerId
      );

      return (
        account.accountNumber.toLowerCase().includes(term) ||
        account.customerId.toLowerCase().includes(term) ||
        (customer?.name || "").toLowerCase().includes(term) ||
        (customer?.email || "").toLowerCase().includes(term)
      );
    });
  }

  if (sort) {
    const [field, direction = "asc"] = sort.split(",");
    const allowedFields = [
      "accountNumber",
      "balance",
      "createdAt"
    ];

    if (!allowedFields.includes(field)) {
      throw new ApiError(
        "INVALID_PARAM",
        `Invalid sort field: ${field}`,
        "sort",
        400
      );
    }

    const multiplier = direction.toLowerCase() === "desc" ? -1 : 1;

    result.sort((a, b) => {
      const first = a[field];
      const second = b[field];

      if (first < second) return -1 * multiplier;
      if (first > second) return 1 * multiplier;
      return 0;
    });
  }

  return result.map(withCustomer);
}

function mockRequest(method, path, body, headers) {
  const [p, qs] = path.split("?");
  const q = new URLSearchParams(qs || "");
  const m = method.toUpperCase();

  const findAcc = findAccount;

  // Authentication
  if (m === "POST" && p === "/auth/login") {
    const customer = MOCK_DB.customers.find(
      item => item.email === body.email
    );

    if (!customer || body.password !== "alice123") {
      throw new ApiError(
        "UNAUTHORIZED",
        "Invalid email or password",
        "password",
        401
      );
    }

    return {
      token: "mock-token-" + customer.id,
      customer: {
        id: customer.id,
        name: customer.name,
        email: customer.email,
        role: customer.role
      }
    };
  }

  // Account list and pagination
  if (m === "GET" && p === "/accounts") {
    const accounts = filterAccounts(MOCK_DB.accounts, q);

    if (q.has("page") || q.has("size")) {
      const page = Number(q.get("page") || 0);
      const size = Number(q.get("size") || 20);

      if (
        !Number.isInteger(page) ||
        page < 0 ||
        !Number.isInteger(size) ||
        size < 1
      ) {
        throw new ApiError(
          "INVALID_PARAM",
          "Invalid pagination parameters",
          "page",
          400
        );
      }

      return pageResponse(accounts, page, size);
    }

    return accounts;
  }

  // Create account
  if (m === "POST" && p === "/accounts") {
    const {
      customer,
      accountType,
      initialDeposit,
      overdraftLimit
    } = body;

    if (
      !customer?.id ||
      !customer?.name ||
      !customer?.email ||
      !accountType
    ) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Customer details and account type are required",
        "customer",
        400
      );
    }

    if (
      !Number.isFinite(initialDeposit) ||
      initialDeposit <= 0
    ) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Initial deposit must be positive",
        "initialDeposit",
        400
      );
    }

    if (
      accountType !== "SAVINGS" &&
      accountType !== "CURRENT"
    ) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Invalid account type",
        "accountType",
        400
      );
    }

    if (
      accountType === "SAVINGS" &&
      initialDeposit < 1000
    ) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Savings account requires minimum initial deposit of 1000",
        "initialDeposit",
        400
      );
    }

    let cust = MOCK_DB.customers.find(
      item => item.id === customer.id
    );

    if (!cust) {
      cust = { ...customer, role: "CUSTOMER" };
      MOCK_DB.customers.push(cust);
    }

    const nextNumber = Math.max(
      1000,
      ...MOCK_DB.accounts.map(account => {
        const match = account.accountNumber.match(/^ACC(\d+)$/);
        return match ? Number(match[1]) : 1000;
      })
    ) + 1;

    const newAcc = {
      accountNumber: "ACC" + nextNumber,
      customerId: cust.id,
      accountType,
      balance: initialDeposit,
      overdraftLimit:
        accountType === "CURRENT"
          ? (overdraftLimit || 0)
          : null,
      version: 0,
      createdAt: new Date().toISOString()
    };

    MOCK_DB.accounts.push(newAcc);

    record(
      newAcc,
      "DEPOSIT",
      initialDeposit,
      "Initial deposit"
    );

    saveMockDb();

    return withCustomer(newAcc);
  }

  // Get one account
  if (m === "GET" && /^\/accounts\/[^/]+$/.test(p)) {
    const number = decodeURIComponent(p.split("/")[2]);
    const account = findAcc(number);

    if (!account) throw accountNotFound(number);

    return withCustomer(account);
  }

  // Patch account
  if (m === "PATCH" && /^\/accounts\/[^/]+$/.test(p)) {
    const number = decodeURIComponent(p.split("/")[2]);
    const account = findAcc(number);

    if (!account) throw accountNotFound(number);

    if (account.accountType !== "CURRENT") {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Only current accounts support overdraft updates",
        "overdraftLimit",
        400
      );
    }

    if (
      typeof body?.overdraftLimit !== "number" ||
      !Number.isFinite(body.overdraftLimit) ||
      body.overdraftLimit < 0
    ) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Overdraft limit must be a non-negative number",
        "overdraftLimit",
        400
      );
    }

    account.overdraftLimit = body.overdraftLimit;
    account.version = (account.version || 0) + 1;

    saveMockDb();

    return withCustomer(account);
  }

  // Delete account
  if (m === "DELETE" && /^\/accounts\/[^/]+$/.test(p)) {
    const number = decodeURIComponent(p.split("/")[2]);
    const account = findAcc(number);

    if (!account) throw accountNotFound(number);

    if (Math.abs(account.balance) > 0.001) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Account must have zero balance before deletion",
        "balance",
        400
      );
    }

    const accountIndex = MOCK_DB.accounts.indexOf(account);
    MOCK_DB.accounts.splice(accountIndex, 1);

    // Mirrors the database foreign-key ON DELETE CASCADE behavior.
    MOCK_DB.transactions = MOCK_DB.transactions.filter(
      transaction => transaction.accountNumber !== number
    );

    saveMockDb();

    return {};
  }

  // Account statement
  if (
    m === "GET" &&
    /^\/accounts\/[^/]+\/transactions$/.test(p)
  ) {
    const number = decodeURIComponent(p.split("/")[2]);

    if (!findAcc(number)) throw accountNotFound(number);

    const transactions = MOCK_DB.transactions
      .filter(transaction => transaction.accountNumber === number)
      .sort((a, b) => {
        return new Date(b.createdAt) - new Date(a.createdAt);
      });

    if (q.has("page") || q.has("size")) {
      const page = Number(q.get("page") || 0);
      const size = Number(q.get("size") || 20);

      if (
        !Number.isInteger(page) ||
        page < 0 ||
        !Number.isInteger(size) ||
        size < 1
      ) {
        throw new ApiError(
          "INVALID_PARAM",
          "Invalid pagination parameters",
          "page",
          400
        );
      }

      return pageResponse(transactions, page, size);
    }

    return transactions;
  }

  // Deposit
  if (m === "POST" && p === "/transactions/deposit") {
    const account = findAcc(body.accountNumber);

    if (!account) throw accountNotFound(body.accountNumber);

    validateAmount(body.amount);

    account.balance += body.amount;
    account.version = (account.version || 0) + 1;

    const transaction = record(
      account,
      "DEPOSIT",
      body.amount,
      "Deposit"
    );

    saveMockDb();

    return {
      account: withCustomer(account),
      transaction
    };
  }

  // Withdrawal
  if (m === "POST" && p === "/transactions/withdraw") {
    const account = findAcc(body.accountNumber);

    if (!account) throw accountNotFound(body.accountNumber);

    validateAmount(body.amount);

    const minimumBalance =
      account.accountType === "SAVINGS"
        ? 1000
        : -(account.overdraftLimit || 0);

    if (account.balance - body.amount < minimumBalance) {
      throw new ApiError(
        "INSUFFICIENT_FUNDS",
        account.accountType === "SAVINGS"
          ? "Withdrawal denied: minimum balance of 1000 must be maintained"
          : `Overdraft limit of ${account.overdraftLimit} exceeded`,
        "amount",
        422
      );
    }

    account.balance -= body.amount;
    account.version = (account.version || 0) + 1;

    const transaction = record(
      account,
      "WITHDRAW",
      body.amount,
      "Withdrawal"
    );

    saveMockDb();

    return {
      account: withCustomer(account),
      transaction
    };
  }

  // Transfer
  if (m === "POST" && p === "/transactions/transfer") {
    const key = headers && headers["Idempotency-Key"];
    const requestHash = JSON.stringify(body);

    if (key && idempotencyCache.has(key)) {
      const cached = idempotencyCache.get(key);

      if (cached.requestHash !== requestHash) {
        throw new ApiError(
          "VALIDATION_ERROR",
          "Idempotency key was already used with a different request",
          "Idempotency-Key",
          400
        );
      }

      return cached.result;
    }

    const from = findAcc(body.fromAccount);
    const to = findAcc(body.toAccount);

    if (!from) throw accountNotFound(body.fromAccount);
    if (!to) throw accountNotFound(body.toAccount);

    if (from.accountNumber === to.accountNumber) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Cannot transfer to the same account",
        "toAccount",
        400
      );
    }

    validateAmount(body.amount);

    const minimumBalance =
      from.accountType === "SAVINGS"
        ? 1000
        : -(from.overdraftLimit || 0);

    if (from.balance - body.amount < minimumBalance) {
      throw new ApiError(
        "INSUFFICIENT_FUNDS",
        "Insufficient funds for transfer",
        "amount",
        422
      );
    }

    from.balance -= body.amount;
    to.balance += body.amount;

    from.version = (from.version || 0) + 1;
    to.version = (to.version || 0) + 1;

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

    const result = {
      from: withCustomer(from),
      to: withCustomer(to),
      txOut,
      txIn
    };

    saveMockDb();

    if (key) {
      idempotencyCache.set(key, {
        requestHash,
        result
      });
    }

    return result;
  }

  // Savings interest
  if (
    m === "POST" &&
    /^\/accounts\/[^/]+\/interest$/.test(p)
  ) {
    const number = decodeURIComponent(p.split("/")[2]);
    const account = findAcc(number);

    if (!account) throw accountNotFound(number);

    if (account.accountType !== "SAVINGS") {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Interest applies only to savings accounts",
        "accountNumber",
        400
      );
    }

    const interest = account.balance * 0.04;
    account.balance += interest;
    account.version = (account.version || 0) + 1;

    const transaction = record(
      account,
      "INTEREST",
      interest,
      "Annual interest @ 4%"
    );

    saveMockDb();

    return {
      account: withCustomer(account),
      interest,
      transaction
    };
  }

  // High-value accounts
  if (m === "GET" && p === "/reports/high-value") {
    const threshold = Number(q.get("threshold") || 0);

    if (!Number.isFinite(threshold)) {
      throw new ApiError(
        "INVALID_PARAM",
        "Invalid threshold",
        "threshold",
        400
      );
    }

    const accounts = MOCK_DB.accounts
      .filter(account => account.balance >= threshold)
      .sort((a, b) => b.balance - a.balance)
      .map(withCustomer);

    if (q.has("page") || q.has("size")) {
      return pageResponse(
        accounts,
        Number(q.get("page") || 0),
        Number(q.get("size") || 20)
      );
    }

    return accounts;
  }

  // Totals by account type
  if (m === "GET" && p === "/reports/totals-by-type") {
    return MOCK_DB.accounts.reduce((result, account) => {
      result[account.accountType] =
        (result[account.accountType] || 0) + account.balance;

      return result;
    }, {});
  }

  // Deposits by account type
  if (m === "GET" && p === "/reports/deposits-by-type") {
    const result = {};

    MOCK_DB.transactions
      .filter(transaction => transaction.type === "DEPOSIT")
      .forEach(transaction => {
        const account = findAcc(transaction.accountNumber);

        if (account) {
          result[account.accountType] =
            (result[account.accountType] || 0) + transaction.amount;
        }
      });

    return result;
  }

  // Top transactions
  if (m === "GET" && p === "/reports/top-transactions") {
    const transactions = [...MOCK_DB.transactions]
      .sort((a, b) => b.amount - a.amount);

    if (q.has("page") || q.has("size")) {
      return pageResponse(
        transactions,
        Number(q.get("page") || 0),
        Number(q.get("size") || 20)
      );
    }

    const count = parseInt(q.get("n") || "5", 10);
    return transactions.slice(0, count);
  }

  throw new ApiError(
    "NOT_IMPLEMENTED",
    `Mock route missing: ${method} ${path}`,
    null,
    501
  );
}

async function httpRequest(method, path, body, headers) {
  const token = sessionStore.getToken();
  const h = {
    ...(body !== undefined ? {
      "Content-Type": "application/json"
    } : {}),
    ...(token ? { "Authorization": "Bearer " + token } : {}),
    ...(headers || {})
  };

  let response;

  try {
    response = await fetch(API_BASE + path, {
      method,
      headers: h,
      body: body !== undefined ? JSON.stringify(body) : undefined
    });
  } catch (_) {
    throw new ApiError(
      "NETWORK_ERROR",
      "Cannot reach server",
      null,
      0
    );
  }

  // DELETE may return HTTP 204 with no response body.
  if (response.status === 204) {
    return null;
  }

  let data = {};

  try {
    data = await response.json();
  } catch (_) {}

  if (response.status === 401) {
    sessionStore.clear();
    throw new ApiError(
      "UNAUTHORIZED",
      "Please sign in again",
      null,
      401
    );
  }

  if (!response.ok) {
    throw new ApiError(
      data.code || ("HTTP_" + response.status),
      data.message || response.statusText,
      data.field,
      response.status
    );
  }

  return data;
}

function request(method, path, body, headers) {
  const debug =
    API_MODE !== "mock" ||
    Boolean(localStorage.getItem("API_DEBUG"));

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

function buildQuery(params) {
  const query = new URLSearchParams();

  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") {
      query.set(key, value);
    }
  });

  return query.toString();
}

const api = {
  mode: API_MODE,
  ApiError,

  auth: {
    login: (email, password) =>
      request("POST", "/auth/login", { email, password })
  },

  accounts: {
    // Legacy method: always returns an array.
    list: async () =>
      listItems(await request("GET", "/accounts")),

    // Phase 10 method: returns PageResponse metadata.
    listPaged: ({
      page = 0,
      size = 20,
      type = "",
      customerId = "",
      minBalance = "",
      search = "",
      sort = ""
    } = {}) => {
      const query = buildQuery({
        page,
        size,
        type,
        customerId,
        minBalance,
        search,
        sort
      });

      return request("GET", `/accounts?${query}`);
    },

    get: number =>
      request(
        "GET",
        `/accounts/${encodeURIComponent(number)}`
      ),

    // Legacy method: always returns an array.
    transactions: async number =>
      listItems(
        await request(
          "GET",
          `/accounts/${encodeURIComponent(number)}/transactions`
        )
      ),

    // Phase 10 method: returns PageResponse metadata.
    transactionsPaged: (number, page = 0, size = 20) => {
      const query = buildQuery({ page, size });

      return request(
        "GET",
        `/accounts/${encodeURIComponent(number)}/transactions?${query}`
      );
    },

    create: payload =>
      request("POST", "/accounts", payload),

    patch: (number, payload) =>
      request(
        "PATCH",
        `/accounts/${encodeURIComponent(number)}`,
        payload
      ),

    remove: number =>
      request(
        "DELETE",
        `/accounts/${encodeURIComponent(number)}`
      ),

    applyInterest: number =>
      request(
        "POST",
        `/accounts/${encodeURIComponent(number)}/interest`,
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
    // Legacy method: returns an array.
    highValue: async (threshold, page = 0, size = 20) => {
      const query = buildQuery({
        threshold,
        page,
        size
      });

      return listItems(
        await request("GET", `/reports/high-value?${query}`)
      );
    },

    // Phase 10 method: returns PageResponse metadata.
    highValuePaged: (threshold, page = 0, size = 20) => {
      const query = buildQuery({
        threshold,
        page,
        size
      });

      return request("GET", `/reports/high-value?${query}`);
    },

    totalsByType: () =>
      request("GET", "/reports/totals-by-type"),

    depositsByType: () =>
      request("GET", "/reports/deposits-by-type"),

    // Legacy method: returns an array.
    topTransactions: async count =>
      listItems(
        await request(
          "GET",
          `/reports/top-transactions?n=${count || 5}`
        )
      ),

    // Phase 10 method: returns PageResponse metadata.
    topTransactionsPaged: (page = 0, size = 20) =>
      request(
        "GET",
        `/reports/top-transactions?${buildQuery({ page, size })}`
      )
  }
};

window.api = api;

export default api;