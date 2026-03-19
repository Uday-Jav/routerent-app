import { Landmark, ShieldCheck, TimerReset, WalletCards, Siren, LayoutDashboard } from "lucide-react";
import { NavLink } from "react-router-dom";
import { usePrototype } from "../prototypeContext";

const navItems = [
  { to: "/payment", label: "Payment", icon: ShieldCheck },
  { to: "/tracker", label: "Tracker", icon: TimerReset },
  { to: "/wallet", label: "Wallet", icon: WalletCards },
  { to: "/dispute", label: "Dispute", icon: Siren },
  { to: "/admin", label: "Admin", icon: LayoutDashboard }
];

export default function Shell({ children }) {
  const { wallet, earningsSummary } = usePrototype();

  return (
    <div className="mx-auto min-h-screen max-w-7xl px-4 pb-24 pt-6 sm:px-6 lg:px-8">
      <div className="grid gap-6 lg:grid-cols-[280px_minmax(0,1fr)]">
        <aside className="glass-card hidden h-fit p-5 lg:block">
          <div className="flex items-center gap-3">
            <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-teal/15 text-teal">
              <Landmark className="h-6 w-6" />
            </div>
            <div>
              <p className="eyebrow">Campus Escrow</p>
              <h1 className="mt-1 text-2xl font-extrabold">Trust Ledger</h1>
            </div>
          </div>

          <div className="mt-6 space-y-3">
            {navItems.map((item) => {
              const Icon = item.icon;
              return (
                <NavLink
                  key={item.to}
                  to={item.to}
                  className={({ isActive }) =>
                    `flex items-center gap-3 rounded-2xl px-4 py-3 text-sm font-medium transition ${
                      isActive ? "bg-teal/15 text-white shadow-glow" : "bg-white/[0.04] text-white/70 hover:bg-white/[0.08]"
                    }`
                  }
                >
                  <Icon className="h-4 w-4" />
                  {item.label}
                </NavLink>
              );
            })}
          </div>

          <div className="mt-8 subtle-card p-4">
            <p className="eyebrow">Wallet Pulse</p>
            <div className="mt-3 flex items-end justify-between">
              <div>
                <p className="text-sm text-white/60">Available</p>
                <p className="amount-text mt-2 text-2xl font-bold">₹{wallet.availableBalance.toFixed(2)}</p>
              </div>
              <div className="text-right">
                <p className="text-sm text-white/60">Protected</p>
                <p className="amount-text mt-2 text-lg font-semibold text-teal">₹{earningsSummary.protectedVolume.toFixed(2)}</p>
              </div>
            </div>
          </div>
        </aside>

        <main className="space-y-6">
          <section className="glass-card screen-enter overflow-hidden p-5 sm:p-6">
            <div className="flex flex-col gap-5 lg:flex-row lg:items-end lg:justify-between">
              <div>
                <p className="eyebrow">Dual-Purpose Fintech UI</p>
                <h2 className="mt-2 max-w-2xl text-3xl font-extrabold leading-tight">
                  Escrow-first payments for student rentals and ride sharing.
                </h2>
              </div>
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
                <div className="subtle-card px-4 py-3">
                  <p className="text-xs uppercase tracking-[0.2em] text-white/45">Protected</p>
                  <p className="amount-text mt-2 text-lg font-bold">₹{earningsSummary.protectedVolume.toFixed(2)}</p>
                </div>
                <div className="subtle-card px-4 py-3">
                  <p className="text-xs uppercase tracking-[0.2em] text-white/45">Fees Earned</p>
                  <p className="amount-text mt-2 text-lg font-bold">₹{earningsSummary.totalPlatformFees.toFixed(2)}</p>
                </div>
                <div className="subtle-card px-4 py-3">
                  <p className="text-xs uppercase tracking-[0.2em] text-white/45">Locked</p>
                  <p className="amount-text mt-2 text-lg font-bold text-danger">₹{wallet.lockedBalance.toFixed(2)}</p>
                </div>
              </div>
            </div>
          </section>

          {children}
        </main>
      </div>

      <nav className="fixed inset-x-4 bottom-4 z-50 rounded-3xl border border-white/10 bg-midnight/90 p-2 shadow-glass backdrop-blur-xl lg:hidden">
        <div className="grid grid-cols-5 gap-2">
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) =>
                  `flex flex-col items-center gap-1 rounded-2xl px-2 py-2 text-[0.7rem] font-medium ${
                    isActive ? "bg-teal/15 text-teal" : "text-white/65"
                  }`
                }
              >
                <Icon className="h-4 w-4" />
                {item.label}
              </NavLink>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
