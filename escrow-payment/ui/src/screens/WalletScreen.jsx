import { Info, Landmark, MoveUpRight, Wallet2 } from "lucide-react";
import StatusPill from "../components/StatusPill";
import { usePrototype } from "../prototypeContext";

function amountColor(direction) {
  return direction === "credit" ? "text-emerald-300" : "text-white";
}

export default function WalletScreen() {
  const { wallet, recentTransactions, withdrawAll } = usePrototype();

  return (
    <section className="grid gap-6 lg:grid-cols-[0.95fr_1.05fr]">
      <div className="space-y-6">
        <div className="glass-card screen-enter p-5 sm:p-6">
          <p className="eyebrow">Wallet Dashboard</p>
          <h3 className="mt-2 text-2xl font-bold">Instant view of settled and frozen funds</h3>

          <div className="mt-6 grid gap-4">
            <div className="glass-card p-5">
              <div className="flex items-center justify-between gap-4">
                <div>
                  <p className="text-sm uppercase tracking-[0.22em] text-white/45">Available Balance</p>
                  <p className="amount-text mt-4 text-4xl font-bold">₹{wallet.availableBalance.toFixed(2)}</p>
                </div>
                <div className="flex h-14 w-14 items-center justify-center rounded-3xl bg-teal/12 text-teal">
                  <Wallet2 className="h-6 w-6" />
                </div>
              </div>
            </div>

            <div className="subtle-card p-5">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2">
                    <p className="text-sm uppercase tracking-[0.22em] text-white/45">Locked Balance</p>
                    <span
                      className="inline-flex h-6 w-6 items-center justify-center rounded-full bg-white/10 text-white/60"
                      title="Funds frozen due to dispute"
                    >
                      <Info className="h-3.5 w-3.5" />
                    </span>
                  </div>
                  <p className="amount-text mt-4 text-3xl font-bold text-danger">₹{wallet.lockedBalance.toFixed(2)}</p>
                </div>
                <div className="rounded-2xl border border-danger/20 bg-danger/10 px-3 py-2 text-xs font-semibold uppercase tracking-[0.2em] text-danger">
                  Frozen
                </div>
              </div>
            </div>
          </div>

          <button
            type="button"
            onClick={withdrawAll}
            disabled={wallet.availableBalance <= 0}
            className="mt-6 inline-flex w-full items-center justify-center gap-3 rounded-2xl bg-gradient-to-r from-teal to-sky-400 px-4 py-4 text-sm font-bold text-ink disabled:cursor-not-allowed disabled:opacity-40"
          >
            <Landmark className="h-4 w-4" />
            {wallet.availableBalance > 0 ? `Withdraw ₹${wallet.availableBalance.toFixed(2)}` : "Withdraw Unavailable"}
          </button>
        </div>
      </div>

      <div className="glass-card p-5 sm:p-6">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="eyebrow">Recent Transactions</p>
            <h4 className="mt-2 text-xl font-bold">Rental and ride movements at a glance</h4>
          </div>
          <div className="rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs text-white/60">
            Last 6 events
          </div>
        </div>

        <div className="mt-6 space-y-3">
          {recentTransactions.map((entry) => (
            <div key={entry.id} className="rounded-2xl border border-white/[0.08] bg-white/[0.04] p-4">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-3">
                    <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-white/5 text-white/70">
                      <MoveUpRight className="h-4 w-4" />
                    </span>
                    <div>
                      <p className="font-semibold">{entry.title}</p>
                      <p className="mt-1 text-sm text-white/45">{entry.timestamp}</p>
                    </div>
                  </div>
                </div>
                <div className="text-right">
                  <p className={`amount-text text-lg font-bold ${amountColor(entry.direction)}`}>
                    {entry.direction === "credit" ? "+" : "-"}₹{entry.amount.toFixed(2)}
                  </p>
                  <div className="mt-2">
                    <StatusPill status={entry.status} pulse={entry.status === "DISPUTED"} />
                  </div>
                </div>
              </div>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
