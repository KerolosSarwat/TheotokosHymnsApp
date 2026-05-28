package com.example.theotokos;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.squareup.picasso.Callback;
import com.squareup.picasso.MemoryPolicy;
import com.squareup.picasso.NetworkPolicy;
import com.squareup.picasso.Picasso;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class ViewPagerAdapter extends RecyclerView.Adapter<ViewPagerAdapter.ViewHolder> {

    private final List<String> imageUrls;
    private final OnAllImagesLoadedListener listener;
    private final AtomicInteger loadedImagesCount = new AtomicInteger(0);

    public interface OnAllImagesLoadedListener {
        void onAllImagesLoaded();
        void onImageLoaded(int position);
        void onImageLoadFailed(int position);
    }

    public ViewPagerAdapter(List<String> imageUrls, OnAllImagesLoadedListener listener) {
        this.imageUrls = imageUrls;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_banner_image, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        loadImage(holder, position);
    }

    private void loadImage(ViewHolder holder, int position) {
        String imageUrl = imageUrls.get(position);
        holder.progressBar.setVisibility(View.VISIBLE);
        holder.imageView.setVisibility(View.GONE);
        holder.retryButton.setVisibility(View.GONE);

        Picasso.get()
                .load(imageUrl)
                .into(holder.imageView, new Callback() {
                    @Override
                    public void onSuccess() {
                        holder.progressBar.setVisibility(View.GONE);
                        holder.imageView.setVisibility(View.VISIBLE);
                        holder.retryButton.setVisibility(View.GONE);
                        if (listener != null) {
                            listener.onImageLoaded(position);
                            if (loadedImagesCount.incrementAndGet() == imageUrls.size()) {
                                listener.onAllImagesLoaded();
                            }
                        }
                    }

                    @Override
                    public void onError(Exception e) {
                        holder.progressBar.setVisibility(View.GONE);
                        holder.imageView.setVisibility(View.GONE);
                        holder.retryButton.setVisibility(View.VISIBLE);
                        if (listener != null) {
                            listener.onImageLoadFailed(position);
                        }
                    }
                });

        holder.retryButton.setOnClickListener(v -> {
            // Clear cache and retry for this specific image
            Picasso.get().invalidate(imageUrl);
            loadImage(holder, position);
        });
    }

    @Override
    public int getItemCount() {
        return imageUrls.size();
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView imageView;
        ProgressBar progressBar;
        Button retryButton;

        ViewHolder(View itemView) {
            super(itemView);
            imageView = itemView.findViewById(R.id.bannerImageView);
            progressBar = itemView.findViewById(R.id.progressBar);
            retryButton = itemView.findViewById(R.id.retryButton);
        }
    }
}
