
(function () {
  "use strict";

  const STORAGE_KEY = "OOP_BANK_MOCK_DB";

  const INITIAL_DB = {
    customers: [
      {
        id: "C001",
        name: "Alice Johnson",
        email: "alice@mail.com",
        passwordHash: "$mock$alice123",
        role: "CUSTOMER"
      }
    ],

    accounts: [
      {
        accountNumber: "ACC1001",
        customerId: "C001",
        accountType: "SAVINGS",
        balance: 5500,
        overdraftLimit: null,
        createdAt: "2026-12-10T11:00:00"
      },
      {
        accountNumber: "ACC1002",
        customerId: "C001",
        accountType: "CURRENT",
        balance: 7250,
        overdraftLimit: 1000,
        createdAt: "2026-12-10T11:05:00"
      },
      {
        accountNumber: "ACC1003",
        customerId: "C001",
        accountType: "SAVINGS",
        balance: 1500,
        overdraftLimit: null,
        createdAt: "2026-12-12T09:30:00"
      }
    ],

    transactions: [
      {
        id: 1,
        accountNumber: "ACC1001",
        type: "DEPOSIT",
        amount: 2412,
        balanceAfter: 2412,
        description: "Initial deposit",
        createdAt: "2026-12-10T11:00:00"
      },
      {
        id: 2,
        accountNumber: "ACC1001",
        type: "WITHDRAW",
        amount: 200,
        balanceAfter: 2212,
        description: "Withdrawal",
        createdAt: "2026-12-12T14:30:00"
      },
      {
        id: 3,
        accountNumber: "ACC1001",
        type: "INTEREST",
        amount: 88,
        balanceAfter: 2300,
        description: "Annual interest @ 4%",
        createdAt: "2026-12-13T09:12:00"
      },
      {
        id: 4,
        accountNumber: "ACC1001",
        type: "TRANSFER_IN",
        amount: 1000,
        balanceAfter: 3300,
        description: "Transfer from ACC1002",
        createdAt: "2026-12-14T18:03:00"
      },
      {
        id: 5,
        accountNumber: "ACC1001",
        type: "DEPOSIT",
        amount: 2200,
        balanceAfter: 5500,
        description: "Deposit",
        createdAt: "2026-12-15T10:45:00"
      },
      {
        id: 6,
        accountNumber: "ACC1002",
        type: "DEPOSIT",
        amount: 7500,
        balanceAfter: 7500,
        description: "Initial deposit",
        createdAt: "2026-12-10T11:05:00"
      },
      {
        id: 7,
        accountNumber: "ACC1002",
        type: "TRANSFER_OUT",
        amount: 1000,
        balanceAfter: 6500,
        description: "Transfer to ACC1001",
        createdAt: "2026-12-14T18:03:00"
      },
      {
        id: 8,
        accountNumber: "ACC1002",
        type: "DEPOSIT",
        amount: 1250,
        balanceAfter: 7750,
        description: "Deposit",
        createdAt: "2026-12-15T09:00:00"
      },
      {
        id: 9,
        accountNumber: "ACC1002",
        type: "WITHDRAW",
        amount: 500,
        balanceAfter: 7250,
        description: "Withdrawal",
        createdAt: "2026-12-15T10:22:00"
      },
      {
        id: 10,
        accountNumber: "ACC1003",
        type: "DEPOSIT",
        amount: 1500,
        balanceAfter: 1500,
        description: "Initial deposit",
        createdAt: "2026-12-12T09:30:00"
      }
    ],

    nextTxId: 11
  };

  function loadMockDb() {
    try {
      const saved = sessionStorage.getItem(STORAGE_KEY);

      if (saved) {
        const parsed = JSON.parse(saved);

        if (
          parsed &&
          Array.isArray(parsed.customers) &&
          Array.isArray(parsed.accounts) &&
          Array.isArray(parsed.transactions) &&
          Number.isInteger(parsed.nextTxId)
        ) {
          return parsed;
        }
      }
    } catch (error) {
      console.warn("Could not load saved mock data:", error);
    }

    return JSON.parse(JSON.stringify(INITIAL_DB));
  }

  window.MOCK_DB = loadMockDb();

  window.saveMockDb = function () {
    try {
      sessionStorage.setItem(
        STORAGE_KEY,
        JSON.stringify(window.MOCK_DB)
      );
    } catch (error) {
      console.error("Could not save mock data:", error);
    }
  };

  // Initialize storage when no saved mock database exists.
  window.saveMockDb();
})();
