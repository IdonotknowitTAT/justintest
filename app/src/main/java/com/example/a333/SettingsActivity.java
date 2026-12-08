package com.example.a333;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.ChipGroup;

public class SettingsActivity extends AppCompatActivity {
    Button buttonreturn;
    Button buttonkeep;
    SharedPreferences apidata;
    EditText deepseekapi;
    Switch switchshowreasoning;
    Switch switchliuyaousedeepseekapi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Skin.applyTheme(this);//换肤必须发生在 setContentView 之前
        setContentView(R.layout.activity_settings);
        buttonreturn = findViewById(R.id.button5);
        buttonkeep=findViewById(R.id.buttonkeepall);
        deepseekapi=findViewById(R.id.editdeepseekapi);
        switchshowreasoning=findViewById(R.id.switch_showreasoning);
        switchliuyaousedeepseekapi=findViewById(R.id.switch_liuyaousedeepseekapi);
        apidata=getSharedPreferences("DailyDate",MODE_PRIVATE);
        deepseekapi.setText(apidata.getString("deepseekapi",""));
        switchshowreasoning.setChecked(apidata.getBoolean("showreasoning",false));
        switchliuyaousedeepseekapi.setChecked(apidata.getBoolean("useaitoknow",false));

        //—— 外观皮肤：只写 ui_skin 一个键，切换后原地重建界面 ——
        final ChipGroup chipGroup = findViewById(R.id.chipGroupSkin);
        chipGroup.check(chipIdOf(Skin.current(this)));
        View.OnClickListener skinClick = new View.OnClickListener() {
            @Override
            public void onClick(final View v) {
                int target = skinOf(v.getId());
                if (target == Skin.current(SettingsActivity.this)) {
                    return;
                }
                Skin.set(SettingsActivity.this, target);
                Toast.makeText(SettingsActivity.this,
                        getString(R.string.settings_skin_applied) + " · " + Skin.name(target),
                        Toast.LENGTH_SHORT).show();
                //下一帧再重建，避免在点击回调里直接销毁当前 Activity
                v.post(new Runnable() {
                    @Override
                    public void run() {
                        recreate();
                    }
                });
            }
        };
        findViewById(R.id.chipYoshino).setOnClickListener(skinClick);
        findViewById(R.id.chipNerv).setOnClickListener(skinClick);
        findViewById(R.id.chipAstral).setOnClickListener(skinClick);

        buttonreturn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        buttonkeep.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String deepseek=deepseekapi.getText().toString().trim();
                SharedPreferences.Editor editor=apidata.edit();
                if(!deepseek.isEmpty()){
                    editor.putString("deepseekapi",deepseek);
                }else{
                    editor.remove("deepseekapi");//清空输入后保存，等同于删除旧 Key
                }
                editor.putBoolean("showreasoning",switchshowreasoning.isChecked())
                        .putBoolean("useaitoknow",switchliuyaousedeepseekapi.isChecked())
                        .apply();
            }
        });
    }

    private static int chipIdOf(int skin) {
        if (skin == Skin.NERV) {
            return R.id.chipNerv;
        }
        if (skin == Skin.ASTRAL) {
            return R.id.chipAstral;
        }
        return R.id.chipYoshino;
    }

    private static int skinOf(int chipId) {
        if (chipId == R.id.chipNerv) {
            return Skin.NERV;
        }
        if (chipId == R.id.chipAstral) {
            return Skin.ASTRAL;
        }
        return Skin.YOSHINO;
    }
}
