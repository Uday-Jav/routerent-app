import { useState } from "react";
import { AlertTriangle, ShieldAlert } from "lucide-react";
import StatusPill from "../components/StatusPill";
import { usePrototype } from "../prototypeContext";

function formatAmount(value) {
  return `₹${value.toFixed(2)}`;
}

export default function DisputeScreen() {
  const { activeDisputeCandidate, raiseDispute } = usePrototype();
  const [confirmOpen, setConfirmOpen] = useState(false);

  if (!activeDisputeCandidate) {
    return null;
  }

  const disputed = activeDisputeCandidate.status === "DISPUTED";

  return (
    <section className="grid gap-6 lg:grid-cols-[1fr_0.9fr]">
      <div className="glass-card screen-enter p-5 sm:p-6">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="eyebrow">Dispute Flow</p>
            <h3 className="mt-2 text-2xl font-bold">Raise a dispute on an active escrow booking</h3>
          </div>
          <StatusPill status={activeDisputeCandidate.status} pulse />
        </div>

        <div className="mt-6 rounded-3xl border border-white/10 bg-white/[0.04] p-5">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <p className="text-sm uppercase tracking-[0.2em] text-white/45">{activeDisputeCandidate.bookingId}</p>
              <h4 className="mt-2 text-xl font-bold">{activeDisputeCandidate.title}</h4>
              <p className="mt-2 text-sm text-white/60">Provider: {activeDisputeCandidate.providerName}</p>
            </div>
            <div className="text-right">
              <p className="text-sm text-white/45">Funds at stake</p>
              <p className="amount-text mt-2 text-2xl font-bold">{formatAmount(activeDisputeCandidate.totalAmount)}</p>
            </div>
          </div>

          <div className="mt-6 grid gap-4 sm:grid-cols-2">
            <div className="subtle-card p-4">
              <p className="text-sm text-white/45">Rent amount</p>
              <p className="amount-text mt-2 text-xl font-bold">{formatAmount(activeDisputeCandidate.rentAmount)}</p>
            </div>
            <div className="subtle-card p-4">
              <p className="text-sm text-white/45">Security deposit</p>
              <p className="amount-text mt-2 text-xl font-bold">{formatAmount(activeDisputeCandidate.securityDeposit)}</p>
            </div>
          </div>

          {!disputed ? (
            <button
              type="button"
              onClick={() => setConfirmOpen(true)}
              className="mt-6 inline-flex items-center gap-3 rounded-2xl border border-danger/30 bg-danger/10 px-5 py-4 text-sm font-bold text-danger"
            >
              <ShieldAlert className="h-4 w-4" />
              Raise a Dispute
            </button>
          ) : (
            <div className="mt-6 rounded-2xl border border-danger/30 bg-danger/10 p-4 text-sm text-danger">
              Funds are frozen. Support has been notified at {activeDisputeCandidate.support}.
            </div>
          )}
        </div>
      </div>

      <aside className="space-y-6">
        <div className="glass-card p-5">
          <p className="eyebrow">What Happens Next</p>
          <div className="mt-4 space-y-3 text-sm leading-7 text-white/70">
            <div className="subtle-card p-4">Transaction status changes to DISPUTED immediately.</div>
            <div className="subtle-card p-4">Locked balance increases so the money cannot be released.</div>
            <div className="subtle-card p-4">Admin chooses whether to release or refund after review.</div>
          </div>
        </div>
      </aside>

      {confirmOpen ? (
        <div className="fixed inset-0 z-50 flex items-end bg-ink/70 p-4 sm:items-center sm:justify-center">
          <div className="glass-card w-full max-w-lg p-6">
            <div className="flex items-start gap-4">
              <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-danger/12 text-danger">
                <AlertTriangle className="h-5 w-5" />
              </div>
              <div>
                <p className="eyebrow">Confirm Dispute</p>
                <h4 className="mt-2 text-xl font-bold">Raising a dispute freezes all related funds.</h4>
                <p className="mt-3 text-sm leading-7 text-white/70">
                  No payout can happen until support or an admin resolves the case. This action is logged to the escrow timeline.
                </p>
              </div>
            </div>

            <div className="mt-6 flex gap-3">
              <button
                type="button"
                onClick={() => setConfirmOpen(false)}
                className="flex-1 rounded-2xl border border-white/10 bg-white/5 px-4 py-3 text-sm font-semibold text-white/75"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  raiseDispute(activeDisputeCandidate.id);
                  setConfirmOpen(false);
                }}
                className="flex-1 rounded-2xl bg-danger px-4 py-3 text-sm font-bold text-white"
              >
                Freeze Funds
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </section>
  );
}
