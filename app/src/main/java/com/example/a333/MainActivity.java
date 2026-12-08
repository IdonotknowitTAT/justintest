package com.example.a333;

import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONException;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.widget.Toast;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;


public class MainActivity extends AppCompatActivity {
    SharedPreferences daliy;//存储临时数据
    protected EditText editText;
    Spinner spinner;
    TextView textView;
    Button button1;//今日运势
    Button button2;//占卜
    Button button3;//保存到手机
    Button button4;//设置
    Button button5;//六爻
    int buttonput;
    String saveQuestion = "";//当前结果对应的问题，避免保存时读到后来改过的输入

    static final int MODE_DAILY = 1;
    static final int MODE_QUESTION = 2;
    static final int MODE_LIUYAO = 3;

    private static String last_click = "1";
    private static String last_get = null;
    /** 进页面时的皮肤编号，用于从设置页返回后判断要不要换肤。 */
    private int skinAtCreate;
    /** 应用内启动页每次进程只播一次：换皮肤重建界面时不再闪。 */
    private static boolean splashShown = false;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Skin.applyTheme(this);//换肤必须发生在 setContentView 之前
        skinAtCreate = Skin.current(this);
        setContentView(R.layout.activity_main);
        Skin.decorate(this);//NERV 皮肤的 MAGI 三联面板
        showSplashOnce();
        editText = findViewById(R.id.editText);//输入框
        spinner = findViewById(R.id.spinner);//牌阵列表
        textView = findViewById(R.id.textView);//输出
        button1 = findViewById(R.id.button1);//按钮是今日运势
        button2 = findViewById(R.id.button2);//按钮是询问问题
        button3 = findViewById(R.id.button3);//按钮是保存到手机
        button4 = findViewById(R.id.button4);//按钮是设置
        button5 = findViewById(R.id.button5);//按钮是六爻起挂
        daliy=getSharedPreferences("DailyDate",MODE_PRIVATE);//临时存储每日运势
        ToDeepseek.init(this);//传输上下文
        button3.setEnabled(false);//按钮3默认关闭

        button1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd");//获取时间，格式是年，月，日
                String todaydate = sdf.format(new Date());
                last_click = daliy.getString("lastclick", "");//从SharedPreferences获取上次的时间
                last_get = daliy.getString("lastget", "");//从SharedPreferences获取上次的回答
                if (last_click.equals(todaydate) && last_get != null && !last_get.isEmpty()) {//如果相同就直接使用上次的结果
                    textView.setTextColor(Skin.color(MainActivity.this, R.attr.skinText));
                    textView.setText(last_get);
                    setSaveReady(MODE_DAILY, "");
                    return;
                }
                daliy.edit().remove("lastclick").apply();
                daliy.edit().remove("lastget").apply();
                StringBuilder str1 = new StringBuilder("你是一个占卜师，用户抽到");//写提示词
                taluopaijisuan today = new taluopaijisuan();
                String pai = today.fanyi(today.taluoapi1(3)) + "\n";//抽到的牌
                str1.append(pai);
                // str1.append("字数要在300左右");
                str1.append("请从1到5星评价一下今天的运势，该对话是一次性对话，请客观公正的处理");
                textView.setText("✨ 正在生成运势...");
                beginRequest(MODE_DAILY, "");
                textView.setText(pai);
                //textView.setMovementMethod(new ScrollingMovementMethod());//滑框
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        ToDeepseek.callDeepSeekStream(str1.toString(), new ToDeepseek.StreamCallback() {
                            @Override
                            public void onNewSegment(String segment) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        textView.append(segment);
                                    }
                                });
                            }

                            @Override
                            public void onFinished(String fullText) {
                                String ans = pai + fullText;
                                daliy.edit().putString("lastclick", todaydate)//将时间戳和回答写入SharedPreferences
                                        .putString("lastget", ans)
                                        .apply();

                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        textView.setTextColor(Skin.color(MainActivity.this, R.attr.skinText));
                                        last_get = ans;
                                        finishRequest(true);
                                    }
                                });
                            }

                            @Override
                            public void onError(Exception e) {
                                e.printStackTrace();
                                String errorMsg = errorText(e);
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        textView.setText(errorMsg);
                                        finishRequest(false);
                                    }
                                });
                            }
                        });
                    }
                }).start();
            }
        });

        button2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String shuru = editText.getText().toString().trim(); //获取用户输入
                if (shuru.isEmpty()) {
                    textView.setText("⚠️ 请输入问题后再占卜");
                    button3.setEnabled(false);//警告文字不能被当成结果保存
                    return;  // 不继续执行后续抽牌和网络请求
                }
                String paizhe = spinner.getSelectedItem().toString();//获取牌阵
                String shumu = paizhe.replaceAll("\\D+", "");//获取牌阵中的数字
                int number = taluopaizheng.shumu(Integer.parseInt(shumu));//通过排阵上的数字确定抽几张
                String paizhejieshi = taluopaizheng.paizhengjieshi(Integer.parseInt(shumu));//通过排阵上的数字来获取排阵解释
                taluopaijisuan tlp = new taluopaijisuan();
                String pai = tlp.fanyi(tlp.taluoapi1(number));//通过数字抽取牌
                StringBuilder str2 = new StringBuilder();
                str2.append("你是一个占卜师,用户的问题是");
                str2.append(shuru);
                str2.append("牌阵是：");
                str2.append(paizhe);
                str2.append("解释是：");
                str2.append(paizhejieshi);
                str2.append("用户抽到的牌是：");
                str2.append(pai);
                str2.append("该对话是一次性对话，请客观公正的处理");
                textView.setText("✨ 正在生成运势...");
                beginRequest(MODE_QUESTION, shuru);
                textView.setText(pai + "\n");
                //textView.setMovementMethod(new ScrollingMovementMethod());//滑框
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        ToDeepseek.callDeepSeekStream(str2.toString(), new ToDeepseek.StreamCallback() {
                            @Override
                            public void onNewSegment(String segment) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        textView.append(segment);
                                    }
                                });
                            }

                            @Override
                            public void onFinished(String fullText) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        textView.setTextColor(Skin.color(MainActivity.this, R.attr.skinText));
                                        finishRequest(true);
                                    }
                                });
                            }

                            @Override
                            public void onError(Exception e) {
                                e.printStackTrace();
                                String errorMsg = errorText(e);
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        textView.setText(errorMsg);
                                        finishRequest(false);
                                    }
                                });
                            }
                        });
                    }
                }).start();
            }
        });

        button3.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String answer = textView.getText().toString().trim();//获取deepseek回答
                if (answer.isEmpty()) {
                    Toast.makeText(MainActivity.this, "当前没有可保存的内容", Toast.LENGTH_SHORT).show();
                    return;
                }
                String label;
                switch (buttonput) {
                    case MODE_DAILY:
                        label = "今日运势";
                        break;
                    case MODE_LIUYAO:
                        label = saveQuestion.isEmpty() ? "六爻占卜" : "六爻占卜：" + saveQuestion;
                        break;
                    case MODE_QUESTION:
                    default:
                        label = saveQuestion.isEmpty() ? "占卜" : saveQuestion;
                        break;
                }
                String exportTime = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
                StringBuilder neiro = new StringBuilder();//写内容
                neiro.append("问题是").append(label).append("\n\n");
                neiro.append("回答是").append(answer).append("\n\n");
                neiro.append("导出时间是").append(exportTime);

                String safeName = label.replaceAll("[\\\\/:：*?\"<>|\\s]+", "_");//替换文件名中的非法符号
                if (safeName.isEmpty()) {
                    safeName = "占卜";
                }
                if (safeName.length() > 40) {
                    safeName = safeName.substring(0, 40);
                }
                String filename = safeName + "_" + exportTime + ".txt";
                try {
                    String location = saveResultFile(filename, neiro.toString());
                    Toast.makeText(MainActivity.this, "已保存到：" + location, Toast.LENGTH_LONG).show();
                    button3.setEnabled(false);//防止重复保存同一份结果
                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(MainActivity.this, "保存失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                    button3.setEnabled(true);//保存失败时保留重试机会
                }
            }
        });

        button4.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
            }
        });

        button5.setOnClickListener(new button5(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Skin.current(this) != skinAtCreate) {//在设置页换了皮肤，回来时重建界面
            recreate();
        }
    }

    /** 应用内启动页：只在进程第一次进入主页时淡出一次，之后重建界面直接跳过。 */
    private void showSplashOnce() {
        final View splash = findViewById(R.id.splashOverlay);
        if (splash == null) {
            return;
        }
        if (splashShown) {
            splash.setVisibility(View.GONE);
            return;
        }
        splashShown = true;
        splash.animate()
                .alpha(0f)
                .setStartDelay(380L)
                .setDuration(520L)
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        splash.setVisibility(View.GONE);
                    }
                })
                .start();
    }

    /**
     * 保存文本结果。Android 10 及以上写入公共“下载”目录，
     * 这样文件不会被卸载删除，也能被文件管理器直接看到；旧版本保持应用专属目录。
     */
    private String saveResultFile(String filename, String content) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IOException("无法创建下载文件");
            }
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) {
                    throw new IOException("无法写入下载文件");
                }
                os.write(content.getBytes(StandardCharsets.UTF_8));
            }
            return "下载/" + filename;
        }

        File dir = getExternalFilesDir(null);
        if (dir == null) {
            dir = getFilesDir();
        }
        File file = new File(dir, filename);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return file.getAbsolutePath();
    }

    /**
     * 统一记录当前结果属于哪种占卜、对应哪个问题。
     * 保存时只使用这里记录的值，避免用户改过输入框后把结果存到错误的问题下。
     */
    void setSaveTarget(int mode, String question) {
        buttonput = mode;
        saveQuestion = question == null ? "" : question.trim();
    }

    /** 发起请求时禁用所有操作按钮和保存按钮，防止重复请求或保存中间状态。 */
    void beginRequest(int mode, String question) {
        setSaveTarget(mode, question);
        button1.setEnabled(false);
        button2.setEnabled(false);
        button3.setEnabled(false);
        button5.setEnabled(false);
    }

    /** 请求结束后恢复操作按钮；只有成功拿到结果才允许保存。 */
    void finishRequest(final boolean success) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                button1.setEnabled(true);
                button2.setEnabled(true);
                button5.setEnabled(true);
                button3.setEnabled(success);
            }
        });
    }

    /** 后端异常里已经带了「请求失败:」前缀，这里避免再叠一层，只补缺失的情况。 */
    private String errorText(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            return "请求失败";
        }
        return msg.startsWith("请求失败") ? msg : "请求失败：" + msg;
    }
    /** 给 button5 这类辅助入口用的输入提示：显示一行警告，并禁用“保存”。 */
    void showWarning(String message) {
        textView.setText(message);
        button3.setEnabled(false);
    }

    /** 离线结果或当天缓存已经就绪，直接允许保存。 */
    void setSaveReady(final int mode, final String question) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                setSaveTarget(mode, question);
                button3.setEnabled(true);
            }
        });
    }


}