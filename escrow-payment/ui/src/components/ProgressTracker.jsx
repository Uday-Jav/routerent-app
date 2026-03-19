import StatusPill from "./StatusPill";

const stepMap = {
  PENDING: 1,
  ESCROW: 2,
  COMPLETED: 3,
  REFUNDED: 3,
  DISPUTED: 2
};

export default function ProgressTracker({ transaction }) {
  const activeStep = stepMap[transaction.status] || 1;

  return (
    <div className="glass-card p-5">
      <div className="mb-5 flex items-start justify-between gap-4">
        <div>
          <p className="eyebrow">Transaction Flow</p>
          <h3 className="mt-2 text-xl font-bold">{transaction.title}</h3>
        </div>
        <StatusPill status={transaction.status} pulse />
      </div>

      <div className="grid gap-3 sm:grid-cols-3">
        {[
          { index: 1, label: "Initiated" },
          { index: 2, label: "Escrowed" },
          { index: 3, label: transaction.status === "REFUNDED" ? "Refunded" : "Released" }
        ].map((step) => (
          <div key={step.label} className="relative">
            <div className="mb-3 flex items-center gap-3">
              <div
                className={`flex h-10 w-10 items-center justify-center rounded-2xl border text-sm font-semibold ${
                  activeStep >= step.index
                    ? "border-teal/60 bg-teal/20 text-teal"
                    : "border-white/10 bg-white/5 text-white/40"
                }`}
              >
                {step.index}
              </div>
              <span className="text-sm font-medium text-white/80">{step.label}</span>
            </div>
            {step.index < 3 ? (
              <div className="ml-5 h-1 rounded-full bg-white/10">
                <div
                  className={`h-full rounded-full ${
                    activeStep > step.index ? "bg-gradient-to-r from-teal to-sky-300" : "bg-transparent"
                  }`}
                />
              </div>
            ) : null}
          </div>
        ))}
      </div>

      {transaction.status === "DISPUTED" ? (
        <div className="mt-5 rounded-2xl border border-danger/30 bg-danger/10 px-4 py-3 text-sm text-danger">
          Funds are frozen while support reviews the dispute.
        </div>
      ) : null}
    </div>
  );
}
