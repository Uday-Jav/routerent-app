package com.sharerent.ui.wallet;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.sharerent.R;

import java.util.ArrayList;
import java.util.List;

/**
 * TransactionAdapter — displays wallet transaction history.
 */
public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.TransactionVH> {

    public static class Transaction {
        public String id;
        public String title;
        public String timestamp;
        public double amount; // positive = credit, negative = debit
        public String type; // "add", "withdraw", "deposit", "rental", "earning"

        public Transaction(String title, String timestamp, double amount, String type) {
            this.title = title;
            this.timestamp = timestamp;
            this.amount = amount;
            this.type = type;
        }
    }

    private List<Transaction> transactions = new ArrayList<>();

    public void submitList(List<Transaction> list) {
        this.transactions = list;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TransactionVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transaction, parent, false);
        return new TransactionVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull TransactionVH holder, int position) {
        Transaction txn = transactions.get(position);
        holder.tvTitle.setText(txn.title);
        holder.tvTimestamp.setText(txn.timestamp);

        if (txn.amount >= 0) {
            holder.tvAmount.setText("+₹" + String.format("%.0f", txn.amount));
            holder.tvAmount.setTextColor(holder.itemView.getContext()
                    .getResources().getColor(R.color.primary_accent, null));
        } else {
            holder.tvAmount.setText("-₹" + String.format("%.0f", Math.abs(txn.amount)));
            holder.tvAmount.setTextColor(holder.itemView.getContext()
                    .getResources().getColor(R.color.danger, null));
        }

        // Icon based on type
        switch (txn.type) {
            case "withdraw":
                holder.ivIcon.setImageResource(R.drawable.ic_route);
                break;
            case "deposit":
                holder.ivIcon.setImageResource(R.drawable.ic_deposit);
                break;
            case "earning":
                holder.ivIcon.setImageResource(R.drawable.ic_earnings);
                break;
            default:
                holder.ivIcon.setImageResource(R.drawable.ic_earnings);
                break;
        }
    }

    @Override
    public int getItemCount() {
        return transactions.size();
    }

    static class TransactionVH extends RecyclerView.ViewHolder {
        ImageView ivIcon;
        TextView tvTitle, tvTimestamp, tvAmount;

        TransactionVH(View v) {
            super(v);
            ivIcon = v.findViewById(R.id.ivTxnIcon);
            tvTitle = v.findViewById(R.id.tvTxnTitle);
            tvTimestamp = v.findViewById(R.id.tvTxnTimestamp);
            tvAmount = v.findViewById(R.id.tvTxnAmount);
        }
    }
}
