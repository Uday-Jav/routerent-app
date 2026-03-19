const palette = {
  PENDING: "bg-warning/15 text-warning border-warning/30",
  ESCROW: "bg-sky-400/15 text-sky-300 border-sky-300/30",
  COMPLETED: "bg-emerald-400/15 text-emerald-300 border-emerald-300/30",
  REFUNDED: "bg-lilac/15 text-lilac border-lilac/30",
  DISPUTED: "bg-danger/15 text-danger border-danger/30"
};

export default function StatusPill({ status, pulse = false }) {
  return (
    <span
      className={`inline-flex items-center rounded-full border px-3 py-1 text-xs font-semibold tracking-[0.18em] ${palette[status]} ${
        pulse && status === "DISPUTED" ? "badge-pulse" : ""
      }`}
    >
      {status}
    </span>
  );
}
