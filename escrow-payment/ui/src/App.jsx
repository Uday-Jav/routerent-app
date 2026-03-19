import { Navigate, Route, Routes } from "react-router-dom";
import Shell from "./components/Shell";
import AdminScreen from "./screens/AdminScreen";
import DisputeScreen from "./screens/DisputeScreen";
import PaymentScreen from "./screens/PaymentScreen";
import TrackerScreen from "./screens/TrackerScreen";
import WalletScreen from "./screens/WalletScreen";

export default function App() {
  return (
    <Shell>
      <Routes>
        <Route path="/" element={<Navigate to="/payment" replace />} />
        <Route path="/payment" element={<PaymentScreen />} />
        <Route path="/tracker" element={<TrackerScreen />} />
        <Route path="/wallet" element={<WalletScreen />} />
        <Route path="/dispute" element={<DisputeScreen />} />
        <Route path="/admin" element={<AdminScreen />} />
      </Routes>
    </Shell>
  );
}
