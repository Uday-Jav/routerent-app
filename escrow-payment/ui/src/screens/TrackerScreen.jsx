import { ArrowRightCircle, RefreshCw, Shield } from "lucide-react";
import ProgressTracker from "../components/ProgressTracker";
import StatusPill from "../components/StatusPill";
import { usePrototype } from "../prototypeContext";

function formatAmount(value) {
  return `₹${value.toFixed(2)}`;
}

export default function TrackerScreen() {
  const { trackedTransactions, selectedTransaction, selectTransaction, completeTransaction } = usePrototype();

  return (
    <section className="grid gap-6 lg:grid-cols-[0.8fr_1.2fr]">
      <div className="glass-card screen-enter p-5">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="eyebrow">Transaction Status Tracker</p>
            <h3 className="mt-2 text-2xl font-bold">Live escrow timeline</h3>
          </div>
          <div className="rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs text-white/60">
            {trackedTransactions.length} active views
          </div>
        </div>

        <div className="mt-5 space-y-3">
          {trackedTransactions.map((transaction) => (
            <button
              key={transaction.id}
              type="button"
              onClick={() => selectTransaction(transaction.id)}
              className={`w-full rounded-2xl border p-4 text-left transition ${
                selectedTransaction.id === transaction.id
                  ? "border-teal/40 bg-teal/10"
                  : "border-white/10 bg-white/[0.04] hover:bg-white/[0.08]"
              }`}
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-xs uppercase tracking-[0.2em] text-white/45">{transaction.bookingId}</p>
                  <h4 className="mt-2 text-base font-bold">{transaction.title}</h4>
                </div>
                <StatusPill status={transaction.status} pulse />
              </div>
              <div className="mt-3 flex items-center justify-between text-sm text-white/65">
                <span>{transaction.type === "RENTAL" ? transaction.providerName : `${transaction.providerName} • ${transaction.seatLabel}`}</span>
                <span className="amount-text">{formatAmount(transaction.totalAmount)}</span>
              </div>
            </button>
          ))}
        </div>
      </div>

      <div className="space-y-6">
        <ProgressTracker transaction={selectedTransaction} />

        <div className="glass-card p-5">
          <div className="flex items-center justify-between gap-4">
            <div>
              <p className="eyebrow">Status Timeline</p>
              <h4 className="mt-2 text-xl font-bold">Every movement is timestamped</h4>
            </div>
            {selectedTransaction.status === "ESCROW" ? (
              <button
                type="button"
                onClick={() => completeTransaction(selectedTransaction.id)}
                className="inline-flex items-center gap-2 rounded-2xl border border-teal/30 bg-teal/10 px-4 py-3 text-sm font-semibold text-teal"
              >
                <ArrowRightCircle className="h-4 w-4" />
                Simulate Release
              </button>
            ) : (
              <div className="inline-flex items-center gap-2 rounded-2xl border border-white/10 bg-white/5 px-4 py-3 text-sm text-white/60">
                <RefreshCw className="h-4 w-4" />
                Awaiting next event
              </div>
            )}
          </div>

          <div className="mt-6 space-y-4">
            {selectedTransaction.timeline.map((entry) => (
              <div key={`${entry.status}_${entry.timestamp}`} className="grid grid-cols-[40px_minmax(0,1fr)] gap-4">
                <div className="flex h-10 w-10 items-center justify-center rounded-2xl border border-teal/20 bg-teal/10 text-teal">
                  <Shield className="h-4 w-4" />
                </div>
                <div className="rounded-2xl border border-white/[0.08] bg-white/[0.04] p-4">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div className="flex items-center gap-3">
                      <p className="font-semibold">{entry.label}</p>
                      <StatusPill status={entry.status} pulse={entry.status === "DISPUTED"} />
                    </div>
                    <p className="text-sm text-white/45">{entry.timestamp}</p>
                  </div>
                  <p className="mt-3 text-sm leading-7 text-white/70">{entry.detail}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
