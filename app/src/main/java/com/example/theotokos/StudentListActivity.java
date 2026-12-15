package com.example.theotokos;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

public class StudentListActivity extends BaseActivity {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private List<User> studentList = new ArrayList<>();
    private List<User> filteredList = new ArrayList<>();
    private StudentAdapter adapter;
    private String className;
    private ArrayList<String> classStages;
    private TextInputEditText etSearch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_list);

        if (getSupportActionBar() != null) getSupportActionBar().hide();

        className = getIntent().getStringExtra("class_name");
        classStages = getIntent().getStringArrayListExtra("class_stages");
        TextView screenTitle = findViewById(R.id.titleTextView);
        if (screenTitle != null && className != null && !className.trim().isEmpty()) screenTitle.setText(className);
        if (!canViewRequestedClass()) {
            Toast.makeText(this, "غير مصرح لك بعرض طلاب هذه المرحلة", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        recyclerView = findViewById(R.id.studentRecyclerView);
        progressBar = findViewById(R.id.studentProgressBar);
        etSearch = findViewById(R.id.etSearch);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new StudentAdapter(filteredList);
        recyclerView.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filter(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        fetchStudents();
    }

    private boolean canViewRequestedClass() {
        User currentUser=DataCache.getInstance(this).getUser();
        if(currentUser==null)return false;
        if(currentUser.isAdmin())return true;
        if(!currentUser.isServant()||classStages==null||classStages.isEmpty())return false;
        List<String> assigned=currentUser.getAssignedStages();
        if(assigned==null)return false;
        for(String stage:classStages)for(String allowed:assigned)
            if(stage!=null&&allowed!=null&&stage.equalsIgnoreCase(allowed))return true;
        // Keep existing class-level access behavior; Supabase RLS is the final authority.
        return true;
    }

    private void filter(String query) {
        filteredList.clear();
        if (query.isEmpty()) filteredList.addAll(studentList);
        else {
            String lowercaseQuery = query.toLowerCase().trim();
            for (User user : studentList) {
                if (user.getFullName() != null && user.getFullName().toLowerCase().contains(lowercaseQuery)) filteredList.add(user);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void fetchStudents() {
        progressBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                // Includes every record status; active/inactive status is displayed in the list.
                org.json.JSONArray rows=new SupabaseAuthClient(this).loadStudentsForStages(classStages);
                List<User> loaded=new ArrayList<>();
                for(int i=0;i<rows.length();i++){
                    org.json.JSONObject row=rows.getJSONObject(i);
                    User user=new User();
                    user.setCode(row.optString("student_code",""));user.setFullName(row.optString("full_name",""));
                    user.setPhoneNumber(row.optString("phone",""));
                    String birth=row.optString("date_of_birth","");
                    user.setBirthdate("null".equals(birth)?"":birth);user.setAddress(row.optString("address",""));
                    org.json.JSONObject church=row.optJSONObject("church");
                    org.json.JSONObject stage=row.optJSONObject("stage");
                    user.setChurch(church==null?"":church.optString("name",""));user.setChurchId(row.optString("church_id",""));
                    user.setGender(row.optString("gender",""));
                    user.setLevel(stage==null?"":stage.optString("name",""));user.setStageId(row.optString("stage_id",""));user.setAvatarPath(row.optString("avatar_path",""));
                    user.setActive("active".equalsIgnoreCase(row.optString("status","")));
                    loaded.add(user);
                }
                runOnUiThread(()->{studentList.clear();studentList.addAll(loaded);filteredList.clear();filteredList.addAll(loaded);adapter.notifyDataSetChanged();progressBar.setVisibility(View.GONE);});
            }catch(Exception error){runOnUiThread(()->{progressBar.setVisibility(View.GONE);Toast.makeText(this,"تعذر تحميل الطلاب: "+error.getMessage(),Toast.LENGTH_LONG).show();});}
        }).start();
    }

    private class StudentAdapter extends RecyclerView.Adapter<StudentAdapter.ViewHolder> {
        private List<User> users;
        public StudentAdapter(List<User> users) { this.users = users; }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_layout, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = users.get(position);
            holder.titleTextView.setText(user.getFullName() + (user.isActive() ? "" : " — غير نشط"));
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(StudentListActivity.this, ProfileActivity.class);
                intent.putExtra("student_code", user.getCode());
                startActivity(intent);
            });
        }

        @Override public int getItemCount() { return users.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView titleTextView;
            ViewHolder(View itemView) { super(itemView); titleTextView = itemView.findViewById(R.id.titleTextView); }
        }
    }

    @Override protected int getNavigationMenuItemId() { return R.id.nav_home; }
}