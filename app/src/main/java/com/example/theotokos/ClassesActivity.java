package com.example.theotokos;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ClassesActivity extends BaseActivity {
    private RecyclerView recyclerView;
    private final List<JSONObject> classes=new ArrayList<>();

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);setContentView(R.layout.activity_classes);
        if(getSupportActionBar()!=null)getSupportActionBar().hide();
        User current=DataCache.getInstance(this).getUser();
        if(current==null||(!current.isAdmin()&&!current.isServant()
                && !"admin".equalsIgnoreCase(current.getAccountRole())
                && !"teacher".equalsIgnoreCase(current.getAccountRole()))){finish();return;}
        recyclerView=findViewById(R.id.classesRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        loadClasses();
    }

    private void loadClasses(){
        new Thread(()->{
            try{
                JSONArray rows=new SupabaseAuthClient(this).loadVisibleClasses(DataCache.getInstance(this).getUser());
                List<JSONObject> loaded=new ArrayList<>();
                for(int i=0;i<rows.length();i++)loaded.add(rows.getJSONObject(i));

                runOnUiThread(()->{classes.clear();classes.addAll(loaded);recyclerView.setAdapter(new ClassesAdapter());});
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"تعذر تحميل الفصول من Supabase: "+e.getMessage(),Toast.LENGTH_LONG).show());}
        }).start();
    }

    private class ClassesAdapter extends RecyclerView.Adapter<ClassesAdapter.Holder>{
        @NonNull public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type){
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_class,parent,false));
        }
        public void onBindViewHolder(@NonNull Holder h,int position){
            JSONObject row=classes.get(position);h.title.setText(row.optString("name","فصل"));
            h.itemView.setOnClickListener(v->{
                if (!row.optBoolean("can_view_students", false)) {
                    Toast.makeText(ClassesActivity.this, "هذا الفصل متاح لك بصلاحيات أخرى، وليس لديك صلاحية عرض قائمة الطلاب.", Toast.LENGTH_LONG).show();
                    return;
                }
                Intent intent=new Intent(ClassesActivity.this,StudentListActivity.class);
                String classId=row.optString("id","");
                if(classId.isEmpty()){Toast.makeText(ClassesActivity.this,"معرّف الفصل غير متاح",Toast.LENGTH_SHORT).show();return;}
                intent.putExtra("class_id",classId);
                intent.putExtra("class_name",row.optString("name"));
                intent.putExtra("can_view_students",row.optBoolean("can_view_students",false));
                JSONArray stageRows=row.optJSONArray("class_stages");ArrayList<String> stageNames=new ArrayList<>();
                if(stageRows!=null)for(int i=0;i<stageRows.length();i++){
                    JSONObject classStage=stageRows.optJSONObject(i);
                    JSONObject stage=classStage==null?null:classStage.optJSONObject("stage_ref");
                    if(stage!=null){
                        String stageName=stage.optString("name","").trim();
                        if(!stageName.isEmpty()&&!stageNames.contains(stageName))stageNames.add(stageName);
                    }
                }
                intent.putStringArrayListExtra("class_stages",stageNames);startActivity(intent);
            });
        }
        public int getItemCount(){return classes.size();}
        class Holder extends RecyclerView.ViewHolder{TextView title;Holder(View v){super(v);title=v.findViewById(R.id.classNameTextView);}}
    }
    @Override protected int getNavigationMenuItemId(){return R.id.nav_home;}
}