package com.example.theotokos;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class StudentListActivity extends BaseActivity {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private List<User> studentList = new ArrayList<>();
    private List<User> filteredList = new ArrayList<>();
    private StudentAdapter adapter;
    private String className;
    private TextInputEditText etSearch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_list);

        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        className = getIntent().getStringExtra("class_name");
        
        recyclerView = findViewById(R.id.studentRecyclerView);
        progressBar = findViewById(R.id.studentProgressBar);
        etSearch = findViewById(R.id.etSearch);
        
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new StudentAdapter(filteredList);
        recyclerView.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        fetchStudents();
    }

    private void filter(String query) {
        filteredList.clear();
        if (query.isEmpty()) {
            filteredList.addAll(studentList);
        } else {
            String lowercaseQuery = query.toLowerCase().trim();
            for (User user : studentList) {
                if (user.getFullName() != null && user.getFullName().toLowerCase().contains(lowercaseQuery)) {
                    filteredList.add(user);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void fetchStudents() {
        progressBar.setVisibility(View.VISIBLE);
        studentList.clear();

        List<String> levelsToFetch = new ArrayList<>();
        if (className != null) {
            switch (className) {
                case "أولى و تانية ابتدائى":
                    levelsToFetch.add("أولى ابتدائى");
                    levelsToFetch.add("ثانية ابتدائى");
                    break;
                case "ثالثة و رابعة ابتدائى":
                    levelsToFetch.add("ثالثة ابتدائى");
                    levelsToFetch.add("رابعة ابتدائى");
                    break;
                case "خامسة و سادسة ابتدائى":
                    levelsToFetch.add("خامسة ابتدائى");
                    levelsToFetch.add("سادسة ابتدائى");
                    break;
                case "اعدادى فما فوق":
                    levelsToFetch.add("اعدادى");
                    levelsToFetch.add("ثانوى");
                    levelsToFetch.add("جامعيين و خريجين");
                    break;
                default:
                    levelsToFetch.add(className);
                    break;
            }
        }

        if (levelsToFetch.isEmpty()) {
            progressBar.setVisibility(View.GONE);
            return;
        }

        AtomicInteger remainingQueries = new AtomicInteger(levelsToFetch.size());

        for (String level : levelsToFetch) {
            FirebaseDatabase.getInstance().getReference("users")
                    .orderByChild("level").equalTo(level)
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            for (DataSnapshot data : snapshot.getChildren()) {
                                Log.e( "onDataChange:", "onDataChange:"+ data.getKey() );
                                User user = data.getValue(User.class);
                                if (user != null) {
                                    studentList.add(user);
                                }
                            }
                            if (remainingQueries.decrementAndGet() == 0) {
                                filteredList.clear();
                                filteredList.addAll(studentList);
                                adapter.notifyDataSetChanged();
                                progressBar.setVisibility(View.GONE);
                            }
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            if (remainingQueries.decrementAndGet() == 0) {
                                filteredList.clear();
                                filteredList.addAll(studentList);
                                adapter.notifyDataSetChanged();
                                progressBar.setVisibility(View.GONE);
                            }
                            Toast.makeText(StudentListActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }

    private class StudentAdapter extends RecyclerView.Adapter<StudentAdapter.ViewHolder> {
        private List<User> users;

        public StudentAdapter(List<User> users) {
            this.users = users;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_layout, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = users.get(position);
            holder.titleTextView.setText(user.getFullName());
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(StudentListActivity.this, ProfileActivity.class);
                intent.putExtra("student_code", user.getCode());
                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() {
            return users.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView titleTextView;

            ViewHolder(View itemView) {
                super(itemView);
                titleTextView = itemView.findViewById(R.id.titleTextView);
            }
        }
    }
    @Override
    protected int getNavigationMenuItemId() {
        return R.id.nav_home;
    }
}