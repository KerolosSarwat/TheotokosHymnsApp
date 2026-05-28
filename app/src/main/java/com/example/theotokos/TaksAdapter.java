package com.example.theotokos;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class TaksAdapter extends RecyclerView.Adapter<TaksAdapter.TaksViewHolder> {

    private List<Taks> taksList;
    private TaksActivity activity;

    public TaksAdapter(List<Taks> taksList, TaksActivity activity) {
        this.taksList = taksList;
        this.activity = activity;
    }

    @NonNull
    @Override
    public TaksViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_layout, parent, false);
        return new TaksViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaksViewHolder holder, int position) {
        Taks taks = taksList.get(position);
        holder.titleTextView.setText(taks.getTitle());
        holder.itemView.setOnClickListener(v -> {
            activity.showTaksDetails(taks);
        });
    }

    @Override
    public int getItemCount() {
        return taksList.size();
    }

    public static class TaksViewHolder extends RecyclerView.ViewHolder {
        TextView titleTextView;

        public TaksViewHolder(@NonNull View itemView) {
            super(itemView);
            titleTextView = itemView.findViewById(R.id.titleTextView);
        }
    }
}