package com.example.theotokos;

import android.os.Bundle;
import android.widget.ImageView;
import androidx.appcompat.app.AppCompatActivity;
import com.squareup.picasso.Picasso;

public class FullImageActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_full_image);

        ImageView fullImageView = findViewById(R.id.fullImageView);
        findViewById(R.id.closeButton).setOnClickListener(v -> finish());

        String imageUrl = getIntent().getStringExtra("image_url");
        if (imageUrl != null) {
            Picasso.get().load(imageUrl).into(fullImageView);
        }
    }
}