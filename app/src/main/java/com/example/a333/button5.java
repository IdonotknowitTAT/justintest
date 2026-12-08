package com.example.a333;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

public class button5 implements View.OnClickListener {
    private final MainActivity activity;

    public button5(MainActivity activity) {
        this.activity = activity;
    }

    @Override
    public void onClick(View view) {
        int[]a=new int[6];
        SharedPreferences sp=view.getContext().getSharedPreferences("DailyDate", Context.MODE_PRIVATE);
        boolean isallowusseai=sp.getBoolean("useaitoknow",false);
        liuyaodaima liuyaodaima = new liuyaodaima();
        EditText editText = view.getRootView().findViewById(R.id.editText);//从根处获取输入框
        TextView textView = view.getRootView().findViewById(R.id.textView);//获取输出框
        String shuru = editText.getText().toString().trim();//从输入框内获取文字
        if (shuru.isEmpty()) {//没写问题就不起卦，避免“无问题的卦”被当成结果
            activity.showWarning("⚠️ 请先写下问题，再起卦");
            return;
        }
        StringBuilder shuruci = new StringBuilder();
        shuruci.append("你是解读六爻的人，用户的问题是");
        shuruci.append(shuru);
        shuruci.append("用户的卦象是");
        shuruci.append("\n");
        for (int i = 0; i <= 5; i++) {
            a[i]=liuyaodaima.dangeguanxiang();
        }
        shuruci.append(GuaGenerator.getGuaResult(a));
        if(!isallowusseai){
            shuruci.append("\n");
            shuruci.append("由于deepseek在识别六爻卦象会消耗大量token");
            shuruci.append("请自行复制去询问deepseek");
            shuruci.append("提示词也已经给予");
            textView.setText(shuruci.toString());
            activity.setSaveReady(MainActivity.MODE_LIUYAO, shuru);

        }else {
            textView.setText("✨ 正在生成卦象...");
            activity.beginRequest(MainActivity.MODE_LIUYAO, shuru);
            final boolean[] first = {true};
        new Thread(new Runnable() {//网络请求放到子线程，避免阻塞主线程
            @Override
            public void run() {
                ToDeepseek.callDeepSeekStream(shuruci.toString(), new ToDeepseek.StreamCallback() {
                    @Override
                    public void onNewSegment(String segment) {
                        textView.post(new Runnable() {//post保证切回主线程更新界面
                            @Override
                            public void run() {
                                if (first[0]) {
                                    textView.setText(segment);
                                    first[0] = false;
                                } else {
                                    textView.append(segment);
                                }
                            }
                        });
                    }

                    @Override
                    public void onFinished(String fullText) {
                        activity.finishRequest(true);
                    }

                    @Override
                    public void onError(Exception e) {
                        e.printStackTrace();
                        textView.post(new Runnable() {//post切回主线程提示错误
                            @Override
                            public void run() {
                                textView.setText("请求失败：" + e.getMessage());//显示错误信息
                                activity.finishRequest(false);
                            }
                        });
                    }
                });
            }
        }).start();

        }

    }
}
