package com.example.theotokos;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import java.util.Arrays;
import java.util.List;

public class ClassesActivity extends BaseActivity {

    private RecyclerView recyclerView;
    private List<String> classes = Arrays.asList("حضانة", "أولى و تانية ابتدائى", "ثالثة و رابعة ابتدائى", "خامسة و سادسة ابتدائى", "اعدادى فما فوق");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_classes);

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        recyclerView = findViewById(R.id.classesRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(new ClassesAdapter(classes));
    }

    private class ClassesAdapter extends RecyclerView.Adapter<ClassesAdapter.ViewHolder> {
        private List<String> classList;

        public ClassesAdapter(List<String> classList) {
            this.classList = classList;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_class, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            String className = classList.get(position);
            holder.classNameTextView.setText(className);
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(ClassesActivity.this, StudentListActivity.class);
                intent.putExtra("class_name", className);
                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() {
            return classList.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView classNameTextView;

            ViewHolder(View itemView) {
                super(itemView);
                classNameTextView = itemView.findViewById(R.id.classNameTextView);
            }
        }
    }
    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_home;
    }
}