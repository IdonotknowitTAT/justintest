package com.example.a333;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;

import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * 三套皮肤的唯一切换入口。
 * <p>
 * 只做三件事：记一个皮肤编号、换主题、读主题里的皮肤色值。
 * 不碰抽牌、请求、存储和保存逻辑，也不改动任何已有键名
 * （唯一新增的是 DailyDate 里的 ui_skin）。
 */
public final class Skin {

    public static final int YOSHINO = 0;
    public static final int NERV = 1;
    public static final int ASTRAL = 2;

    private static final String PREFS = "DailyDate";
    private static final String KEY = "ui_skin";

    private static final int[] THEMES = {
            R.style.SkinThemeYoshino,
            R.style.SkinThemeNerv,
            R.style.SkinThemeAstral
    };

    private static final String[] NAMES = {"四糸乃", "NERV", "星枢"};

    private Skin() {
    }

    /** 当前皮肤编号，非法值一律回落到四糸乃。 */
    public static int current(Context context) {
        int id = prefs(context).getInt(KEY, YOSHINO);
        return (id >= 0 && id < THEMES.length) ? id : YOSHINO;
    }

    public static void set(Context context, int id) {
        if (id < 0 || id >= THEMES.length) {
            return;
        }
        prefs(context).edit().putInt(KEY, id).apply();
    }

    public static String name(int id) {
        return (id >= 0 && id < NAMES.length) ? NAMES[id] : NAMES[0];
    }

    public static int themeOf(int id) {
        return THEMES[(id >= 0 && id < THEMES.length) ? id : 0];
    }

    /** 必须在 setContentView 之前调用，否则换不了主题。 */
    public static void applyTheme(Activity activity) {
        activity.setTheme(themeOf(current(activity)));
        applySystemBars(activity, current(activity) == YOSHINO);
    }

    /**
     * 状态栏 / 导航栏：浅色皮肤用深色图标，深色皮肤用浅色图标。
     * 主题里的 android:statusBarColor 只在窗口创建时读一次，
     * 换肤发生在窗口创建之后，所以这里显式再刷一遍。
     */
    private static void applySystemBars(Activity activity, boolean lightIconsAreDark) {
        Window window = activity.getWindow();
        if (window == null) {
            return;
        }
        window.setStatusBarColor(color(activity, android.R.attr.statusBarColor));
        window.setNavigationBarColor(color(activity, android.R.attr.navigationBarColor));
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(lightIconsAreDark);
            controller.setAppearanceLightNavigationBars(lightIconsAreDark);
        }
    }

    /**
     * 取当前主题里的皮肤属性色（例如 R.attr.skinText）。
     * 结果文字以前被写死成蓝色，现在改为跟随皮肤。
     */
    public static int color(Context context, int attr) {
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(attr, value, true)) {
            if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT
                    && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                return value.data;
            }
            if (value.resourceId != 0) {
                return ContextCompat.getColor(context, value.resourceId);
            }
        }
        return 0xFF1D3A58;
    }

    /**
     * 只给 NERV 皮肤用的 MAGI 三联面板：
     * 其他皮肤里这块是 GONE，布局会自动收起来，所以三套共用一份 layout。
     */
    public static void decorate(Activity activity) {
        View magi = activity.findViewById(R.id.magiStrip);
        if (magi != null) {
            magi.setVisibility(current(activity) == NERV ? View.VISIBLE : View.GONE);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
