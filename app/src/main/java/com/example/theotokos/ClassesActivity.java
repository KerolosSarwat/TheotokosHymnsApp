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
        if(current==null||(!current.isAdmin()&&!current.isServant())){finish();return;}
        recyclerView=findViewById(R.id.classesRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        loadClasses();
    }

    private void loadClasses(){
        new Thread(()->{
            try{
                JSONArray rows=new SupabaseAuthClient(this).loadVisibleClasses();
                List<JSONObject> loaded=new ArrayList<>();
                for(int i=0;i<rows.length();i++)loaded.add(rows.getJSONObject(i));

                // Stage managers need a direct stage view; student visibility must not depend
                // on creating or assigning a class for that stage.
                User current=DataCache.getInstance(this).getUser();
                if(current!=null && current.isServant() && current.getAssignedStages()!=null){
                    for(String stageName:current.getAssignedStages()){
                        if(stageName==null||stageName.trim().isEmpty())continue;
                        JSONObject stageRef=new JSONObject();
                        stageRef.put("name",stageName.trim());
                        JSONObject classStage=new JSONObject();
                        classStage.put("stage_ref",stageRef);
                        JSONArray stageRows=new JSONArray();
                        stageRows.put(classStage);
                        JSONObject stageView=new JSONObject();
                        stageView.put("name","طلاب مرحلة: "+stageName.trim());
                        stageView.put("class_stages",stageRows);
                        stageView.put("stage_overview",true);
                        loaded.add(stageView);
                    }
                }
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
                Intent intent=new Intent(ClassesActivity.this,StudentListActivity.class);
                intent.putExtra("class_id",row.optString("id",""));
                intent.putExtra("class_name",row.optString("name"));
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