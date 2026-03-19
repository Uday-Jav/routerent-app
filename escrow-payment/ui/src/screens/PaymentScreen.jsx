import { useState } from "react";
import { ArrowRight, CheckCircle2, Landmark, ShieldEllipsis } from "lucide-react";
import { useNavigate } from "react-router-dom";
import { usePrototype } from "../prototypeContext";

function formatAmount(value) {
  return `₹${value.toFixed(2)}`;
}

export default function PaymentScreen() {
  const navigate = useNavigate();
  const { initiationTransactions, payTransaction, selectTransaction } = usePrototype();
  const [activeId, setActiveId] = useState(initiationTransactions[0]?.id || "");
  const [loading, setLoading] = useState(false);

  const activeTransaction =
    initiationTransactions.find((transaction) => transaction.id === activeId) || initiationTransactions[0];

  async function handlePayment() {
    if (!activeTransaction) {
      return;
    }

    setLoading(true);

    window.setTimeout(() => {
      payTransaction(activeTransaction.id);
      selectTransaction(activeTransaction.id);
      setLoading(false);
      navigate("/tracker");
    }, 1100);
  }

  return (
    <section className="grid gap-6 lg:grid-cols-[1.15fr_0.85fr]">
      <div className="space-y-6">
        <div className="glass-card screen-enter p-5 sm:p-6">
          <div className="flex items-center justify-between gap-4">
            <div>
              <p className="eyebrow">Payment Initiation</p>
              <h3 className="mt-2 text-2xl font-bold">Secure checkout with escrow protection</h3>
            </div>
            <div className="rounded-2xl border border-teal/30 bg-teal/10 px-3 py-2 text-xs font-semibold uppercase tracking-[0.2em] text-teal">
              Escrow Protected
            </div>
          </div>

          <div className="mt-5 grid gap-3 sm:grid-cols-2">
            {initiationTransactions.map((transaction) => (
              <button
                key={transaction.id}
                type="button"
                onClick={() => setActiveId(transaction.id)}
                className={`text-left transition ${
                  activeId === transaction.id ? "glass-card border-teal/40 bg-teal/10 p-4" : "subtle-card p-4 hover:bg-white/[0.08]"
                }`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold">{transaction.type === "RENTAL" ? "Rental Flow" : "Ride Flow"}</p>
                    <h4 className="mt-2 text-lg font-bold">{transaction.title}</h4>
                  </div>
                  <CheckCircle2 className={`h-5 w-5 ${activeId === transaction.id ? "text-teal" : "text-white/20"}`} />
                </div>
              </button>
            ))}
          </div>

          {activeTransaction ? (
            <div className="mt-6 grid gap-4">
              {activeTransaction.type === "RENTAL" ? (
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="glass-card p-4">
                    <p className="eyebrow">Rent Amount</p>
                    <p className="amount-text mt-4 text-3xl font-bold">{formatAmount(activeTransaction.rentAmount)}</p>
                    <p className="mt-2 text-sm text-white/65">Net release after 3% platform fee: {formatAmount(activeTransaction.netAmount)}</p>
                  </div>
                  <div className="glass-card p-4">
                    <p className="eyebrow">Security Deposit</p>
                    <p className="amount-text mt-4 text-3xl font-bold">{formatAmount(activeTransaction.securityDeposit)}</p>
                    <p className="mt-2 text-sm text-white/65">Held safely until the rental closes without dispute.</p>
                  </div>
                </div>
              ) : (
                <div className="glass-card p-4">
                  <p className="eyebrow">Ride Seat Fare</p>
                  <p className="amount-text mt-4 text-3xl font-bold">{formatAmount(activeTransaction.totalAmount)}</p>
                  <p className="mt-2 text-sm text-white/65">
                    Fare already includes the 2% platform fee. Driver net release: {formatAmount(activeTransaction.netAmount)}.
                  </p>
                </div>
              )}

              <div className="glass-card p-5">
                <div className="flex items-start justify-between gap-4">
                  <div>
                    <p className="eyebrow">Checkout Breakdown</p>
                    <h4 className="mt-2 text-xl font-bold">{activeTransaction.title}</h4>
                  </div>
                  <div className="flex items-center gap-2 rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs text-white/65">
                    <ShieldEllipsis className="h-4 w-4 text-teal" />
                    Funds protected until completion
                  </div>
                </div>

                <div className="mt-5 space-y-3 text-sm text-white/75">
                  {activeTransaction.type === "RENTAL" ? (
                    <>
                      <div className="flex items-center justify-between">
                        <span>Base rent</span>
                        <span className="amount-text">{formatAmount(activeTransaction.rentAmount)}</span>
                      </div>
                      <div className="flex items-center justify-between">
                        <span>Security deposit</span>
                        <span className="amount-text">{formatAmount(activeTransaction.securityDeposit)}</span>
                      </div>
                    </>
                  ) : (
                    <div className="flex items-center justify-between">
                      <span>Seat fare</span>
                      <span className="amount-text">{formatAmount(activeTransaction.totalAmount)}</span>
                    </div>
                  )}
                  <div className="flex items-center justify-between">
                    <span>Platform fee</span>
                    <span className="amount-text">{formatAmount(activeTransaction.platformFee)}</span>
                  </div>
                  <div className="border-t border-white/10 pt-3">
                    <div className="flex items-center justify-between text-white">
                      <span>Total payable</span>
                      <span className="amount-text text-xl font-bold">{formatAmount(activeTransaction.totalAmount)}</span>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          ) : null}
        </div>
      </div>

      <aside className="space-y-6">
        <div className={`glass-card p-5 ${loading ? "shimmer" : ""}`}>
          <div className="flex items-center gap-3">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-teal/15 text-teal">
              <Landmark className="h-5 w-5" />
            </div>
            <div>
              <p className="eyebrow">Escrow Seal</p>
              <h4 className="mt-2 text-xl font-bold">Campus funds never move peer-to-peer.</h4>
            </div>
          </div>
          <p className="mt-4 text-sm leading-7 text-white/70">
            Every payment lands in platform escrow first, giving both students a timestamped protection trail before any payout or refund occurs.
          </p>
          <button
            type="button"
            onClick={handlePayment}
            disabled={!activeTransaction || loading}
            className="mt-6 inline-flex w-full items-center justify-center gap-3 rounded-2xl bg-gradient-to-r from-teal to-sky-400 px-4 py-4 text-sm font-bold text-ink transition hover:translate-y-[-1px] disabled:cursor-not-allowed disabled:opacity-70"
          >
            {loading ? "Securing payment..." : "Pay Securely with Razorpay"}
            <ArrowRight className="h-4 w-4" />
          </button>
        </div>

        <div className="glass-card p-5">
          <p className="eyebrow">Trust Signals</p>
          <div className="mt-4 space-y-3 text-sm text-white/70">
            <div className="subtle-card p-4">HMAC-verified webhook confirmation for every captured payment.</div>
            <div className="subtle-card p-4">Hourly auto-release checks prevent stranded escrow balances.</div>
            <div className="subtle-card p-4">Disputed funds remain frozen until admin action is logged.</div>
          </div>
        </div>
      </aside>
    </section>
  );
}
