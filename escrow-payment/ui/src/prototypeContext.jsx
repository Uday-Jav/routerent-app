import { createContext, useContext, useState } from "react";

const PrototypeContext = createContext(null);

const initialTransactions = [
  {
    id: "txn_rental_pay",
    bookingId: "BK-RNT-104",
    type: "RENTAL",
    title: "Sony A6400 Weekend Rental",
    providerName: "Rohan Kapoor",
    userName: "Ananya Sen",
    currentUserBooking: true,
    rentAmount: 1450,
    securityDeposit: 500,
    platformFee: 43.5,
    netAmount: 1406.5,
    totalAmount: 1950,
    status: "PENDING",
    releaseDate: "22 Mar 2026, 18:00",
    support: "escrow@campuspulse.in",
    timeline: [
      {
        label: "Initiated",
        status: "PENDING",
        timestamp: "20 Mar 2026, 09:10",
        detail: "Awaiting secure checkout authorization"
      }
    ]
  },
  {
    id: "txn_ride_pay",
    bookingId: "BK-RID-221",
    type: "RIDE",
    title: "IIT Delhi to Hauz Khas Evening Ride",
    providerName: "Karan Mehta",
    userName: "Ananya Sen",
    currentUserBooking: true,
    seatLabel: "1 seat",
    platformFee: 4.4,
    netAmount: 215.6,
    totalAmount: 220,
    status: "PENDING",
    releaseDate: "20 Mar 2026, 19:40",
    support: "escrow@campuspulse.in",
    timeline: [
      {
        label: "Initiated",
        status: "PENDING",
        timestamp: "20 Mar 2026, 12:02",
        detail: "Ride seat reserved, waiting for payment"
      }
    ]
  },
  {
    id: "txn_rental_live",
    bookingId: "BK-RNT-208",
    type: "RENTAL",
    title: "TI-84 Graphing Calculator",
    providerName: "Aarav Shah",
    userName: "Ananya Sen",
    currentUserBooking: true,
    rentAmount: 2000,
    securityDeposit: 600,
    platformFee: 60,
    netAmount: 1940,
    totalAmount: 2600,
    status: "ESCROW",
    releaseDate: "21 Mar 2026, 21:00",
    support: "escrow@campuspulse.in",
    timeline: [
      {
        label: "Initiated",
        status: "PENDING",
        timestamp: "19 Mar 2026, 17:18",
        detail: "Rental request approved"
      },
      {
        label: "Escrowed",
        status: "ESCROW",
        timestamp: "19 Mar 2026, 17:24",
        detail: "Funds locked into Campus Escrow"
      }
    ]
  },
  {
    id: "txn_ride_live",
    bookingId: "BK-RID-255",
    type: "RIDE",
    title: "Manipal to Udupi Morning Shuttle",
    providerName: "Nikita Rao",
    userName: "Ananya Sen",
    currentUserBooking: true,
    seatLabel: "1 seat",
    platformFee: 7.2,
    netAmount: 352.8,
    totalAmount: 360,
    status: "ESCROW",
    releaseDate: "20 Mar 2026, 10:45",
    support: "escrow@campuspulse.in",
    timeline: [
      {
        label: "Initiated",
        status: "PENDING",
        timestamp: "20 Mar 2026, 07:42",
        detail: "Ride booked by passenger"
      },
      {
        label: "Escrowed",
        status: "ESCROW",
        timestamp: "20 Mar 2026, 07:45",
        detail: "Passenger payment verified via Razorpay"
      }
    ]
  },
  {
    id: "txn_admin_disputed",
    bookingId: "BK-RNT-318",
    type: "RENTAL",
    title: "Hostel Mini Fridge Monthly Rental",
    providerName: "Rahul Verma",
    userName: "Nivedita Rao",
    currentUserBooking: false,
    rentAmount: 2400,
    securityDeposit: 700,
    platformFee: 72,
    netAmount: 2328,
    totalAmount: 3100,
    status: "DISPUTED",
    releaseDate: "19 Mar 2026, 18:00",
    support: "escrow@campuspulse.in",
    timeline: [
      {
        label: "Initiated",
        status: "PENDING",
        timestamp: "18 Mar 2026, 13:12",
        detail: "Rental created"
      },
      {
        label: "Escrowed",
        status: "ESCROW",
        timestamp: "18 Mar 2026, 13:16",
        detail: "Funds protected in escrow"
      },
      {
        label: "Disputed",
        status: "DISPUTED",
        timestamp: "19 Mar 2026, 09:20",
        detail: "Damage disagreement awaiting admin review"
      }
    ]
  }
];

const initialWallet = {
  availableBalance: 1280,
  lockedBalance: 0,
  currency: "INR"
};

const initialManualEntries = [
  {
    id: "entry_refund_01",
    title: "Notebook rental deposit returned",
    type: "RENTAL",
    amount: 380,
    direction: "credit",
    status: "REFUNDED",
    timestamp: "18 Mar 2026, 20:10"
  },
  {
    id: "entry_ride_01",
    title: "Late-night shuttle seat",
    type: "RIDE",
    amount: 180,
    direction: "debit",
    status: "COMPLETED",
    timestamp: "17 Mar 2026, 22:30"
  }
];

function timestampNow() {
  return new Date().toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false
  });
}

function prependTimeline(transaction, entry) {
  return {
    ...transaction,
    timeline: [...transaction.timeline, entry]
  };
}

export function PrototypeProvider({ children }) {
  const [transactions, setTransactions] = useState(initialTransactions);
  const [wallet, setWallet] = useState(initialWallet);
  const [selectedTransactionId, setSelectedTransactionId] = useState("txn_rental_pay");
  const [manualEntries, setManualEntries] = useState(initialManualEntries);

  function selectTransaction(transactionId) {
    setSelectedTransactionId(transactionId);
  }

  function updateTransaction(transactionId, updater) {
    setTransactions((current) =>
      current.map((transaction) => (transaction.id === transactionId ? updater(transaction) : transaction))
    );
  }

  function payTransaction(transactionId) {
    setSelectedTransactionId(transactionId);
    updateTransaction(transactionId, (transaction) =>
      prependTimeline(
        {
          ...transaction,
          status: "ESCROW"
        },
        {
          label: "Escrowed",
          status: "ESCROW",
          timestamp: timestampNow(),
          detail: "Funds verified and secured inside platform escrow"
        }
      )
    );
  }

  function completeTransaction(transactionId) {
    const transaction = transactions.find((item) => item.id === transactionId);

    if (!transaction || transaction.status === "COMPLETED") {
      return;
    }

    updateTransaction(transactionId, (current) =>
      prependTimeline(
        {
          ...current,
          status: "COMPLETED"
        },
        {
          label: "Released",
          status: "COMPLETED",
          timestamp: timestampNow(),
          detail:
            current.type === "RENTAL"
              ? "Rent released to owner and deposit returned to borrower wallet"
              : "Ride earnings released to driver wallet"
        }
      )
    );

    if (transaction.type === "RENTAL" && transaction.currentUserBooking) {
      setWallet((current) => ({
        ...current,
        availableBalance: Number((current.availableBalance + transaction.securityDeposit).toFixed(2))
      }));
    }
  }

  function raiseDispute(transactionId) {
    const transaction = transactions.find((item) => item.id === transactionId);

    if (!transaction || transaction.status !== "ESCROW") {
      return;
    }

    updateTransaction(transactionId, (current) =>
      prependTimeline(
        {
          ...current,
          status: "DISPUTED"
        },
        {
          label: "Disputed",
          status: "DISPUTED",
          timestamp: timestampNow(),
          detail: "Funds frozen and escalated to support"
        }
      )
    );

    const frozenAmount = transaction.type === "RENTAL" ? transaction.securityDeposit : transaction.totalAmount;
    setWallet((current) => ({
      ...current,
      lockedBalance: Number((current.lockedBalance + frozenAmount).toFixed(2))
    }));
  }

  function resolveDispute(transactionId, resolution) {
    const transaction = transactions.find((item) => item.id === transactionId);

    if (!transaction || transaction.status !== "DISPUTED") {
      return;
    }

    const frozenAmount = transaction.type === "RENTAL" ? transaction.securityDeposit : transaction.totalAmount;

    setWallet((current) => ({
      ...current,
      lockedBalance: Number(Math.max(0, current.lockedBalance - frozenAmount).toFixed(2)),
      availableBalance:
        resolution === "REFUND" && transaction.currentUserBooking
          ? Number((current.availableBalance + transaction.totalAmount).toFixed(2))
          : resolution === "RELEASE" && transaction.type === "RENTAL" && transaction.currentUserBooking
            ? Number((current.availableBalance + transaction.securityDeposit).toFixed(2))
            : current.availableBalance
    }));

    updateTransaction(transactionId, (current) =>
      prependTimeline(
        {
          ...current,
          status: resolution === "REFUND" ? "REFUNDED" : "COMPLETED"
        },
        {
          label: resolution === "REFUND" ? "Refunded" : "Released",
          status: resolution === "REFUND" ? "REFUNDED" : "COMPLETED",
          timestamp: timestampNow(),
          detail:
            resolution === "REFUND"
              ? "Admin returned the full amount to the borrower wallet"
              : "Admin released the payout and closed the dispute"
        }
      )
    );
  }

  function withdrawAll() {
    if (wallet.availableBalance <= 0) {
      return;
    }

    const amount = wallet.availableBalance;
    setWallet((current) => ({
      ...current,
      availableBalance: 0
    }));
    setManualEntries((current) => [
      {
        id: `withdraw_${Date.now()}`,
        title: "Wallet withdrawal to bank",
        type: "WALLET",
        amount,
        direction: "debit",
        status: "COMPLETED",
        timestamp: timestampNow()
      },
      ...current
    ]);
  }

  const selectedTransaction =
    transactions.find((transaction) => transaction.id === selectedTransactionId) || transactions[0];

  const disputedTransactions = transactions.filter((transaction) => transaction.status === "DISPUTED");
  const trackedTransactions = transactions.filter((transaction) =>
    ["ESCROW", "COMPLETED", "REFUNDED", "DISPUTED"].includes(transaction.status)
  );
  const initiationTransactions = transactions.filter((transaction) => transaction.status === "PENDING");
  const activeDisputeCandidate =
    transactions.find((transaction) => transaction.id === "txn_rental_live") ||
    transactions.find((transaction) => transaction.currentUserBooking);

  const earningsSummary = {
    totalPlatformFees: Number(
      transactions
        .filter((transaction) => transaction.status === "COMPLETED")
        .reduce((sum, transaction) => sum + transaction.platformFee, 0)
        .toFixed(2)
    ),
    protectedVolume: Number(
      transactions
        .filter((transaction) => ["ESCROW", "DISPUTED"].includes(transaction.status))
        .reduce((sum, transaction) => sum + transaction.totalAmount, 0)
        .toFixed(2)
    )
  };

  const recentTransactions = [
    ...manualEntries,
    ...transactions
      .filter((transaction) => transaction.currentUserBooking)
      .map((transaction) => ({
        id: `wallet_${transaction.id}`,
        title: transaction.title,
        type: transaction.type,
        amount: transaction.totalAmount,
        direction: "debit",
        status: transaction.status,
        timestamp: transaction.timeline[transaction.timeline.length - 1]?.timestamp
      }))
  ]
    .sort((first, second) => second.timestamp.localeCompare(first.timestamp))
    .slice(0, 6);

  return (
    <PrototypeContext.Provider
      value={{
        transactions,
        selectedTransaction,
        trackedTransactions,
        initiationTransactions,
        wallet,
        recentTransactions,
        disputedTransactions,
        activeDisputeCandidate,
        earningsSummary,
        selectTransaction,
        payTransaction,
        completeTransaction,
        raiseDispute,
        resolveDispute,
        withdrawAll
      }}
    >
      {children}
    </PrototypeContext.Provider>
  );
}

export function usePrototype() {
  const context = useContext(PrototypeContext);

  if (!context) {
    throw new Error("usePrototype must be used inside PrototypeProvider");
  }

  return context;
}
