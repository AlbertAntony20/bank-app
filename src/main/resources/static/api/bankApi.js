import MOCK_DB, { saveMockDb } from "../js/fixtures.js";

const API_MODE = new URLSearchParams(location.search).get("mode")
  || localStorage.getItem("API_MODE")
  || "mock";

const API_BASE = "/api";
const idempotencyCache = new Map();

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
  if (typeof amount !== "number" || !isFinite(amount) || amount <= 0) {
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
    customerName: customer ? customer.name : "?",
    customerEmail: customer ? customer.email : "?"
  };
}

function mockRequest(method, path, body, headers) {
  const [p, qs] = path.split("?");
  const q = new URLSearchParams(qs || "");
  const m = method.toUpperCase();

  const findAcc = number =>
    MOCK_DB.accounts.find(
      account => account.accountNumber === number
    );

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

  if (m === "GET" && p === "/accounts") {
    return MOCK_DB.accounts.map(withCustomer);
  }

  // Create account
  if (m === "POST" && p === "/accounts") {
    const {
      customer,
      accountType,
      initialDeposit,
      overdraftLimit
    } = body;

    if (!customer?.id || !customer?.name || !customer?.email) {
      throw new ApiError(
        "VALIDATION_ERROR",
        "Customer details required",
        "customer",
        400
      );
    }

    if (accountType === "SAVINGS" && initialDeposit < 1000) {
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

    const newAcc = {
      accountNumber: "ACC" + (1000 + MOCK_DB.accounts.length + 1),
      customerId: cust.id,
      accountType,
      balance: initialDeposit,
      overdraftLimit: accountType === "CURRENT"
        ? (overdraftLimit || 0)
        : null,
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

  if (m === "GET" && /^\/accounts\/[^/]+$/.test(p)) {
    const number = p.split("/")[2];
    const account = findAcc(number);

    if (!account) {
      throw new ApiError(
        "ACCOUNT_NOT_FOUND",
        `Account not found: ${number}`,
        "accountNumber",
        404
      );
    }

    return withCustomer(account);
  }

  if (m === "GET" && /^\/accounts\/[^/]+\/transactions$/.test(p)) {
    const number = p.split("/")[2];

    if (!findAcc(number)) {
      throw new ApiError(
        "ACCOUNT_NOT_FOUND",
        `Account not found: ${number}`,
        "accountNumber",
        404
      );
    }

    return MOCK_DB.transactions.filter(
      transaction => transaction.accountNumber === number
    );
  }

  // Deposit
  if (m === "POST" && p === "/transactions/deposit") {
    const account = findAcc(body.accountNumber);

    if (!account) {
      throw new ApiError(
        "ACCOUNT_NOT_FOUND",
        `Account not found: ${body.accountNumber}`,
        "accountNumber",
        404
      );
    }

    validateAmount(body.amount);

    account.balance += body.amount;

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

    if (!account) {
      throw new ApiError(
        "ACCOUNT_NOT_FOUND",
        `Account not found: ${body.accountNumber}`,
        "accountNumber",
        404
      );
    }

    validateAmount(body.amount);

    const minimumBalance = account.accountType === "SAVINGS"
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

    const minimumBalance = from.accountType === "SAVINGS"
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
      idempotencyCache.set(key, result);
    }

    return result;
  }

  // Savings interest
  if (m === "POST" && /^\/accounts\/[^/]+\/interest$/.test(p)) {
    const number = p.split("/")[2];
    const account = findAcc(number);

    if (!account) {
      throw new ApiError(
        "ACCOUNT_NOT_FOUND",
        `Account not found: ${number}`,
        "accountNumber",
        404
      );
    }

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
    const threshold = parseFloat(q.get("threshold") || "0");

    return MOCK_DB.accounts
      .filter(account => account.balance >= threshold)
      .sort((a, b) => b.balance - a.balance)
      .map(withCustomer);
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
    const count = parseInt(q.get("n") || "5", 10);

    return [...MOCK_DB.transactions]
      .sort((a, b) => b.amount - a.amount)
      .slice(0, count);
  }

  throw new ApiError(
    "NOT_IMPLEMENTED",
    `Mock route missing: ${method} ${path}`,
    null,
    501
  );
}

async function httpRequest(method, path, body, headers) {
  let response;

  try {
    response = await fetch(API_BASE + path, {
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
    data = await response.json();
  } catch (_) {}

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
    API_MODE !== "mock" || localStorage.getItem("API_DEBUG");

  if (debug) {
    console.log(`[api:${API_MODE}] → ${method} ${path}`, body || "");
  }

  const promise = API_MODE === "mock"
    ? Promise.resolve().then(
        () => mockRequest(method, path, body, headers)
      )
    : httpRequest(method, path, body, headers);

  return promise.then(result => {
    if (debug) {
      console.log(`[api:${API_MODE}] ← ${method} ${path}`, result);
    }

    return result;
  });
}

const api = {
  mode: API_MODE,
  ApiError,

  auth: {
    login: (email, password) =>
      request("POST", "/auth/login", { email, password })
  },

  accounts: {
    list: () =>
      request("GET", "/accounts"),

    get: number =>
      request(
        "GET",
        `/accounts/${encodeURIComponent(number)}`
      ),

    transactions: number =>
      request(
        "GET",
        `/accounts/${encodeURIComponent(number)}/transactions`
      ),

    create: payload =>
      request("POST", "/accounts", payload),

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
    highValue: threshold =>
      request(
        "GET",
        `/reports/high-value?threshold=${encodeURIComponent(threshold)}`
      ),

    totalsByType: () =>
      request("GET", "/reports/totals-by-type"),

    depositsByType: () =>
      request("GET", "/reports/deposits-by-type"),

    topTransactions: count =>
      request(
        "GET",
        `/reports/top-transactions?n=${count || 5}`
      )
  }
};

window.api = api;

export default api;