package com.example.theotokos;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class AgbyaAdapter extends RecyclerView.Adapter<AgbyaAdapter.AgbyaViewHolder> {

    private List<Agbya> agbyaList;
    private AgbyaActivity activity;

    public AgbyaAdapter(List<Agbya> agbyaList, AgbyaActivity activity) {
        this.agbyaList = agbyaList;
        this.activity = activity;
    }

    @NonNull
    @Override
    public AgbyaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_layout, parent, false);
        return new AgbyaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AgbyaViewHolder holder, int position) {
        Agbya agbya = agbyaList.get(position);
        holder.titleTextView.setText(agbya.getTitle());
        holder.itemView.setOnClickListener(v -> {
            activity.showAgbyaDetails(agbya);
        });
    }

    @Override
    public int getItemCount() {
        return agbyaList.size();
    }

    public static class AgbyaViewHolder extends RecyclerView.ViewHolder {
        TextView titleTextView;

        public AgbyaViewHolder(@NonNull View itemView) {
            super(itemView);
            titleTextView = itemView.findViewById(R.id.titleTextView);
        }
    }
}