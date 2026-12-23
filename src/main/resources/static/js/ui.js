export function money(n) {
  return "$" + Number(n).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
}

export function badgeClass(type) {
  return ({
    DEPOSIT: "success",
    WITHDRAW: "danger",
    TRANSFER_IN: "info",
    TRANSFER_OUT: "warn",
    INTEREST: "warn"
  }[type]) || "";
}

export function badgeLabel(type) {
  return String(type || "").replace(/_/g, " ")
    .toLowerCase().replace(/^\w/, c => c.toUpperCase());
}

export function formatDate(iso) {
  return new Date(iso).toLocaleString("en-US", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit"
  });
}

export function query(name) {
  return new URLSearchParams(location.search).get(name);
}

export function isDebit(type) {
  return type === "WITHDRAW" || type === "TRANSFER_OUT";
}

export default {
  money,
  badgeClass,
  badgeLabel,
  formatDate,
  query,
  isDebit
};
