import { BarChart3, CheckCircle2, RotateCcw } from "lucide-react";
import StatusPill from "../components/StatusPill";
import { usePrototype } from "../prototypeContext";

function formatAmount(value) {
  return `₹${value.toFixed(2)}`;
}

export default function AdminScreen() {
  const { disputedTransactions, resolveDispute, earningsSummary } = usePrototype();

  return (
    <section className="space-y-6">
      <div className="grid gap-6 lg:grid-cols-[0.72fr_1.28fr]">
        <div className="glass-card screen-enter p-5">
          <div className="flex items-center gap-3">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-teal/12 text-teal">
              <BarChart3 className="h-5 w-5" />
            </div>
            <div>
              <p className="eyebrow">Admin Panel</p>
              <h3 className="mt-2 text-2xl font-bold">Dispute command center</h3>
            </div>
          </div>

          <div className="mt-6 grid gap-4">
            <div className="subtle-card p-4">
              <p className="text-sm uppercase tracking-[0.22em] text-white/45">Platform Fee Earnings</p>
              <p className="amount-text mt-3 text-3xl font-bold text-teal">₹{earningsSummary.totalPlatformFees.toFixed(2)}</p>
            </div>
            <div className="subtle-card p-4">
              <p className="text-sm uppercase tracking-[0.22em] text-white/45">Protected Escrow Volume</p>
              <p className="amount-text mt-3 text-3xl font-bold">₹{earningsSummary.protectedVolume.toFixed(2)}</p>
            </div>
          </div>
        </div>

        <div className="glass-card p-5">
          <div className="flex items-start justify-between gap-4">
            <div>
              <p className="eyebrow">Disputed Transactions</p>
              <h4 className="mt-2 text-xl font-bold">Resolve or refund frozen funds</h4>
            </div>
            <div className="rounded-full border border-danger/20 bg-danger/10 px-3 py-1 text-xs font-semibold uppercase tracking-[0.2em] text-danger">
              {disputedTransactions.length} open
            </div>
          </div>

          <div className="mt-6 space-y-4">
            {disputedTransactions.map((transaction) => (
              <div key={transaction.id} className="rounded-3xl border border-white/[0.08] bg-white/[0.04] p-5">
                <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
                  <div>
                    <div className="flex items-center gap-3">
                      <h5 className="text-lg font-bold">{transaction.title}</h5>
                      <StatusPill status={transaction.status} pulse />
                    </div>
                    <p className="mt-2 text-sm text-white/55">
                      {transaction.userName} vs {transaction.providerName} • {transaction.bookingId}
                    </p>
                  </div>
                  <div className="text-left lg:text-right">
                    <p className="text-sm text-white/45">Escrow total</p>
                    <p className="amount-text mt-2 text-2xl font-bold">{formatAmount(transaction.totalAmount)}</p>
                  </div>
                </div>

                <div className="mt-5 flex flex-wrap gap-3">
                  <button
                    type="button"
                    onClick={() => resolveDispute(transaction.id, "RELEASE")}
                    className="inline-flex items-center gap-2 rounded-2xl border border-emerald-300/30 bg-emerald-300/10 px-4 py-3 text-sm font-semibold text-emerald-300"
                  >
                    <CheckCircle2 className="h-4 w-4" />
                    Release to Owner
                  </button>
                  <button
                    type="button"
                    onClick={() => resolveDispute(transaction.id, "REFUND")}
                    className="inline-flex items-center gap-2 rounded-2xl border border-lilac/30 bg-lilac/10 px-4 py-3 text-sm font-semibold text-lilac"
                  >
                    <RotateCcw className="h-4 w-4" />
                    Refund to Borrower
                  </button>
                </div>
              </div>
            ))}

            {disputedTransactions.length === 0 ? (
              <div className="rounded-3xl border border-white/[0.08] bg-white/[0.04] p-6 text-sm text-white/60">
                No open disputes right now. Escrow releases are flowing cleanly.
              </div>
            ) : null}
          </div>
        </div>
      </div>
    </section>
  );
}
