package com.example.calculator;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 计算器 3.5：离线、无广告，唯一权限为声音调节，数据只存本机。 */
public class MainActivity extends Activity {

    // ---------- 数据 ----------
    static class Entry {
        long seq; String expr; double result; long time; String note = "";
        boolean onTape = true, inArchive = true;
    }

    private final List<Entry> entries = new ArrayList<Entry>();
    private long nextSeq = 1;
    private String expr = "";
    private boolean justEvaluated = false;
    private double ans = 0; private boolean hasAns = false;
    private boolean degMode = true;
    private boolean jumpMode = false; private String jumpNum = "";
    private boolean archiveExpanded = false;
    private long highlightSeq = -1;
    private boolean keyboardHidden = false;
    private boolean sciOpen = false;

    // 设置
    private SharedPreferences prefs;
    private boolean voiceOn = true;
    private int voiceVolume = 80; // 0-100，默认适中偏大
    private boolean voiceVolumeUserSet = false;
    private boolean naturalOrder = true;
    private String language = "zh"; // zh / tw / en
    private int archiveLimit = 100;
    private String bgType = "rice"; // rice/gradient/solid/customColor/customImage/warm/upload
    private String bgValue = "";
    private int bgBrightness = 50;
    private String numberEmoji = "🌞";
    private boolean showNumber = true, showTime = true, showTaiji = true;
    private String nickname = "计算器";
    private String iconChoice = "gold"; // sun/rice/taiji/abacus/gold/fish/upload

    // 视图
    private FrameLayout root;
    private ImageView bgImage;
    private View bgShade;
    private LinearLayout mainCol;
    private LinearLayout keypadPanel, sciPanel, jumpRow, archiveBox;
    private LinearLayout kbWrap; // 科学面板+键盘容器，连续拖动时整体下沉缩小
    private float expandFrac = 0f; // 0正常 0.5扩大 1全屏
    private int kbNormalHeight = 0;
    private float archiveFrac = 0f; // 存档收起进度 0全展 1收起
    private int archiveNormalHeight = 0;
    private ValueAnimator expandAnimator, archiveAnimator;
    private DisplayLayout displayPanel;
    private FrameLayout handleWrap;
    private ScrollView tapeScroll, archiveScroll;
    // 按＝/打开应用/恢复键盘/展开存档时定位最新一条；手动滚动时不抢
    private boolean pendingTapeLatest, pendingTapeSmooth, pendingArchiveLatest;
    private long tapeTouchAt, archiveTouchAt;
    private LinearLayout tapeLayout, archiveLayout;
    private TextView currentExprView, currentResultView, nicknamePill, historyBtn, orderBtn;
    private Button voiceBtn, taijiBtn, degBtn;
    private LinearLayout settingsPanel;
    private ScrollView settingsScrollView; private int settingsScrollY = 0;
    private FrameLayout effectLayer;
    private View voiceEffectView;
    private ValueAnimator voiceEffectAnimator;
    private Runnable voiceEffectEnd;
    private final Button[] digitBtns = new Button[9];
    private TextToSpeech tts; private boolean ttsReady = false;
    private String ttsEnginePkg = "", ttsDiagText = "语音引擎：正在检测…";
    private List<String> ttsCandidates; private int ttsCandidateIndex = 0;
    private TextView ttsDiagView;
    private AudioFocusRequest audioFocusRequest; private boolean streamVolumeAppliedOnce = false;
    private Runnable volPreviewDebounce;
    private final Handler handler = new Handler();

    private static final int[] GROUP_COLORS = {0xFFFFD94D, 0xFF6FD3E7, 0xFFF5A8C9, 0xFF9FE8A9, 0xFFFFB26B, 0xFFC9B8F5};
    private static final int REQ_BG_IMAGE = 11, REQ_ICON_IMAGE = 12, REQ_CUSTOM_IMAGE = 13;

    private int dp(float v) { return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private boolean lightTheme() {
        if (bgType.equals("warm")) return true;
        if (bgType.equals("solid") || bgType.equals("customColor")) {
            int c = parseColor(bgValue, 0xFFFFFFFF);
            double lum = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
            return lum > 0.55;
        }
        return false;
    }
    private int parseColor(String s, int def) {
        try { return Color.parseColor(s); } catch (Exception e) { return def; }
    }
    private int textMain() { return lightTheme() ? 0xFF222222 : 0xFFFFFFFF; }
    private int textDim() { return lightTheme() ? 0xFF8A7F6A : 0xB3FFFFFF; }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("calculator", MODE_PRIVATE);
        loadSettings();
        loadHistory();
        buildUi();
        applyBackground();
        pendingTapeLatest = true; pendingTapeSmooth = false; // 打开应用定位最新一条
        refreshAll();
        initTts();
    }

    @Override protected void onDestroy() {
        clearSpeakerRoute();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }

    // ---------- 设置存取 ----------
    private void loadSettings() {
        voiceOn = prefs.getBoolean("voice_on", true);
        voiceVolume = Math.max(0, Math.min(100, prefs.getInt("voice_volume", 80)));
        voiceVolumeUserSet = prefs.getBoolean("voice_volume_user_set", false);
        naturalOrder = prefs.getBoolean("natural_order", true);
        language = prefs.getString("language", "zh");
        if (!language.equals("zh") && !language.equals("tw") && !language.equals("en")) language = "zh";
        archiveLimit = prefs.getInt("archive_limit", 100);
        bgType = prefs.getString("bg_type", "rice");
        bgValue = prefs.getString("bg_value", "");
        bgBrightness = prefs.getInt("bg_brightness", 50);
        numberEmoji = prefs.getString("number_emoji", "🌞");
        showNumber = prefs.getBoolean("show_number", true);
        showTime = prefs.getBoolean("show_time", true);
        showTaiji = prefs.getBoolean("show_taiji", true);
        sciOpen = prefs.getBoolean("sci_open", false);
        degMode = prefs.getBoolean("deg_mode", true);
        nickname = prefs.getString("nickname", "计算器");
        iconChoice = prefs.getString("icon_choice", "gold");
        nextSeq = prefs.getLong("next_seq", 1);
    }
    private void saveSetting(String k, Object v) {
        SharedPreferences.Editor e = prefs.edit();
        if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else e.putString(k, String.valueOf(v));
        e.apply();
    }

    // ---------- 历史存取（含旧版迁移） ----------
    private void loadHistory() {
        String json = prefs.getString("history_v2", null);
        try {
            if (json != null) {
                JSONArray arr = new JSONArray(json);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    Entry e = new Entry();
                    e.seq = o.optLong("seq", i + 1);
                    e.expr = o.optString("expr", "");
                    e.result = o.optDouble("result", 0);
                    e.time = o.optLong("time", 0);
                    e.note = o.optString("note", "");
                    e.onTape = o.optBoolean("tape", true);
                    e.inArchive = o.optBoolean("archive", true);
                    entries.add(e);
                    if (e.seq >= nextSeq) nextSeq = e.seq + 1;
                }
            } else {
                // 旧版 history_json：最新在前，迁移并编号
                String old = prefs.getString("history_json", null);
                if (old != null) {
                    JSONArray arr = new JSONArray(old);
                    for (int i = arr.length() - 1; i >= 0; i--) {
                        JSONObject o = arr.getJSONObject(i);
                        Entry e = new Entry();
                        e.seq = nextSeq++;
                        e.expr = o.optString("expr", "");
                        e.result = o.optDouble("result", 0);
                        e.time = o.optLong("time", 0);
                        entries.add(e);
                    }
                    saveHistory();
                }
            }
        } catch (Exception ignored) { }
        if (!entries.isEmpty()) { ans = entries.get(entries.size() - 1).result; hasAns = true; }
    }

    private void saveHistory() {
        try {
            JSONArray arr = new JSONArray();
            for (Entry e : entries) {
                JSONObject o = new JSONObject();
                o.put("seq", e.seq); o.put("expr", e.expr); o.put("result", e.result);
                o.put("time", e.time); o.put("note", e.note);
                o.put("tape", e.onTape); o.put("archive", e.inArchive);
                arr.put(o);
            }
            prefs.edit().putString("history_v2", arr.toString())
                    .putLong("next_seq", nextSeq).apply();
        } catch (Exception ignored) { }
    }

    private int archiveCount() {
        int c = 0; for (Entry e : entries) if (e.inArchive) c++; return c;
    }

    private void trimArchive() {
        while (archiveCount() > archiveLimit) {
            Entry oldest = null;
            for (Entry e : entries) if (e.inArchive) { oldest = e; break; }
            if (oldest == null) break;
            oldest.inArchive = false;
            if (!oldest.onTape) entries.remove(oldest);
        }
    }

    // ---------- 界面构建 ----------
    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radiusDp));
        return d;
    }
    private GradientDrawable roundedStroke(int color, float radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable d = rounded(color, radiusDp);
        d.setStroke(dp(strokeDp), strokeColor);
        return d;
    }

    private Button key(String text, int bg, int fg, float textSp) {
        Button b = new Button(this);
        b.setText(text); b.setTextColor(fg); b.setTextSize(textSp);
        b.setAllCaps(false);
        b.setBackground(rounded(bg, 14));
        b.setPadding(dp(2), dp(2), dp(2), dp(2));
        b.setMinWidth(0); b.setMinHeight(0);
        return b;
    }

    private LinearLayout.LayoutParams lp(float weight, int h) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, h, weight);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        return p;
    }

    // 纵向布局整行按钮必须用 MATCH_PARENT 宽度；lp(1f,..) 宽度为 0 只适用于横向行，
    // 误用在纵向列里会让按钮在真机上变成零宽细条、点不到（隐私按钮失效根因）。
    private LinearLayout.LayoutParams fullLp(int h) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, h);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        return p;
    }

    private void buildUi() {
        root = new FrameLayout(this);
        bgImage = new ImageView(this);
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(bgImage, new FrameLayout.LayoutParams(-1, -1));
        bgShade = new View(this);
        root.addView(bgShade, new FrameLayout.LayoutParams(-1, -1));

        mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        mainCol.setPadding(dp(8), dp(8), dp(8), dp(8));
        root.addView(mainCol, new FrameLayout.LayoutParams(-1, -1));

        buildDisplay();
        buildHandle();
        kbWrap = new LinearLayout(this);
        kbWrap.setOrientation(LinearLayout.VERTICAL);
        kbWrap.setClipChildren(true);
        mainCol.addView(kbWrap, new LinearLayout.LayoutParams(-1, -2));
        buildSciPanel();
        buildKeypad();
        if (handleWrap != null) handleWrap.bringToFront();

        effectLayer = new FrameLayout(this);
        effectLayer.setClickable(false);
        root.addView(effectLayer, new FrameLayout.LayoutParams(-1, -1));

        settingsPanel = new LinearLayout(this);
        settingsPanel.setOrientation(LinearLayout.VERTICAL);
        settingsPanel.setVisibility(View.GONE);
        root.addView(settingsPanel, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
    }


    // ---------- 滑动手势 ----------
    // 根因修复：旧版把 OnTouchListener 挂在父布局 displayPanel 上且 return false，
    // 子 ScrollView/按钮消费 ACTION_DOWN 后父级再也收不到 MOVE，滑动失效。
    // 现改用 onInterceptTouchEvent：DOWN 不拦截（按钮/长按/列表滚动照常），
    // 纵向移动超过阈值且列表已到顶/底（或触摸不在列表内）时才拦截接管，
    // 子视图收到 ACTION_CANCEL（取消长按/点击），父级在 onTouchEvent 处理拖动。
    static final int ACT_NONE = GestureLogic.ACT_NONE, ACT_HIDE_KB = GestureLogic.ACT_HIDE_KB,
            ACT_SHOW_KB = GestureLogic.ACT_SHOW_KB, ACT_COLLAPSE_ARCHIVE = GestureLogic.ACT_COLLAPSE_ARCHIVE;

    static int swipeAction(float dy, float dx, float slop, boolean kbHidden,
                           boolean archiveOpen, boolean inScroll,
                           boolean canScrollUp, boolean canScrollDown) {
        return GestureLogic.swipeAction(dy, dx, slop, kbHidden, archiveOpen,
                inScroll, canScrollUp, canScrollDown);
    }

    // ---------- 连续跟手拖动引擎 ----------
    // 下滑：显示屏随手指逐帧扩大，键盘区（kbWrap）同步下沉缩小；
    // 上滑：显示屏随手指慢慢缩小，键盘慢慢升回。松手平滑吸附到 0 / 0.5 / 1 档。
    private void cancelExpandAnim() {
        if (expandAnimator != null) { expandAnimator.cancel(); expandAnimator = null; }
        if (archiveAnimator != null) { archiveAnimator.cancel(); archiveAnimator = null; }
    }

    private int measureKbNormalHeight() {
        if (expandFrac == 0f && kbWrap != null && kbWrap.getHeight() > 0)
            kbNormalHeight = kbWrap.getHeight();
        return kbNormalHeight;
    }

    private void applyExpandFrac(float f) {
        expandFrac = GestureLogic.clampFrac(f);
        if (kbWrap == null) return;
        if (expandFrac >= 1f) {
            kbWrap.setVisibility(View.GONE);
            keyboardHidden = true;
            return;
        }
        keyboardHidden = false;
        kbWrap.setVisibility(View.VISIBLE);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) kbWrap.getLayoutParams();
        if (expandFrac <= 0f) {
            lp.height = LinearLayout.LayoutParams.WRAP_CONTENT;
            kbWrap.setAlpha(1f);
        } else {
            int normal = measureKbNormalHeight();
            lp.height = Math.max(0, GestureLogic.kbHeightForFrac(normal, expandFrac));
            kbWrap.setAlpha(1f - 0.3f * expandFrac);
        }
        kbWrap.setLayoutParams(lp);
    }

    private void animateExpandTo(final float target) {
        cancelExpandAnim();
        // 键盘恢复（吸附到非全屏）时展开的存档先收起，与旧规格一致
        if (target < 1f && archiveExpanded && expandFrac >= 1f) setArchiveExpanded(false);
        if (Math.abs(target - expandFrac) < 0.001f) {
            applyExpandFrac(target);
            if (target < 1f && !archiveExpanded) scrollTapeToLatest(true);
            return;
        }
        expandAnimator = ValueAnimator.ofFloat(expandFrac, target);
        expandAnimator.setDuration(240);
        expandAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        expandAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                applyExpandFrac((Float) a.getAnimatedValue());
            }
        });
        expandAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                // 恢复键盘（非全屏）后定位最新一条，免去手动上滑
                if (target < 1f && !archiveExpanded) scrollTapeToLatest(true);
            }
        });
        expandAnimator.start();
    }

    private void applyArchiveFrac(float g) {
        archiveFrac = GestureLogic.clampFrac(g);
        if (archiveBox == null) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) archiveBox.getLayoutParams();
        if (archiveFrac <= 0f) {
            lp.height = 0; lp.weight = 1f;
            archiveBox.setAlpha(1f);
        } else {
            lp.height = Math.max(0, GestureLogic.kbHeightForFrac(archiveNormalHeight, archiveFrac));
            lp.weight = 0f;
            archiveBox.setAlpha(1f - 0.4f * archiveFrac);
        }
        archiveBox.setLayoutParams(lp);
    }

    private void animateArchiveTo(final float target) {
        if (archiveAnimator != null) { archiveAnimator.cancel(); archiveAnimator = null; }
        if (Math.abs(target - archiveFrac) < 0.001f) {
            applyArchiveFrac(target);
            if (target >= 1f) setArchiveExpanded(false);
            return;
        }
        archiveAnimator = ValueAnimator.ofFloat(archiveFrac, target);
        archiveAnimator.setDuration(220);
        archiveAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        archiveAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                applyArchiveFrac((Float) a.getAnimatedValue());
            }
        });
        archiveAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (target >= 1f) setArchiveExpanded(false);
            }
        });
        archiveAnimator.start();
    }

    private class DisplayLayout extends LinearLayout {
        private float downX, downY;
        private boolean downInScroll, canUpAtDown, canDownAtDown;
        private boolean dragging;
        private boolean archiveMode; // 本次拖动收起存档（存档展开+正常档+上滑）
        private float startFrac;
        private float slop;
        private float lastRawY; private long lastTime; private float velocity; // px/ms

        DisplayLayout() {
            super(MainActivity.this);
            slop = android.view.ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        }

        private ScrollView activeScroll() {
            return archiveExpanded ? archiveScroll : tapeScroll;
        }

        // 记录按下位置。滑动范围=整个显示屏（顶部栏到当前算式区）：
        // 只有真正落在历史/存档列表内容上才按列表边缘逻辑处理；
        // 列表下方空白、当前区、顶部空白都算列表外，上下滑直接拖动。
        private void recordDown(MotionEvent e) {
            downX = e.getX(); downY = e.getY();
            dragging = false; archiveMode = false;
            startFrac = expandFrac;
            lastRawY = e.getRawY(); lastTime = e.getEventTime(); velocity = 0f;
            cancelExpandAnim();
            ScrollView sv = activeScroll();
            downInScroll = false; canUpAtDown = canDownAtDown = false;
            if (sv != null && sv.getVisibility() == View.VISIBLE) {
                int[] loc = new int[2]; int[] my = new int[2];
                sv.getLocationOnScreen(loc); getLocationOnScreen(my);
                float x = e.getX() + my[0], y = e.getY() + my[1];
                boolean inBox = x >= loc[0] && x < loc[0] + sv.getWidth()
                        && y >= loc[1] && y < loc[1] + sv.getHeight();
                float contentBottom = loc[1] + sv.getHeight();
                if (sv.getChildCount() > 0) {
                    View content = sv.getChildAt(0);
                    contentBottom = loc[1] + content.getBottom() - sv.getScrollY();
                }
                downInScroll = inBox && y <= contentBottom;
                if (downInScroll) {
                    canUpAtDown = sv.canScrollVertically(-1);
                    canDownAtDown = sv.canScrollVertically(1);
                }
            }
        }

        private boolean tryStartDrag(MotionEvent e) {
            float dy = e.getY() - downY, dx = e.getX() - downX;
            boolean ok = GestureLogic.canStartDrag(dy, dx, slop * 2, expandFrac,
                    archiveExpanded, downInScroll, canUpAtDown, canDownAtDown);
            if (!ok) return false;
            dragging = true;
            archiveMode = archiveExpanded && expandFrac <= 0f && dy < 0;
            if (archiveMode) {
                archiveNormalHeight = archiveBox.getHeight();
            } else {
                measureKbNormalHeight();
            }
            if (getParent() != null)
                getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }

        private void trackVelocity(MotionEvent e) {
            long dt = e.getEventTime() - lastTime;
            if (dt > 0) {
                float v = (e.getRawY() - lastRawY) / dt;
                velocity = velocity * 0.6f + v * 0.4f;
            }
            lastRawY = e.getRawY(); lastTime = e.getEventTime();
        }

        // 逐帧跟手：扣掉接管阈值避免跳变，手指移多少显示屏底边移多少
        private void dragMove(MotionEvent e) {
            trackVelocity(e);
            float dy = e.getY() - downY;
            float eff = dy - Math.signum(dy) * slop * 2;
            if (archiveMode) {
                applyArchiveFrac(GestureLogic.archiveFracForDrag(eff, archiveNormalHeight));
            } else {
                applyExpandFrac(GestureLogic.fracForDrag(startFrac, eff, kbNormalHeight));
            }
        }

        private void dragEnd(boolean cancelled) {
            if (!dragging) return;
            dragging = false;
            if (archiveMode) {
                boolean collapse = !cancelled
                        && GestureLogic.archiveShouldCollapse(archiveFrac, velocity);
                animateArchiveTo(collapse ? 1f : 0f);
            } else {
                float target = cancelled
                        ? GestureLogic.snapStage(expandFrac, 0f)
                        : GestureLogic.snapStage(expandFrac, velocity);
                // 上滑恢复键盘（吸附档低于起始档）时存档收起
                if (target < startFrac && archiveExpanded) setArchiveExpanded(false);
                animateExpandTo(target);
            }
            archiveMode = false;
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (settingsPanel != null && settingsPanel.getVisibility() == View.VISIBLE)
                return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    recordDown(e);
                    return false; // 不拦截 DOWN：按钮/条目长按/列表滚动照常
                case MotionEvent.ACTION_MOVE:
                    if (dragging) return true;
                    return tryStartDrag(e); // 接管后子视图收 CANCEL，长按/点击自动取消
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    return false;
            }
            return false;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (settingsPanel != null && settingsPanel.getVisibility() == View.VISIBLE)
                return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    // 空白/当前算式区/顶部空白由显示屏自己消费 DOWN，整屏可拖
                    recordDown(e);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!dragging) tryStartDrag(e);
                    if (dragging) dragMove(e);
                    return true;
                case MotionEvent.ACTION_UP:
                    dragEnd(false);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragEnd(true);
                    return true;
            }
            return true;
        }
    }

    private void buildDisplay() {
        displayPanel = new DisplayLayout();
        displayPanel.setOrientation(LinearLayout.VERTICAL);
        displayPanel.setPadding(dp(10), dp(6), dp(10), dp(8));
        LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(-1, 0, 1f);
        mainCol.addView(displayPanel, dpLp);
        // 宽度变化（旋转/分屏）后按新宽度重新换行，数字组仍完整同行
        displayPanel.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int orr, int ob) {
                if ((r - l) != (orr - ol) && (r - l) > 0 && tapeLayout != null) {
                    handler.post(new Runnable() {
                        public void run() {
                            refreshTape();
                            if (archiveExpanded) refreshArchive();
                            refreshCurrent();
                        }
                    });
                }
            }
        });

        // 顶部栏：昵称标签 + 太极/声音/齿轮
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        nicknamePill = new TextView(this);
        nicknamePill.setTextSize(13);
        nicknamePill.setPadding(dp(10), dp(4), dp(10), dp(4));
        top.addView(nicknamePill);
        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        taijiBtn = circleBtn("☯", 20);
        taijiBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleSci(); }
        });
        top.addView(taijiBtn);
        voiceBtn = circleBtn(voiceOn ? "🔊" : "🔇", 16);
        voiceBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleVoice(); }
        });
        top.addView(voiceBtn);
        Button gear = circleBtn("⚙", 20);
        gear.setTextColor(0xFF222222);
        gear.setBackground(rounded(0xFFF2F2F2, 22));
        gear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openSettings(); }
        });
        top.addView(gear);
        displayPanel.addView(top);

        // 编号跳转行（平时隐藏）
        jumpRow = new LinearLayout(this);
        jumpRow.setOrientation(LinearLayout.HORIZONTAL);
        jumpRow.setGravity(Gravity.CENTER_VERTICAL);
        jumpRow.setVisibility(View.GONE);
        final TextView jumpLabel = new TextView(this);
        jumpLabel.setTextSize(16);
        jumpLabel.setId(1001);
        jumpRow.addView(jumpLabel);
        Button jumpGo = key("跳转", 0xFFFFB300, 0xFF222222, 15);
        jumpGo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doJump(); }
        });
        jumpRow.addView(jumpGo, lp(1f, dp(40)));
        Button jumpClearTape = key("清空显示", 0xFF5A6B5A, 0xFFFFFFFF, 14);
        jumpClearTape.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { clearTape(); exitJump(); }
        });
        jumpRow.addView(jumpClearTape, lp(1f, dp(40)));
        Button jumpCancel = key("取消", 0xFF5A6B5A, 0xFFFFFFFF, 14);
        jumpCancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { exitJump(); }
        });
        jumpRow.addView(jumpCancel, lp(0.7f, dp(40)));
        displayPanel.addView(jumpRow);

        // 历史纸带
        tapeScroll = new ScrollView(this);
        tapeLayout = new LinearLayout(this);
        tapeLayout.setOrientation(LinearLayout.VERTICAL);
        tapeScroll.addView(tapeLayout, new FrameLayout.LayoutParams(-1, -2));
        tapeScroll.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent ev) {
                if (ev.getActionMasked() == MotionEvent.ACTION_DOWN)
                    tapeTouchAt = System.currentTimeMillis();
                return false;
            }
        });
        displayPanel.addView(tapeScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        // 展开的详细存档
        archiveBox = new LinearLayout(this);
        archiveBox.setOrientation(LinearLayout.VERTICAL);
        archiveBox.setVisibility(View.GONE);
        LinearLayout archHead = new LinearLayout(this);
        archHead.setOrientation(LinearLayout.HORIZONTAL);
        archHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView archTitle = new TextView(this);
        archTitle.setId(1002);
        archTitle.setTextSize(15);
        archHead.addView(archTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        Button archClose = key("收起", 0xFF5A6B5A, 0xFFFFFFFF, 14);
        archClose.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { setArchiveExpanded(false); }
        });
        archHead.addView(archClose, lp(0.5f, dp(38)));
        archiveBox.addView(archHead);
        archiveScroll = new ScrollView(this);
        archiveLayout = new LinearLayout(this);
        archiveLayout.setOrientation(LinearLayout.VERTICAL);
        archiveScroll.addView(archiveLayout, new FrameLayout.LayoutParams(-1, -2));
        archiveScroll.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent ev) {
                if (ev.getActionMasked() == MotionEvent.ACTION_DOWN)
                    archiveTouchAt = System.currentTimeMillis();
                return false;
            }
        });
        archiveBox.addView(archiveScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        displayPanel.addView(archiveBox, new LinearLayout.LayoutParams(-1, 0, 1f));

        // 当前计算区（3.5 再向上占一行数字高度：104→140dp，纸带让出、键盘不变；空白在上，算式/结果靠右靠下）
        LinearLayout currentBox = new LinearLayout(this);
        currentBox.setOrientation(LinearLayout.VERTICAL);
        currentBox.setGravity(Gravity.BOTTOM | Gravity.END);
        currentBox.setMinimumHeight(dp(140));
        currentExprView = new TextView(this);
        currentExprView.setTextSize(26);
        currentExprView.setGravity(Gravity.END);
        currentBox.addView(currentExprView, new LinearLayout.LayoutParams(-1, -2));
        currentResultView = new TextView(this);
        currentResultView.setTextSize(30);
        currentResultView.setGravity(Gravity.END);
        currentBox.addView(currentResultView, new LinearLayout.LayoutParams(-1, -2));
        displayPanel.addView(currentBox);

    }

    private Button circleBtn(String text, float sp) {
        Button b = new Button(this);
        b.setText(text); b.setTextSize(sp); b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0); b.setMinWidth(0); b.setMinHeight(0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(40), dp(40));
        p.setMargins(dp(3), dp(2), dp(3), dp(2));
        b.setLayoutParams(p);
        return b;
    }

    private void buildHandle() {
        handleWrap = new FrameLayout(this);
        // 视觉仍是细黄线，但触摸区加高并上下重叠相邻区，手指好拖好点
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(-1, dp(30));
        wrapLp.topMargin = -dp(8); wrapLp.bottomMargin = -dp(8);
        handleWrap.setLayoutParams(wrapLp);
        View line = new View(this);
        line.setBackground(rounded(0xFFFFC400, 4));
        FrameLayout.LayoutParams lpLine = new FrameLayout.LayoutParams(dp(56), dp(7));
        lpLine.gravity = Gravity.CENTER;
        lpLine.leftMargin = dp(40);
        handleWrap.addView(line, lpLine);
        handleWrap.setClickable(true);
        handleWrap.setOnTouchListener(new View.OnTouchListener() {
            private float startRawY, startFracH, lastRawY, velocity;
            private long lastTime;
            private boolean dragged, archiveModeH;
            public boolean onTouch(View v, MotionEvent e) {
                float slop = android.view.ViewConfiguration.get(MainActivity.this)
                        .getScaledTouchSlop();
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startRawY = lastRawY = e.getRawY();
                        lastTime = e.getEventTime(); velocity = 0f;
                        startFracH = expandFrac; dragged = false;
                        archiveModeH = false;
                        cancelExpandAnim();
                        measureKbNormalHeight();
                        if (v.getParent() != null)
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dy = e.getRawY() - startRawY;
                        long dt = e.getEventTime() - lastTime;
                        if (dt > 0) velocity = velocity * 0.6f
                                + ((e.getRawY() - lastRawY) / dt) * 0.4f;
                        lastRawY = e.getRawY(); lastTime = e.getEventTime();
                        if (!dragged && Math.abs(dy) > slop * 2) {
                            dragged = true;
                            archiveModeH = archiveExpanded && expandFrac <= 0f && dy < 0;
                            if (archiveModeH) archiveNormalHeight = archiveBox.getHeight();
                        }
                        if (dragged) {
                            float eff = dy - Math.signum(dy) * slop * 2;
                            if (archiveModeH) {
                                applyArchiveFrac(GestureLogic.archiveFracForDrag(
                                        eff, archiveNormalHeight));
                            } else {
                                applyExpandFrac(GestureLogic.fracForDrag(
                                        startFracH, eff, kbNormalHeight));
                            }
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (!dragged) {
                            // 点按切换：正常<->全屏，平滑动画
                            animateExpandTo(expandFrac >= 1f ? 0f : 1f);
                        } else if (archiveModeH) {
                            animateArchiveTo(GestureLogic.archiveShouldCollapse(
                                    archiveFrac, velocity) ? 1f : 0f);
                        } else {
                            float target = GestureLogic.snapStage(expandFrac, velocity);
                            if (target < startFracH && archiveExpanded)
                                setArchiveExpanded(false);
                            animateExpandTo(target);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (dragged && archiveModeH) animateArchiveTo(0f);
                        else if (dragged) animateExpandTo(
                                GestureLogic.snapStage(expandFrac, 0f));
                        return true;
                }
                return true;
            }
        });
        mainCol.addView(handleWrap);
    }

    private void buildSciPanel() {
        sciPanel = new LinearLayout(this);
        sciPanel.setOrientation(LinearLayout.VERTICAL);
        sciPanel.setPadding(dp(4), dp(4), dp(4), dp(4));
        sciPanel.setVisibility(sciOpen ? View.VISIBLE : View.GONE);
        String[][] rows = {
            {"deg", "sin", "cos", "tan", "xʸ", "π"},
            {"√", "∛", "x²", "x³", "1/x", "±"},
            {"Ans", "00", "1/2", "2倍", "3倍", "rad"}
        };
        int[] colors = {0xFFD8D2C4, 0xFFB9F0D0, 0xFFB9F0D0, 0xFFB9F0D0, 0xFFC9A8F5, 0xFFF5C6D9};
        for (int r = 0; r < rows.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < rows[r].length; c++) {
                final String label = rows[r][c];
                Button b = key(label, colors[c % colors.length], 0xFF222222, 16);
                if (label.equals("deg")) degBtn = b;
                b.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { onSciKey(label); }
                });
                row.addView(b, lp(1f, dp(46)));
            }
            sciPanel.addView(row);
        }
        kbWrap.addView(sciPanel);
    }

    private void buildKeypad() {
        keypadPanel = new LinearLayout(this);
        keypadPanel.setOrientation(LinearLayout.VERTICAL);
        keypadPanel.setPadding(dp(4), dp(4), dp(4), dp(4));
        kbWrap.addView(keypadPanel);

        // 顶行 AC ( ) ⌫ 编号
        LinearLayout util = new LinearLayout(this);
        util.setOrientation(LinearLayout.HORIZONTAL);
        String[] utilLabels = {"AC 清除", "(", ")", "⌫ 退格", "🌞 编号"};
        for (int i = 0; i < utilLabels.length; i++) {
            final String label = utilLabels[i];
            int bg = i == 0 ? 0xFFE8E4DA : i == 3 ? 0xFFF8D7DA : i == 4 ? 0xFFFFF3C4 : 0xFFEDEAE2;
            Button b = key(label, bg, 0xFF333333, i == 1 || i == 2 ? 22 : 15);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { onUtilKey(label); }
            });
            util.addView(b, lp(1f, dp(52)));
        }
        keypadPanel.addView(util);

        int digitBg = 0xFFF7F5EF;
        // 三行数字 + 运算列 + 窄列
        String[][] rightCol = {{"+", "%"}, {"−", "÷"}, {"00", "×"}};
        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 3; c++) {
                Button b = key("", digitBg, 0xFF111111, 30);
                digitBtns[r * 3 + c] = b;
                final Button fb = b;
                b.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { onDigit(fb.getText().toString()); }
                });
                row.addView(b, lp(1f, dp(64)));
            }
            final String opLabel = rightCol[r][0];
            int opBg = r == 0 ? 0xFF4ADE80 : r == 1 ? 0xFFF48FB1 : 0xFFF7F5EF;
            Button op = key(opLabel, opBg, 0xFF111111, r == 2 ? 26 : 32);
            op.setTypeface(Typeface.DEFAULT_BOLD);
            op.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (opLabel.equals("00")) onDigit("00");
                    else onOperator(opLabel.equals("−") ? "-" : "+");
                }
            });
            row.addView(op, lp(1.05f, dp(64)));

            final String narrow = rightCol[r][1];
            int nBg = r == 0 ? 0xFFF8BBD9 : r == 1 ? 0xFF82B4F5 : 0xFFFFB26B;
            Button nb = key(narrow, nBg, 0xFF111111, 26);
            nb.setTypeface(Typeface.DEFAULT_BOLD);
            nb.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (narrow.equals("%")) onPostfix("%");
                    else onOperator(narrow);
                }
            });
            row.addView(nb, lp(0.67f, dp(64)));
            keypadPanel.addView(row);
        }

        // 底行 顺序/历史 0 . ＝(两列)
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout stack = new LinearLayout(this);
        stack.setOrientation(LinearLayout.VERTICAL);
        stack.setPadding(dp(6), dp(2), dp(10), dp(2));
        orderBtn = new TextView(this);
        orderBtn.setText("⇄ 顺序"); orderBtn.setTextSize(13); orderBtn.setGravity(Gravity.CENTER);
        orderBtn.setBackground(rounded(0xFFDFF2D8, 10));
        orderBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                naturalOrder = !naturalOrder;
                saveSetting("natural_order", naturalOrder);
                refreshDigits(); speak(naturalOrder ? "一二三在上" : "七八九在上");
            }
        });
        stack.addView(orderBtn, new LinearLayout.LayoutParams(-1, 0, 5f));
        historyBtn = new TextView(this);
        historyBtn.setTextSize(12); historyBtn.setGravity(Gravity.CENTER);
        historyBtn.setBackground(rounded(0xFFFFF3C4, 10));
        historyBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { setArchiveExpanded(!archiveExpanded); }
        });
        LinearLayout.LayoutParams histLp = new LinearLayout.LayoutParams(-1, 0, 6f);
        histLp.topMargin = dp(3);
        stack.addView(historyBtn, histLp);
        bottom.addView(stack, lp(0.9f, dp(64)));

        Button zero = key("0", digitBg, 0xFF111111, 30);
        zero.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onDigit("0"); }
        });
        bottom.addView(zero, lp(1f, dp(64)));
        Button dot = key(".", digitBg, 0xFF111111, 30);
        dot.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onDot(); }
        });
        bottom.addView(dot, lp(1f, dp(64)));

        Button eq = new Button(this);
        eq.setText("＝"); eq.setTextColor(0xFFFFFFFF); eq.setTextSize(34);
        eq.setTypeface(Typeface.DEFAULT_BOLD); eq.setAllCaps(false);
        GradientDrawable gold = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFFFFC93C, 0xFFFF8A00});
        gold.setCornerRadius(dp(16));
        eq.setBackground(gold);
        eq.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onEquals(); }
        });
        bottom.addView(eq, lp(1.72f, dp(64)));
        keypadPanel.addView(bottom);
        refreshDigits();
    }

    private void refreshDigits() {
        String[] natural = {"1","2","3","4","5","6","7","8","9"};
        String[] ref = {"7","8","9","4","5","6","1","2","3"};
        String[] use = naturalOrder ? natural : ref;
        for (int i = 0; i < 9; i++) if (digitBtns[i] != null) digitBtns[i].setText(use[i]);
    }

    // ---------- 输入逻辑 ----------
    private void onDigit(String d) {
        if (jumpMode) {
            if (jumpNum.length() >= 9) return;
            jumpNum += d;
            refreshJump(); speak(d.equals("00") ? "零零" : Calc.numberToChinese(d));
            return;
        }
        if (justEvaluated) { expr = ""; justEvaluated = false; }
        expr += d;
        speak(d.equals("00") ? "零零" : Calc.numberToChinese(d));
        refreshCurrent();
    }

    private void onDot() {
        if (jumpMode) return;
        if (justEvaluated) { expr = ""; justEvaluated = false; }
        // 当前数字段已有小数点则忽略
        int i = expr.length() - 1;
        while (i >= 0 && (Character.isDigit(expr.charAt(i)) || expr.charAt(i) == '.')) {
            if (expr.charAt(i) == '.') return;
            i--;
        }
        if (expr.isEmpty() || !Character.isDigit(expr.charAt(expr.length() - 1))) expr += "0";
        expr += ".";
        speak("点");
        refreshCurrent();
    }

    private boolean endsWithOperator() {
        if (expr.isEmpty()) return true;
        char c = expr.charAt(expr.length() - 1);
        return c == '+' || c == '-' || c == '×' || c == '÷' || c == '^' || c == '(';
    }

    private void onOperator(String op) {
        if (jumpMode) return;
        justEvaluated = false;
        if (expr.isEmpty()) {
            if (op.equals("-")) expr = "-";
            refreshCurrent(); return;
        }
        char last = expr.charAt(expr.length() - 1);
        if (last == '+' || last == '-' || last == '×' || last == '÷' || last == '^') {
            expr = expr.substring(0, expr.length() - 1) + op;
        } else expr += op;
        speak(op.equals("+") ? "加" : op.equals("-") ? "减" : op.equals("×") ? "乘" : "除以");
        refreshCurrent();
    }

    private void onPostfix(String p) {
        if (jumpMode || expr.isEmpty() || endsWithOperator()) return;
        justEvaluated = false;
        expr += p;
        speak(p.equals("%") ? "百分之" : p.equals("²") ? "的平方" : "的立方");
        refreshCurrent();
    }

    private void onUtilKey(String label) {
        if (label.startsWith("AC")) {
            if (jumpMode) { exitJump(); return; }
            expr = ""; justEvaluated = false;
            speak("清除"); refreshCurrent();
        } else if (label.equals("(")) {
            if (jumpMode) return;
            if (justEvaluated) { expr = ""; justEvaluated = false; }
            expr += "("; speak("左括号"); refreshCurrent();
        } else if (label.equals(")")) {
            if (jumpMode || expr.isEmpty()) return;
            expr += ")"; speak("右括号"); refreshCurrent();
        } else if (label.startsWith("⌫")) {
            if (jumpMode) {
                if (!jumpNum.isEmpty()) jumpNum = jumpNum.substring(0, jumpNum.length() - 1);
                refreshJump(); return;
            }
            if (!expr.isEmpty()) {
                // sin/cos/tan 整体删
                if (expr.endsWith("sin") || expr.endsWith("cos") || expr.endsWith("tan"))
                    expr = expr.substring(0, expr.length() - 3);
                else expr = expr.substring(0, expr.length() - 1);
            }
            justEvaluated = false;
            speak("退格"); refreshCurrent();
        } else if (label.contains("编号")) {
            // 切换：第一次显示编号行进入编号模式，第二次隐藏退出、恢复当前算式
            if (jumpMode) { exitJump(); speak("取消编号"); }
            else enterJump();
        }
    }

    private void onSciKey(String label) {
        if (jumpMode) return;
        if (label.equals("deg") || label.equals("rad")) {
            degMode = label.equals("deg");
            saveSetting("deg_mode", degMode);
            if (degBtn != null) degBtn.setText(degMode ? "deg" : "rad");
            speak(degMode ? "角度" : "弧度");
            refreshCurrent(); return;
        }
        if (label.equals("00")) { onDigit("00"); return; }
        if (label.equals("x²")) { onPostfix("²"); return; }
        if (label.equals("x³")) { onPostfix("³"); return; }
        if (label.equals("xʸ")) { onOperator("^"); speak("次方"); return; }
        if (label.equals("√") || label.equals("∛")) {
            // 先符号后数字；若前面是完整数字也可作后置：√(数字)
            if (!expr.isEmpty() && !endsWithOperator() && !justEvaluated
                    && Character.isDigit(expr.charAt(expr.length() - 1))) {
                // 找到最后一段数字包起来
                int i = expr.length() - 1;
                while (i >= 0 && (Character.isDigit(expr.charAt(i)) || expr.charAt(i) == '.')) i--;
                expr = expr.substring(0, i + 1) + label + "(" + expr.substring(i + 1) + ")";
            } else {
                if (justEvaluated) { expr = ""; justEvaluated = false; }
                expr += label;
            }
            speak(label.equals("√") ? "根号" : "立方根号");
            refreshCurrent(); return;
        }
        if (label.equals("sin") || label.equals("cos") || label.equals("tan")) {
            if (justEvaluated) { expr = ""; justEvaluated = false; }
            expr += label;
            speak(label.equals("sin") ? "正弦" : label.equals("cos") ? "余弦" : "正切");
            refreshCurrent(); return;
        }
        if (label.equals("π")) {
            if (justEvaluated) { expr = ""; justEvaluated = false; }
            expr += "π"; speak("派"); refreshCurrent(); return;
        }
        if (label.equals("Ans")) {
            if (!hasAns) { toast("还没有上次结果"); return; }
            if (justEvaluated) { expr = ""; justEvaluated = false; }
            expr += Calc.formatPlain(ans);
            speak("上次结果"); refreshCurrent(); return;
        }
        if (label.equals("±")) {
            if (expr.isEmpty()) { expr = "-"; }
            else if (expr.startsWith("-(") && expr.endsWith(")")) expr = expr.substring(2, expr.length() - 1);
            else expr = "-(" + expr + ")";
            justEvaluated = false;
            speak("正负"); refreshCurrent(); return;
        }
        if (label.equals("1/x") || label.equals("1/2") || label.equals("2倍") || label.equals("3倍")) {
            if (expr.isEmpty() || endsWithOperator()) return;
            String wrapped = "(" + expr + ")";
            if (label.equals("1/x")) expr = "1÷" + wrapped;
            else if (label.equals("1/2")) expr = wrapped + "÷2";
            else if (label.equals("2倍")) expr = wrapped + "×2";
            else expr = wrapped + "×3";
            justEvaluated = false;
            speak(label.equals("1/x") ? "倒数" : label.equals("1/2") ? "一半" : label);
            refreshCurrent();
        }
    }

    private void onEquals() {
        if (jumpMode) { doJump(); return; }
        if (expr.isEmpty() || endsWithOperator()) return;
        Calc.Result r = Calc.eval(expr, degMode);
        if (!r.ok()) {
            toast(errorText(r.error));
            speak(errorText(r.error));
            return;
        }
        highlightSeq = -1;
        Entry e = new Entry();
        e.seq = nextSeq++;
        e.expr = expr; e.result = r.value; e.time = System.currentTimeMillis();
        e.onTape = true; e.inArchive = archiveLimit > 0;
        entries.add(e);
        trimArchive();
        saveHistory();
        ans = r.value; hasAns = true;
        String spoken = Calc.exprToSpeechZh(expr) + "，等于" + Calc.numberToChinese(Calc.formatPlain(r.value));
        expr = Calc.formatPlain(r.value);
        justEvaluated = true;
        speak(spoken);
        // 新记录产生：纸带平滑滚到底完整显示最新一条（存档展开时滚到顶部最新一条）
        pendingTapeLatest = true; pendingTapeSmooth = true;
        if (archiveExpanded) pendingArchiveLatest = true;
        refreshAll();
    }

    private String errorText(String code) {
        if ("div-zero".equals(code)) return "不能除以零";
        if ("sqrt-neg".equals(code)) return "负数不能开平方根";
        if ("overflow".equals(code)) return "数字太大了";
        if ("verify-mismatch".equals(code)) return "两次计算不一致，已拦截";
        return "算式不完整";
    }

    // ---------- 编号跳转 ----------
    private void enterJump() {
        jumpMode = true; jumpNum = "";
        jumpRow.setVisibility(View.VISIBLE);
        refreshJump();
        speak("输入编号");
    }
    private void exitJump() {
        jumpMode = false; jumpNum = "";
        jumpRow.setVisibility(View.GONE);
        refreshCurrent(); // 恢复当前算式显示（算式本身未被编号模式改动）
    }
    private void refreshJump() {
        TextView label = (TextView) jumpRow.findViewById(1001);
        if (label != null) {
            label.setText(" " + numberEmoji + (jumpNum.isEmpty() ? "输入编号" : jumpNum) + " ");
            label.setTextColor(textMain());
        }
    }
    private void doJump() {
        if (jumpNum.isEmpty()) return;
        long target;
        try { target = Long.parseLong(jumpNum); } catch (Exception e) { return; }
        Entry found = null;
        for (Entry e : entries) if (e.seq == target) { found = e; break; }
        if (found == null) {
            toast("没有" + numberEmoji + target + "这条记录");
            speak("没有这条记录");
            return; // 留在跳转模式改数字
        }
        highlightSeq = target;
        exitJump();
        if (found.inArchive) setArchiveExpanded(true);
        refreshAll();
        speak("已跳到" + numberEmoji + target);
    }

    private void clearTape() {
        for (Entry e : entries) e.onTape = false;
        // 不在存档也不在纸带的清掉
        for (int i = entries.size() - 1; i >= 0; i--)
            if (!entries.get(i).onTape && !entries.get(i).inArchive) entries.remove(i);
        saveHistory();
        refreshAll();
        toast("显示屏已清空，存档保留");
    }

    // ---------- 键盘/存档展开收起 ----------
    private void setKeyboardHidden(boolean hidden) {
        if (!hidden && archiveExpanded) setArchiveExpanded(false);
        measureKbNormalHeight();
        animateExpandTo(hidden ? 1f : 0f);
    }

    private void setArchiveExpanded(boolean expand) {
        archiveExpanded = expand;
        archiveFrac = 0f;
        if (archiveBox != null) {
            archiveBox.setAlpha(1f);
            LinearLayout.LayoutParams lp =
                    (LinearLayout.LayoutParams) archiveBox.getLayoutParams();
            lp.height = 0; lp.weight = 1f;
            archiveBox.setLayoutParams(lp);
        }
        archiveBox.setVisibility(expand ? View.VISIBLE : View.GONE);
        tapeScroll.setVisibility(expand ? View.GONE : View.VISIBLE);
        if (expand) {
            if (highlightSeq == -1) pendingArchiveLatest = true; // 展开存档定位最新一条
            refreshArchive();
        }
    }

    private void toggleSci() {
        if (archiveExpanded) setArchiveExpanded(false);
        if (expandFrac > 0f) animateExpandTo(0f);
        sciOpen = !sciOpen;
        saveSetting("sci_open", sciOpen);
        sciPanel.setVisibility(sciOpen ? View.VISIBLE : View.GONE);
        playTaijiEffect();
        speak(sciOpen ? "科学计算" : "简洁计算");
    }

    private void toggleVoice() {
        voiceOn = !voiceOn;
        saveSetting("voice_on", voiceOn);
        voiceBtn.setText(voiceOn ? "🔊" : "🔇");
        playVoiceEffect();
        if (voiceOn) speak("声音开");
    }

    // ---------- 显示刷新 ----------
    private void refreshAll() {
        refreshPanels();
        refreshTape();
        if (archiveExpanded) refreshArchive();
        refreshCurrent();
        historyBtn.setText("📜 历史" + archiveCount() + "条");
        historyBtn.setTextColor(0xFF5A4A1A);
        orderBtn.setTextColor(0xFF2E5A2E);
        nicknamePill.setText(iconEmoji() + " " + nickname);
        nicknamePill.setTextColor(textMain());
        nicknamePill.setBackground(rounded(lightTheme() ? 0xCCFFFFFF : 0x66000000, 12));
        taijiBtn.setVisibility(showTaiji ? View.VISIBLE : View.GONE);
        taijiBtn.setBackground(rounded(0xFFF2F2F2, 20));
        voiceBtn.setBackground(rounded(voiceOn ? 0xFF10B981 : 0xFF9AA0A6, 20));
        if (degBtn != null) degBtn.setText(degMode ? "deg" : "rad");
    }

    private String iconEmoji() {
        if (iconChoice.equals("sun")) return "🌞";
        if (iconChoice.equals("rice")) return "🌾";
        if (iconChoice.equals("taiji")) return "☯";
        if (iconChoice.equals("abacus")) return "🧮";
        if (iconChoice.equals("fish")) return "🐟";
        return "＝";
    }

    private void refreshPanels() {
        boolean light = lightTheme();
        int displayBg = light ? 0xE6FFF6E0 : 0xB31E3A24;
        int displayEdge = light ? 0xFFE8B04B : 0xFFC98A2B;
        int keypadBg = light ? 0xE6EAF0F7 : 0xB31E2A3A;
        int keypadEdge = light ? 0xFF7FA8C9 : 0xFF4A7FA5;
        displayPanel.setBackground(roundedStroke(displayBg, 18, displayEdge, 2));
        keypadPanel.setBackground(roundedStroke(keypadBg, 18, keypadEdge, 2));
        sciPanel.setBackground(roundedStroke(keypadBg, 14, keypadEdge, 1));
    }

    /** 算式分色：数字组循环底色，运算符固定色。 */
    private CharSequence colorExpr(String s, boolean chipBg) {
        SpannableStringBuilder sb = new SpannableStringBuilder(s);
        int group = 0, i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (Character.isDigit(c) || c == '.') {
                int j = i;
                while (j < n && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) j++;
                int color = GROUP_COLORS[group % GROUP_COLORS.length]; group++;
                if (chipBg) {
                    sb.setSpan(new BackgroundColorSpan(color), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new ForegroundColorSpan(0xFF222222), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else {
                    sb.setSpan(new ForegroundColorSpan(lightTheme() ? darken(color) : color),
                            i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                i = j;
            } else if (Character.isLetter(c)) {
                // 函数名 sin/cos/tan/Ans：浅色底上也要深色高对比，不能白字看不清
                int j = i;
                while (j < n && Character.isLetter(s.charAt(j))) j++;
                if (chipBg) {
                    sb.setSpan(new BackgroundColorSpan(0xFFBFE3DD), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new ForegroundColorSpan(0xFF0B4F45), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else {
                    sb.setSpan(new ForegroundColorSpan(lightTheme() ? 0xFF0B6B5E : 0xFF5EEAD4),
                            i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                sb.setSpan(new StyleSpan(Typeface.BOLD), i, j, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                i = j;
            } else {
                int color = opColor(c);
                if (color != 0) {
                    if (chipBg) sb.setSpan(new BackgroundColorSpan(color), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new ForegroundColorSpan(chipBg ? 0xFF222222 : color),
                            i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new StyleSpan(Typeface.BOLD), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                i++;
            }
        }
        return sb;
    }

    private int darken(int color) {
        return Color.rgb((int) (Color.red(color) * 0.62f),
                (int) (Color.green(color) * 0.62f), (int) (Color.blue(color) * 0.62f));
    }

    private int opColor(char c) {
        switch (c) {
            case '+': return 0xFF2FBF71;
            case '-': return 0xFFE5486C;
            case '×': return 0xFFF08A1D;
            case '÷': return 0xFF3D8BFD;
            case '^': return 0xFF9B6DD6;
            case '√': case '∛': return 0xFF14B8A6;
            case '%': return 0xFFD63384;
            case 'π': return 0xFFE5486C;
            default: return 0;
        }
    }

    private String timeLabel(long time) {
        if (time <= 0) return "";
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(time);
        int h = cal.get(Calendar.HOUR_OF_DAY);
        String period = h >= 5 && h < 11 ? "早" : h >= 11 && h < 17 ? "中" : h >= 17 && h < 23 ? "晚" : "夜";
        String[] week = {"周日","周一","周二","周三","周四","周五","周六"};
        SimpleDateFormat df = new SimpleDateFormat("M月d日", Locale.CHINA);
        SimpleDateFormat tf = new SimpleDateFormat("HH:mm", Locale.CHINA);
        return df.format(new Date(time)) + " " + week[cal.get(Calendar.DAY_OF_WEEK) - 1]
                + " " + period + " " + tf.format(new Date(time));
    }

    /**
     * 按显示屏可用宽度给算式手动换行：数字组完整同行、放不下整组下移、
     * 上一行以运算符结尾。insetDp 为条目自身左右内边距合计。
     */
    private String wrapExprFor(TextView tv, String text, int insetDp) {
        int panelW = (displayPanel != null && displayPanel.getWidth() > 0)
                ? displayPanel.getWidth()
                : getResources().getDisplayMetrics().widthPixels - dp(16); // mainCol 左右各 8
        float avail = panelW - dp(20) - dp(insetDp); // displayPanel 左右各 10
        final Paint paint = tv.getPaint();
        // 粗体运算符/结果略宽，留 2% + 2dp 余量防贴边溢出被系统再拆
        float maxW = avail / 1.02f - dp(2);
        return ExprWrap.wrap(text, maxW, new ExprWrap.Measurer() {
            public float measure(String str) { return paint.measureText(str); }
        });
    }

    private View entryView(final Entry e, boolean detailed) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(2), dp(3), dp(0), dp(3)); // 左距不变，右边向右多约3个数字位（显示屏右内距仍留少量空）
        if (e.seq == highlightSeq) box.setBackground(rounded(0x66FFC400, 8));

        if (detailed || showNumber || showTime) {
            TextView meta = new TextView(this);
            StringBuilder m = new StringBuilder();
            if (detailed || showNumber) m.append(numberEmoji).append(e.seq);
            if (detailed || showTime) {
                if (m.length() > 0) m.append(" · ");
                m.append(timeLabel(e.time));
            }
            meta.setText(m.toString());
            meta.setTextSize(9);
            meta.setTextColor(textDim());
            box.addView(meta);
        }
        TextView line = new TextView(this);
        line.setTextSize(19);
        line.setTextColor(textMain()); // 未着色字符（括号等）浅底深字、深底白字
        // 先按数字组整体换行（等号与结果不拆），再上色
        String wrapped = wrapExprFor(line, ExprWrap.spaced(e.expr + "=" + Calc.format(e.result)), 2);
        SpannableStringBuilder sb = new SpannableStringBuilder(colorExpr(wrapped, true));
        int eqIdx = wrapped.indexOf('=');
        if (eqIdx >= 0) sb.setSpan(new ForegroundColorSpan(0xFF3D8BFD), eqIdx, eqIdx + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int resStart = eqIdx >= 0 ? eqIdx + 1 : sb.length();
        while (resStart < sb.length()
                && (sb.charAt(resStart) == ' ' || sb.charAt(resStart) == ExprWrap.THIN
                        || sb.charAt(resStart) == '\n')) resStart++;
        // 结果不带数字组底色，保持金橙粗字（去掉 colorExpr 给结果上的底色）
        for (BackgroundColorSpan bg : sb.getSpans(resStart, sb.length(), BackgroundColorSpan.class)) {
            if (sb.getSpanStart(bg) >= resStart) sb.removeSpan(bg);
        }
        sb.setSpan(new ForegroundColorSpan(lightTheme() ? 0xFFD97706 : 0xFFFFC93C),
                resStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), resStart, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (e.note != null && !e.note.isEmpty()) {
            int noteStart = sb.length();
            sb.append("    📝").append(e.note);
            sb.setSpan(new ForegroundColorSpan(textDim()), noteStart, sb.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        line.setText(sb);
        box.addView(line);

        View divider = new View(this);
        divider.setBackgroundColor(lightTheme() ? 0x22000000 : 0x33FFFFFF);
        box.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

        final long[] noteFiredAt = {0};
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (System.currentTimeMillis() - noteFiredAt[0] < 600) return; // 长按后不误触发点击
                if (jumpMode) exitJump();
                highlightSeq = -1;
                expr = Calc.formatPlain(e.result);
                ans = e.result; hasAns = true; justEvaluated = false;
                if (archiveExpanded) setArchiveExpanded(false);
                refreshCurrent();
                speak("用这个结果继续");
            }
        });
        // 长按 4 秒加备注（无按钮无提示）；移动超过阈值/滚动/被父级拦截才取消，
        // 手指微抖不取消。return false 让列表滚动与点击照常工作。
        box.setOnTouchListener(new View.OnTouchListener() {
            private Runnable pending;
            private float downX, downY;
            public boolean onTouch(View v, MotionEvent ev) {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = ev.getX(); downY = ev.getY();
                        pending = new Runnable() {
                            public void run() {
                                noteFiredAt[0] = System.currentTimeMillis();
                                openNoteEditor(e);
                            }
                        };
                        handler.postDelayed(pending, 4000);
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(ev.getX() - downX) > dp(14)
                                || Math.abs(ev.getY() - downY) > dp(14)) {
                            if (pending != null) handler.removeCallbacks(pending);
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (pending != null) handler.removeCallbacks(pending);
                        break;
                }
                return false;
            }
        });
        return box;
    }

    /** 纸带滚到底部完整显示最新一条；布局完成后再校正一次防裁半截，用户已手动触摸则不抢。 */
    private void scrollTapeToLatest(final boolean smooth) {
        if (tapeScroll == null || tapeLayout == null) return;
        final long scheduledAt = System.currentTimeMillis();
        tapeScroll.post(new Runnable() {
            public void run() {
                int target = Math.max(0, tapeLayout.getHeight() - tapeScroll.getHeight());
                if (smooth) tapeScroll.smoothScrollTo(0, target);
                else tapeScroll.scrollTo(0, target);
                handler.postDelayed(new Runnable() {
                    public void run() {
                        if (tapeTouchAt > scheduledAt) return; // 用户手动滚动中，不强制抢
                        int t = Math.max(0, tapeLayout.getHeight() - tapeScroll.getHeight());
                        if (tapeScroll.getScrollY() != t) tapeScroll.scrollTo(0, t);
                    }
                }, smooth ? 350 : 80);
            }
        });
    }

    /** 存档最新一条在顶部；展开/新记录时滚到顶部完整显示，用户已手动触摸则不抢。 */
    private void scrollArchiveToLatest() {
        if (archiveScroll == null) return;
        final long scheduledAt = System.currentTimeMillis();
        archiveScroll.post(new Runnable() {
            public void run() {
                archiveScroll.smoothScrollTo(0, 0);
                handler.postDelayed(new Runnable() {
                    public void run() {
                        if (archiveTouchAt > scheduledAt) return;
                        if (archiveScroll.getScrollY() != 0) archiveScroll.scrollTo(0, 0);
                    }
                }, 350);
            }
        });
    }

    private void refreshTape() {
        boolean wasAtBottom = !tapeScroll.canScrollVertically(1);
        tapeLayout.removeAllViews();
        View highlightView = null;
        for (Entry e : entries) if (e.onTape) {
            View v = entryView(e, false);
            tapeLayout.addView(v);
            if (e.seq == highlightSeq) highlightView = v;
        }
        final View hv = highlightView;
        if (hv != null) {
            pendingTapeLatest = false;
            tapeScroll.post(new Runnable() {
                public void run() { tapeScroll.scrollTo(0, hv.getTop()); }
            });
        } else if (pendingTapeLatest) {
            boolean smooth = pendingTapeSmooth;
            pendingTapeLatest = false; pendingTapeSmooth = false;
            scrollTapeToLatest(smooth);
        } else if (wasAtBottom) {
            scrollTapeToLatest(false);
        }
        // 用户手动上滑看旧记录且无新记录时保持位置，不强制抢滚动
    }

    private void refreshArchive() {
        TextView title = (TextView) archiveBox.findViewById(1002);
        if (title != null) {
            title.setText("📜 历史记录存档 " + archiveCount() + " / 最多 " + archiveLimit + " 条");
            title.setTextColor(textMain());
        }
        archiveLayout.removeAllViews();
        View highlightView = null;
        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry e = entries.get(i);
            if (!e.inArchive) continue;
            View v = entryView(e, true);
            archiveLayout.addView(v);
            if (e.seq == highlightSeq) highlightView = v;
        }
        if (highlightView != null) {
            pendingArchiveLatest = false;
            final View hv = highlightView;
            archiveScroll.post(new Runnable() {
                public void run() { archiveScroll.scrollTo(0, hv.getTop()); }
            });
        } else if (pendingArchiveLatest) {
            pendingArchiveLatest = false;
            scrollArchiveToLatest();
        }
    }

    private void refreshCurrent() {
        currentExprView.setText(expr.isEmpty() ? "0" : colorExpr(wrapExprFor(currentExprView, ExprWrap.spaced(expr), 0), true));
        currentExprView.setTextColor(textMain());
        if (expr.isEmpty()) {
            currentResultView.setText("");
            return;
        }
        Calc.Result r = Calc.eval(expr, degMode);
        if (r.ok()) {
            SpannableStringBuilder sb = new SpannableStringBuilder("=" + ExprWrap.THIN + Calc.format(r.value));
            sb.setSpan(new ForegroundColorSpan(0xFF3D8BFD), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(lightTheme() ? 0xFFD97706 : 0xFFFFC93C),
                    2, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            currentResultView.setText(sb);
        } else if (endsWithOperator() || "incomplete".equals(r.error)) {
            currentResultView.setText("");
        } else {
            currentResultView.setText(errorText(r.error));
            currentResultView.setTextColor(0xFFE5486C);
            currentResultView.setTextSize(18);
            return;
        }
        currentResultView.setTextSize(30);
    }

    private void openNoteEditor(final Entry e) {
        final EditText input = new EditText(this);
        input.setText(e.note);
        input.setHint("备注，如：买菜钱");
        new AlertDialog.Builder(this)
                .setTitle(numberEmoji + e.seq + " 备注")
                .setView(input)
                .setPositiveButton("保存", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        e.note = input.getText().toString().trim();
                        saveHistory(); refreshAll();
                    }
                })
                .setNeutralButton("删除备注", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        e.note = ""; saveHistory(); refreshAll();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------- 特效 ----------
    /** 不透明太极盘：实心黑白 + 对比底盘/描边/阴影，任何背景都看得清。 */
    private View taijiDiscView() {
        View v = new View(this) {
            @Override protected void onDraw(Canvas c) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                float r = Math.min(getWidth(), getHeight()) / 2f - dp(6);
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                // 对比底盘（金色圆盘 + 深色描边）
                paint.setColor(0xFFFFC53D);
                c.drawCircle(cx, cy, r + dp(5), paint);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(3));
                paint.setColor(0xFF5D4037);
                c.drawCircle(cx, cy, r + dp(5), paint);
                paint.setStyle(Paint.Style.FILL);
                // 白底圆
                paint.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, r, paint);
                // 黑半边（右半圆 + 上小半圆 - 下小半圆的经典太极）
                paint.setColor(0xFF111111);
                android.graphics.RectF full = new android.graphics.RectF(cx - r, cy - r, cx + r, cy + r);
                c.drawArc(full, -90, 180, true, paint);
                c.drawCircle(cx, cy - r / 2f, r / 2f, paint);
                paint.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy + r / 2f, r / 2f, paint);
                // 鱼眼
                paint.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy - r / 2f, r / 7f, paint);
                paint.setColor(0xFF111111);
                c.drawCircle(cx, cy + r / 2f, r / 7f, paint);
                // 外圈描边
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(2));
                c.drawCircle(cx, cy, r, paint);
            }
        };
        v.setClickable(false); v.setFocusable(false);
        v.setElevation(dp(12));
        return v;
    }

    private void playTaijiEffect() {
        final View tv = taijiDiscView();
        int size = Math.min(getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels / 4);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(size, size);
        p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        p.bottomMargin = dp(8);
        effectLayer.addView(tv, p);
        tv.setAlpha(1f);
        tv.setScaleX(0.3f); tv.setScaleY(0.3f);
        tv.animate().scaleX(1f).scaleY(1f).rotation(360f).setDuration(1600).start();
        handler.postDelayed(new Runnable() {
            public void run() {
                tv.animate().alpha(0f).setDuration(400).withEndAction(new Runnable() {
                    public void run() { effectLayer.removeView(tv); }
                }).start();
            }
        }, 1600);
    }

    /** 声音特效盘：不透明底盘 + 喇叭 + 声波；开启绿色扩散，关闭灰色收回加红斜线。 */
    private View voiceDiscView(final boolean on, final float[] phase) {
        View v = new View(this) {
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight();
                float cx = w / 2f, cy = h * 0.44f;
                float r = Math.min(w, h) / 2f - dp(6);
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                // 不透明底盘 + 描边，任何背景都看得清
                paint.setColor(on ? 0xFF10B981 : 0xFF6B7280);
                c.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(3));
                paint.setColor(0xFF5D4037);
                c.drawCircle(cx, cy, r, paint);
                // 内圈浅色衬底
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, r * 0.78f, paint);

                float p = phase[0]; // 0..1 动画相位
                // 声波弧线：开启时向外扩散并淡出，关闭时向内收回
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                for (int i = 0; i < 3; i++) {
                    float t = (p + i * 0.22f) % 1f;
                    float frac = on ? t : 1f - t;
                    float radius = r * (0.30f + 0.38f * frac);
                    int alpha = Math.round(255f * (on ? (1f - t) : t));
                    paint.setColor(on ? 0xFF059669 : 0xFF9AA0A6);
                    paint.setAlpha(Math.max(0, Math.min(255, alpha)));
                    paint.setStrokeWidth(dp(5));
                    RectF arc = new RectF(cx - radius, cy - radius, cx + radius, cy + radius);
                    c.drawArc(arc, -42, 84, false, paint);
                }
                paint.setAlpha(255);

                // 喇叭（左移，给声波留位置）
                float sx = cx - r * 0.34f, sy = cy;
                float sw = r * 0.20f, sh = r * 0.20f;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(on ? 0xFF065F46 : 0xFF4B5563);
                c.drawRect(sx - sw, sy - sh * 0.55f, sx, sy + sh * 0.55f, paint);
                Path cone = new Path();
                cone.moveTo(sx, sy - sh * 0.55f);
                cone.lineTo(sx + r * 0.30f, sy - r * 0.34f);
                cone.lineTo(sx + r * 0.30f, sy + r * 0.34f);
                cone.lineTo(sx, sy + sh * 0.55f);
                cone.close();
                c.drawPath(cone, paint);

                if (!on) {
                    // 红色斜线
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setStrokeWidth(dp(9));
                    paint.setColor(0xFFDC2626);
                    c.drawLine(cx - r * 0.52f, cy + r * 0.52f, cx + r * 0.52f, cy - r * 0.52f, paint);
                }

                // 状态文字
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(on ? 0xFF065F46 : 0xFF374151);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                paint.setTextSize(r * 0.24f);
                c.drawText(on ? "声音开" : "声音关", cx, cy + r * 0.66f, paint);
            }
        };
        v.setClickable(false); v.setFocusable(false);
        v.setElevation(dp(12));
        return v;
    }

    private void playVoiceEffect() {
        // 连点不叠加：先清掉上一个特效与定时
        if (voiceEffectAnimator != null) voiceEffectAnimator.cancel();
        if (voiceEffectEnd != null) handler.removeCallbacks(voiceEffectEnd);
        if (voiceEffectView != null) effectLayer.removeView(voiceEffectView);

        final float[] phase = {0f};
        final View tv = voiceDiscView(voiceOn, phase);
        voiceEffectView = tv;
        int size = Math.min(getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels / 4);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(size, size);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.topMargin = dp(8);
        effectLayer.addView(tv, p);
        tv.setAlpha(1f);
        tv.setScaleX(0.3f); tv.setScaleY(0.3f);
        tv.animate().scaleX(1f).scaleY(1f).setDuration(450)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.2f)).start();

        // 声波相位循环（约 2 秒内扩散/收回数圈）
        voiceEffectAnimator = ValueAnimator.ofFloat(0f, 1f);
        voiceEffectAnimator.setDuration(800);
        voiceEffectAnimator.setRepeatCount(ValueAnimator.INFINITE);
        voiceEffectAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                phase[0] = (Float) a.getAnimatedValue();
                tv.invalidate();
            }
        });
        voiceEffectAnimator.start();

        voiceEffectEnd = new Runnable() {
            public void run() {
                tv.animate().scaleX(0.3f).scaleY(0.3f).alpha(0f).setDuration(400)
                        .withEndAction(new Runnable() {
                            public void run() {
                                if (voiceEffectAnimator != null) voiceEffectAnimator.cancel();
                                effectLayer.removeView(tv);
                                if (voiceEffectView == tv) voiceEffectView = null;
                            }
                        }).start();
            }
        };
        handler.postDelayed(voiceEffectEnd, 1600);
    }

    // ---------- 语音（三星专项优化） ----------
    private static final String TTS_SAMSUNG = "com.samsung.SMT";
    private static final String TTS_GOOGLE = "com.google.android.tts";

    private boolean packageInstalled(String pkg) {
        try { getPackageManager().getPackageInfo(pkg, 0); return true; }
        catch (Exception e) { return false; }
    }
    private String ttsEngineLabel(String pkg) {
        if (TTS_SAMSUNG.equals(pkg)) return "三星语音引擎";
        if (TTS_GOOGLE.equals(pkg)) return "Google 语音引擎";
        if (pkg == null || pkg.isEmpty()) return "系统默认引擎";
        return pkg;
    }
    private void updateTtsDiag(String text) {
        ttsDiagText = text;
        if (ttsDiagView != null) ttsDiagView.setText(text);
    }

    /** 引擎顺序：三星机优先三星 TTS，其次 Google TTS，最后系统默认；
     *  当前引擎中文语音缺失时自动换下一个，避免英文语音念中文又小又杂。 */
    private void initTts() {
        ttsCandidates = Calc.ttsEngineOrder(Build.MANUFACTURER,
                packageInstalled(TTS_SAMSUNG), packageInstalled(TTS_GOOGLE));
        ttsCandidateIndex = 0;
        initTtsCandidate();
    }
    private void initTtsCandidate() {
        final String pkg = ttsCandidates.get(ttsCandidateIndex);
        ttsEnginePkg = pkg;
        ttsReady = false;
        updateTtsDiag("语音引擎：正在检测 " + ttsEngineLabel(pkg) + "…");
        TextToSpeech.OnInitListener listener = new TextToSpeech.OnInitListener() {
            public void onInit(int status) {
                if (status != TextToSpeech.SUCCESS) {
                    if (ttsCandidateIndex + 1 < ttsCandidates.size()) {
                        try { if (tts != null) tts.shutdown(); } catch (Exception ignored) { }
                        ttsCandidateIndex++;
                        initTtsCandidate();
                    } else {
                        ttsReady = false;
                        updateTtsDiag("语音引擎：" + ttsEngineLabel(pkg)
                                + " 初始化失败\n中文语音：不可用（点此打开文字转语音设置）");
                    }
                    return;
                }
                ttsReady = true;
                // 媒体/扬声器外放通道：响度跟随手机媒体音量，系统音量键调大立即有效
                tts.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
                tts.setSpeechRate(0.95f); // 略放慢，数字听得清、不糊
                tts.setPitch(1.0f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    public void onStart(String id) { }
                    public void onDone(String id) { abandonAudioFocus(); clearSpeakerRoute(); }
                    public void onError(String id) { abandonAudioFocus(); clearSpeakerRoute(); }
                });
                int langResult = applyTtsLanguage();
                boolean langMissing = langResult == TextToSpeech.LANG_MISSING_DATA
                        || langResult == TextToSpeech.LANG_NOT_SUPPORTED;
                if (langMissing && ttsCandidateIndex + 1 < ttsCandidates.size()) {
                    // 本引擎没有当前语言语音包，换下一个引擎再试
                    try { tts.shutdown(); } catch (Exception ignored) { }
                    ttsReady = false;
                    ttsCandidateIndex++;
                    initTtsCandidate();
                    return;
                }
                String langName = language.equals("en") ? "英文语音"
                        : language.equals("tw") ? "繁体中文语音" : "中文语音";
                updateTtsDiag("语音引擎：" + ttsEngineLabel(pkg)
                        + (pkg.isEmpty() ? "" : "（" + pkg + "）")
                        + "\n" + langName + "：" + (langMissing
                                ? "缺失，请点下面安装语音包" : "可用")
                        + " · 媒体音量 " + mediaVolumeText());
            }
        };
        tts = pkg.isEmpty() ? new TextToSpeech(this, listener)
                : new TextToSpeech(this, listener, pkg);
    }
    private String mediaVolumeText() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return "未知";
            return am.getStreamVolume(AudioManager.STREAM_MUSIC) + "/"
                    + am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        } catch (Exception e) { return "未知"; }
    }
    /** 设置当前语言并返回结果码；逐级回退避免三星语音包命名差异。 */
    private int applyTtsLanguage() {
        if (tts == null || !ttsReady) return TextToSpeech.LANG_NOT_SUPPORTED;
        Locale loc = language.equals("en") ? Locale.US
                : language.equals("tw") ? Locale.TAIWAN : Locale.CHINA;
        int r = tts.setLanguage(loc);
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            Locale[] fallbacks = language.equals("en")
                    ? new Locale[]{Locale.ENGLISH}
                    : language.equals("tw")
                            ? new Locale[]{new Locale("zh", "TW"), Locale.CHINA,
                                    Locale.SIMPLIFIED_CHINESE, new Locale("zh")}
                            : new Locale[]{Locale.SIMPLIFIED_CHINESE, new Locale("zh", "CN"),
                                    new Locale("zh"), Locale.getDefault()};
            for (Locale f : fallbacks) {
                int rr = tts.setLanguage(f);
                if (rr != TextToSpeech.LANG_MISSING_DATA
                        && rr != TextToSpeech.LANG_NOT_SUPPORTED) return rr;
            }
        }
        return r;
    }
    private void requestAudioFocus() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (audioFocusRequest == null) {
                audioFocusRequest = new AudioFocusRequest.Builder(
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build())
                        .setWillPauseWhenDucked(true)
                        .build();
            }
            am.requestAudioFocus(audioFocusRequest);
        } catch (Exception ignored) { }
    }
    private void abandonAudioFocus() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null && audioFocusRequest != null) am.abandonAudioFocusRequest(audioFocusRequest);
        } catch (Exception ignored) { }
    }
    /** 外放路由：Android 12+ 选内置扬声器为通信设备，旧版/失败回退免提开关；
     *  始终 MODE_NORMAL，避免三星通话模式下声音发闷发杂。 */
    private void routeToSpeaker() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            try { am.setMode(AudioManager.MODE_NORMAL); } catch (Exception ignored) { }
            boolean routed = false;
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    for (AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
                        if (d.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                            routed = am.setCommunicationDevice(d);
                            break;
                        }
                    }
                } catch (Exception ignored) { }
            }
            if (!routed) {
                try { am.setSpeakerphoneOn(true); } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
    }
    private void clearSpeakerRoute() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= 31) {
                try { am.clearCommunicationDevice(); } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
    }
    private void speak(String text) {
        if (!voiceOn || tts == null || !ttsReady || text == null || text.isEmpty()) return;
        if (voiceVolume == 0) return; // 滑杆 0% 静音
        // 仅本会话首次播报时把媒体流对齐到用户滑杆选择；之后不再同步，
        // 用户用系统音量键调大/调小立即生效，不会被下一次播报压回去。
        if (voiceVolumeUserSet && !streamVolumeAppliedOnce) {
            applyVoiceVolumeToSystem();
            streamVolumeAppliedOnce = true;
        }
        routeToSpeaker();
        requestAudioFocus();
        Bundle params = new Bundle();
        // 参数音量固定留余量（见 Calc.voiceVolumeFloat），响度由媒体流单一控制，防双重衰减/削波。
        // 注：未启用 LoudnessEnhancer 全局增益——它作用于全局输出、易破音且影响其他应用，
        // 三星上清晰优先，靠媒体流满档+扬声器路由达到免提响度。
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, Calc.voiceVolumeFloat(voiceVolume));
        // 整句一次播报 + QUEUE_FLUSH 防逐字队列重叠拼接杂音
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "calc");
    }

    /** 把媒体流音量同步到滑杆百分比并切扬声器外放（MODIFY_AUDIO_SETTINGS 授权）；
     *  拉满=媒体流最大档=免提外放最大响度。仅滑杆/试听/首次播报时调用。 */
    private void applyVoiceVolumeToSystem() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            routeToSpeaker();
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int idx = Calc.streamVolumeIndex(voiceVolume, max);
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) != idx) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0);
            }
        } catch (Exception ignored) { }
    }

    private void previewVoiceVolume() {
        if (!voiceOn) { toast("语音报数已关闭，请先打开再试听"); return; }
        if (tts == null || !ttsReady) { toast("语音还没准备好，请稍等再试"); return; }
        String sample = language.equals("en") ? "Voice volume test. One plus one equals two."
                : language.equals("tw") ? "語音音量試聽，一加一等於二"
                : "语音音量试听，一加一等于二";
        speak(sample);
    }

    /** 跳转本应用系统设置页（声音调节授权），失败回退系统声音设置。 */
    private void openSoundSettings() {
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS));
            } catch (Exception ignored) {
                toast("请到手机设置 → 应用 → 计算器 中允许声音调节");
            }
        }
    }

    /** 跳转系统文字转语音设置，安装/切换中文语音包（三星/Google 引擎）。 */
    private void openTtsSettings() {
        try {
            startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
        } catch (Exception e) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                toast("请在设置里搜索“文字转语音”，安装中文语音包");
            } catch (Exception ignored) {
                toast("请到手机设置搜索“文字转语音”，安装中文语音包");
            }
        }
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

    // ---------- 背景 ----------
    private void applyBackground() {
        bgImage.setImageDrawable(null);
        root.setBackgroundColor(0xFF2E4A2E);
        if (bgType.equals("rice")) {
            bgImage.setImageResource(R.drawable.bg_rice);
        } else if (bgType.equals("gradient")) {
            int[] cols = bgValue.equals("orange") ? new int[]{0xFFFFB26B, 0xFFFF7B54}
                    : bgValue.equals("night") ? new int[]{0xFF1B2A4A, 0xFF3D5A99}
                    : new int[]{0xFFA8E063, 0xFF3E9B4F};
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, cols);
            bgImage.setImageDrawable(g);
        } else if (bgType.equals("solid") || bgType.equals("customColor")) {
            root.setBackgroundColor(parseColor(bgValue, 0xFFFFFFFF));
        } else if (bgType.equals("warm")) {
            root.setBackgroundColor(0xFFFBF3DC);
        } else if (bgType.equals("upload") || bgType.equals("customImage")) {
            Bitmap bmp = loadSavedImage("bg_custom.jpg");
            if (bmp != null) bgImage.setImageBitmap(bmp);
            else bgImage.setImageResource(R.drawable.bg_rice);
        }
        int alpha = (int) (Math.abs(bgBrightness - 50) / 50f * 140);
        bgShade.setBackgroundColor(bgBrightness >= 50
                ? Color.argb(alpha, 255, 255, 255) : Color.argb(alpha, 0, 0, 0));
        refreshPanels();
    }

    private Bitmap loadSavedImage(String name) {
        File f = new File(getFilesDir(), name);
        if (!f.exists()) return null;
        return BitmapFactory.decodeFile(f.getAbsolutePath());
    }

    private void pickImage(int request) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(intent, request); }
        catch (Exception e) { toast("无法打开图片选择"); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        String name = request == REQ_ICON_IMAGE ? "icon_custom.jpg" : "bg_custom.jpg";
        if (savePickedImage(data.getData(), name)) {
            if (request == REQ_ICON_IMAGE) {
                iconChoice = "upload"; saveSetting("icon_choice", iconChoice);
            } else {
                bgType = request == REQ_CUSTOM_IMAGE ? "customImage" : "upload";
                saveSetting("bg_type", bgType);
                applyBackground();
            }
            refreshAll();
            toast("已保存");
        } else toast("图片读取失败");
    }

    private boolean savePickedImage(Uri uri, String name) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            Bitmap bmp = BitmapFactory.decodeStream(in);
            if (in != null) in.close();
            if (bmp == null) return false;
            int max = 1080;
            if (bmp.getWidth() > max || bmp.getHeight() > max) {
                float scale = Math.min((float) max / bmp.getWidth(), (float) max / bmp.getHeight());
                bmp = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, (int) (bmp.getWidth() * scale)),
                        Math.max(1, (int) (bmp.getHeight() * scale)), true);
            }
            FileOutputStream out = new FileOutputStream(new File(getFilesDir(), name));
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, out);
            out.close();
            return true;
        } catch (Exception e) { return false; }
    }

    // ---------- 设置 ----------
    private TextView sectionTitle(String s) {
        TextView tv = new TextView(this);
        tv.setText(s); tv.setTextSize(16); tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(0xFF222222);
        tv.setPadding(0, dp(14), 0, dp(4));
        return tv;
    }

    private Button choiceBtn(String text, boolean selected) {
        Button b = key(text, selected ? 0xFFFFE082 : 0xFFFFFFFF, 0xFF222222, 14);
        if (selected) b.setBackground(roundedStroke(0xFFFFE082, 12, 0xFF2E9B4F, 2));
        return b;
    }

    private void openSettings() {
        settingsScrollY = 0; settingsScrollView = null;
        buildSettings();
        settingsPanel.setVisibility(View.VISIBLE);
    }
    private void closeSettings() {
        settingsPanel.setVisibility(View.GONE);
        refreshAll();
    }

    private void buildSettings() {
        if (settingsScrollView != null) settingsScrollY = settingsScrollView.getScrollY();
        settingsPanel.removeAllViews();
        settingsPanel.setBackgroundColor(0xFFFBF7EC);
        // 顶部返回
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(10), dp(10), dp(10), dp(6));
        Button back = key("‹ 返回", 0xFFFF8A00, 0xFFFFFFFF, 16);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { closeSettings(); }
        });
        head.addView(back, lp(0.8f, dp(44)));
        TextView title = new TextView(this);
        title.setText("⚙ 设置 · 选择即自动保存");
        title.setTextSize(17); title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF222222);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 2f));
        settingsPanel.addView(head);

        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(2), dp(14), dp(24));
        scroll.setFillViewport(true);
        scroll.addView(col, new FrameLayout.LayoutParams(-1, -2));
        settingsPanel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        settingsScrollView = scroll;
        final int restoreY = settingsScrollY;
        if (restoreY > 0) scroll.post(new Runnable() {
            public void run() { scroll.scrollTo(0, restoreY); }
        });

        // 应用昵称与图标
        col.addView(sectionTitle("应用昵称和图标"));
        final EditText nickInput = new EditText(this);
        nickInput.setText(nickname);
        nickInput.setHint("昵称，如：丰收计算器");
        nickInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                String v = s.toString().trim();
                nickname = v.isEmpty() ? "计算器" : v;
                saveSetting("nickname", nickname);
            }
        });
        col.addView(nickInput);
        String[][] icons = {{"sun","🌞 太阳"},{"rice","🌾 稻穗"},{"taiji","☯ 太极"},
                {"abacus","🧮 算盘"},{"gold","＝ 金秋"},{"fish","🐟 小鱼"}};
        LinearLayout iconRow1 = new LinearLayout(this); iconRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout iconRow2 = new LinearLayout(this); iconRow2.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < icons.length; i++) {
            final String code = icons[i][0];
            Button b = choiceBtn(icons[i][1], iconChoice.equals(code));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    iconChoice = code; saveSetting("icon_choice", code); buildSettings();
                }
            });
            (i < 3 ? iconRow1 : iconRow2).addView(b, lp(1f, dp(42)));
        }
        col.addView(iconRow1); col.addView(iconRow2);
        Button iconUpload = choiceBtn("📷 上传我的图片做图标", iconChoice.equals("upload"));
        iconUpload.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickImage(REQ_ICON_IMAGE); }
        });
        col.addView(iconUpload, fullLp(dp(48)));
        TextView deskHint = new TextView(this);
        deskHint.setText("桌面图标：选好预设图标后点下面按钮，桌面图标会换成所选样式（名称固定“计算器”）；"
                + "自定义昵称或上传图标，点第二个按钮把昵称+图标放到桌面。");
        deskHint.setTextColor(0xFF555555); deskHint.setTextSize(13);
        deskHint.setPadding(0, dp(6), 0, dp(2));
        col.addView(deskHint, new LinearLayout.LayoutParams(-1, -2));
        Button applyDesk = key("应用到桌面图标", 0xFF2E9B4F, 0xFFFFFFFF, 15);
        applyDesk.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { applyDesktopIcon(); }
        });
        col.addView(applyDesk, fullLp(dp(50)));
        Button pinDesk = key("把昵称和图标放到桌面", 0xFFFF8A00, 0xFFFFFFFF, 15);
        pinDesk.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pinDesktopShortcut(); }
        });
        col.addView(pinDesk, fullLp(dp(50)));

        // 语言
        col.addView(sectionTitle("语言 Language"));
        LinearLayout langRow = new LinearLayout(this); langRow.setOrientation(LinearLayout.HORIZONTAL);
        String[][] langs = {{"zh","简体中文"},{"tw","繁體中文（台灣）"},{"en","English"}};
        for (String[] l : langs) {
            final String code = l[0];
            Button b = choiceBtn(l[1], language.equals(code));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    language = code; saveSetting("language", code);
                    applyTtsLanguage(); buildSettings();
                }
            });
            langRow.addView(b, lp(1f, dp(44)));
        }
        col.addView(langRow);

        // 数字顺序
        col.addView(sectionTitle("数字顺序"));
        LinearLayout orderRow = new LinearLayout(this); orderRow.setOrientation(LinearLayout.HORIZONTAL);
        Button o1 = choiceBtn("⇄ 1 2 3 在上", naturalOrder);
        o1.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                naturalOrder = true; saveSetting("natural_order", true);
                refreshDigits(); buildSettings();
            }
        });
        Button o2 = choiceBtn("⇄ 7 8 9 在上", !naturalOrder);
        o2.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                naturalOrder = false; saveSetting("natural_order", false);
                refreshDigits(); buildSettings();
            }
        });
        orderRow.addView(o1, lp(1f, dp(44))); orderRow.addView(o2, lp(1f, dp(44)));
        col.addView(orderRow);

        // 存档条数
        col.addView(sectionTitle("存档保存条数（0～100）"));
        final TextView limitLabel = new TextView(this);
        limitLabel.setText("最多保存 " + archiveLimit + " 条，设为 0 不保存存档");
        limitLabel.setTextColor(0xFF555555);
        col.addView(limitLabel);
        SeekBar limitBar = new SeekBar(this);
        limitBar.setMax(100); limitBar.setProgress(archiveLimit);
        limitBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                archiveLimit = p;
                limitLabel.setText("最多保存 " + p + " 条，设为 0 不保存存档");
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {
                final int newLimit = archiveLimit;
                if (newLimit < archiveCount()) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("确认调小存档条数")
                            .setMessage("存档将只保留最近 " + newLimit + " 条，更旧的 "
                                    + (archiveCount() - newLimit) + " 条会被去掉，确定吗？")
                            .setPositiveButton("确定", new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    archiveLimit = newLimit;
                                    saveSetting("archive_limit", archiveLimit);
                                    trimArchive(); saveHistory(); refreshAll();
                                }
                            })
                            .setNegativeButton("取消", new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    archiveLimit = prefs.getInt("archive_limit", 100);
                                    buildSettings();
                                }
                            })
                            .show();
                } else {
                    saveSetting("archive_limit", archiveLimit);
                    trimArchive(); saveHistory(); refreshAll();
                }
            }
        });
        col.addView(limitBar);

        // 背景
        col.addView(sectionTitle("更换背景"));
        LinearLayout bgRow1 = new LinearLayout(this); bgRow1.setOrientation(LinearLayout.HORIZONTAL);
        addBgChoice(bgRow1, "🌾 稻穗默认", "rice", "");
        addBgChoice(bgRow1, "清新绿", "gradient", "green");
        addBgChoice(bgRow1, "暖橙", "gradient", "orange");
        addBgChoice(bgRow1, "深蓝夜", "gradient", "night");
        col.addView(bgRow1);
        col.addView(sectionTitle("纯色"));
        String[][] solids = {{"纯黄","#FFD94D"},{"纯蓝","#5B8DEF"},{"纯绿","#4CAF50"},{"纯红","#E57373"},
                {"纯粉","#F5A8C9"},{"纯紫","#9B7ED9"},{"纯白","#FFFFFF"},{"纯黑","#111111"}};
        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 4; c++) {
                String[] s = solids[r * 4 + c];
                addBgChoice(row, s[0], "solid", s[1]);
            }
            col.addView(row);
        }
        LinearLayout customRow = new LinearLayout(this); customRow.setOrientation(LinearLayout.HORIZONTAL);
        Button custom = choiceBtn("🎨 自定义", bgType.equals("customColor") || bgType.equals("customImage"));
        custom.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openCustomChooser(); }
        });
        customRow.addView(custom, lp(1f, dp(44)));
        addBgChoice(customRow, "舒适暖色", "warm", "");
        Button upload = choiceBtn("📷 上传图片背景", bgType.equals("upload"));
        upload.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickImage(REQ_BG_IMAGE); }
        });
        customRow.addView(upload, lp(1.2f, dp(44)));
        col.addView(customRow);

        final TextView brightLabel = new TextView(this);
        brightLabel.setText("背景明暗 " + bgBrightness);
        brightLabel.setTextColor(0xFF555555);
        col.addView(brightLabel);
        SeekBar brightBar = new SeekBar(this);
        brightBar.setMax(100); brightBar.setProgress(bgBrightness);
        brightBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                bgBrightness = p;
                brightLabel.setText("背景明暗 " + p);
                applyBackground();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { saveSetting("bg_brightness", bgBrightness); }
        });
        col.addView(brightBar);

        // 编号表情
        col.addView(sectionTitle("编号表情"));
        LinearLayout emojiRow = new LinearLayout(this); emojiRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] emojis = {"🌞", "🐟", "🌾", "⭐", "🍎", "#"};
        for (final String em : emojis) {
            Button b = choiceBtn(em, numberEmoji.equals(em));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    numberEmoji = em; saveSetting("number_emoji", em); buildSettings();
                }
            });
            emojiRow.addView(b, lp(1f, dp(42)));
        }
        col.addView(emojiRow);

        // 开关
        col.addView(sectionTitle("显示与功能"));
        col.addView(toggleRow("显示屏显示编号", showNumber, new Runnable() {
            public void run() { showNumber = !showNumber; saveSetting("show_number", showNumber); }
        }));
        col.addView(toggleRow("显示屏显示时间注释", showTime, new Runnable() {
            public void run() { showTime = !showTime; saveSetting("show_time", showTime); }
        }));
        col.addView(toggleRow("顶部显示太极图标 ☯", showTaiji, new Runnable() {
            public void run() { showTaiji = !showTaiji; saveSetting("show_taiji", showTaiji); }
        }));
        col.addView(toggleRow("科学计算器", sciOpen, new Runnable() {
            public void run() {
                sciOpen = !sciOpen; saveSetting("sci_open", sciOpen);
                sciPanel.setVisibility(sciOpen ? View.VISIBLE : View.GONE);
                if (expandFrac > 0f) animateExpandTo(0f);
            }
        }));
        col.addView(toggleRow("语音报数", voiceOn, new Runnable() {
            public void run() {
                voiceOn = !voiceOn; saveSetting("voice_on", voiceOn);
                voiceBtn.setText(voiceOn ? "🔊" : "🔇");
            }
        }));

        // 语音音量进度条：0-100%，拉满为免提外放程度
        final TextView volLabel = new TextView(this);
        volLabel.setText("🔊 语音音量 " + voiceVolume + "%（拉满为免提外放）");
        volLabel.setTextColor(0xFF222222); volLabel.setTextSize(15);
        volLabel.setPadding(0, dp(8), 0, 0);
        col.addView(volLabel);
        LinearLayout volRow = new LinearLayout(this);
        volRow.setOrientation(LinearLayout.HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        SeekBar volBar = new SeekBar(this);
        volBar.setMax(100); volBar.setProgress(voiceVolume);
        volBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                voiceVolume = p;
                volLabel.setText("🔊 语音音量 " + p + "%（拉满为免提外放）");
                saveSetting("voice_volume", voiceVolume);
                // 拖动实时试听（防抖 450ms）：先把媒体流对齐滑杆，试听与实际报数音量一致
                if (volPreviewDebounce != null) handler.removeCallbacks(volPreviewDebounce);
                volPreviewDebounce = new Runnable() {
                    public void run() {
                        voiceVolumeUserSet = true; streamVolumeAppliedOnce = true;
                        saveSetting("voice_volume_user_set", true);
                        applyVoiceVolumeToSystem();
                        if (voiceOn) previewVoiceVolume();
                    }
                };
                handler.postDelayed(volPreviewDebounce, 450);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {
                voiceVolumeUserSet = true; streamVolumeAppliedOnce = true;
                saveSetting("voice_volume", voiceVolume);
                saveSetting("voice_volume_user_set", true);
                applyVoiceVolumeToSystem();
            }
        });
        volRow.addView(volBar, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(volRow);
        Button volPreview = choiceBtn("试听报数", false);
        volPreview.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                voiceVolumeUserSet = true; streamVolumeAppliedOnce = true;
                saveSetting("voice_volume_user_set", true);
                applyVoiceVolumeToSystem();
                previewVoiceVolume();
            }
        });
        col.addView(volPreview, fullLp(dp(52)));
        TextView volHint = new TextView(this);
        volHint.setText(voiceOn ? "拖动自动保存并实时试听，拉满为免提外放；之后也可用手机音量键调节。"
                : "语音报数已关闭，音量可先调好，打开语音后生效。");
        volHint.setTextColor(0xFF555555); volHint.setTextSize(13);
        col.addView(volHint);
        // 声音调节授权：整行按钮跳转本应用系统设置，引导三星等手机允许声音调节
        Button soundAuth = choiceBtn("声音调节授权 / 系统声音设置 ›", false);
        soundAuth.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openSoundSettings(); }
        });
        col.addView(soundAuth, fullLp(dp(52)));
        TextView soundAuthHint = new TextView(this);
        soundAuthHint.setText("三星等手机若报数仍很小：点上面进入系统设置，允许本应用调节声音；"
                + "再到手机设置 → 声音与振动 → 音量，把“媒体”调大，并关闭音量限制"
                + "（媒体音量限制/单独应用声音若限制了本应用，也请放开）。"
                + "滑杆拉满为免提外放最大响度。");
        soundAuthHint.setTextColor(0xFF555555); soundAuthHint.setTextSize(13);
        col.addView(soundAuthHint);
        // 语音引擎诊断行：整行可点，显示当前引擎/中文语音状态，方便截图反馈
        ttsDiagView = new TextView(this);
        ttsDiagView.setText(ttsDiagText);
        ttsDiagView.setTextColor(0xFF333333); ttsDiagView.setTextSize(13);
        ttsDiagView.setBackground(rounded(0xFFFFF6DB, 12));
        ttsDiagView.setPadding(dp(12), dp(10), dp(12), dp(10));
        ttsDiagView.setClickable(true);
        ttsDiagView.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openTtsSettings(); }
        });
        col.addView(ttsDiagView, new LinearLayout.LayoutParams(-1, -2));
        Button ttsSettings = choiceBtn("文字转语音设置 / 安装中文语音包 ›", false);
        ttsSettings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openTtsSettings(); }
        });
        col.addView(ttsSettings, fullLp(dp(52)));
        TextView ttsHint = new TextView(this);
        ttsHint.setText("三星手机优先用三星语音引擎，没有中文语音时自动换 Google/系统引擎；"
                + "若上面显示中文语音缺失，点按钮到文字转语音设置里下载中文语音包。");
        ttsHint.setTextColor(0xFF555555); ttsHint.setTextSize(13);
        col.addView(ttsHint);

        // 关于与协议：列表式（白底圆角卡片、整行可点、右侧›），每项点开独立全屏文档页
        col.addView(sectionTitle("关于与协议"));
        TextView aboutHead = new TextView(this);
        aboutHead.setText((nickname == null || nickname.trim().isEmpty() ? "计算器" : nickname.trim())
                + "\nVer " + PrivacyActivity.VERSION + " · 离线运行，无广告");
        aboutHead.setTextColor(0xFF222222);
        aboutHead.setTextSize(16);
        aboutHead.setTypeface(Typeface.DEFAULT_BOLD);
        aboutHead.setGravity(Gravity.CENTER);
        aboutHead.setPadding(0, dp(8), 0, dp(10));
        col.addView(aboutHead, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout aboutCard = new LinearLayout(this);
        aboutCard.setOrientation(LinearLayout.VERTICAL);
        aboutCard.setBackground(roundedStroke(Color.WHITE, 16, 0xFFE3D9BE, 1));
        aboutCard.setPadding(dp(6), dp(4), dp(6), dp(4));
        String[][] docs = {
                {"检查更新", "update"},
                {"用户协议", "agreement"},
                {"相关许可证", "license"},
                {"隐私政策及简明版", "privacy"},
                {"应用权限申请与使用", "permissions"},
                {"个人信息收集设置", "personal"},
                {"开源组件声明", "opensource"},
                {"免责声明", "disclaimer"},
        };
        for (int i = 0; i < docs.length; i++) {
            aboutCard.addView(aboutRow(docs[i][0], docs[i][1]),
                    new LinearLayout.LayoutParams(-1, dp(56)));
            if (i < docs.length - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(0xFFF0E8D2);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
                dlp.setMargins(dp(12), 0, dp(12), 0);
                aboutCard.addView(divider, dlp);
            }
        }
        col.addView(aboutCard, new LinearLayout.LayoutParams(-1, -2));
    }

    private View toggleRow(String label, boolean on, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(this);
        tv.setText(label); tv.setTextSize(15); tv.setTextColor(0xFF222222);
        row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
        final Button b = choiceBtn(on ? "开 ✓" : "关", on);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); buildSettings(); }
        });
        row.addView(b, lp(0.45f, dp(40)));
        return row;
    }

    // 关于列表行：整行可点（MATCH_PARENT 宽、56dp 高），标题左、› 右
    private View aboutRow(String label, final String doc) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), 0, dp(14), 0);
        row.setClickable(true);
        row.setFocusable(true);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(16);
        tv.setTextColor(0xFF222222);
        row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(22);
        arrow.setTextColor(0xFFAAAAAA);
        row.addView(arrow, new LinearLayout.LayoutParams(-2, -2));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, PrivacyActivity.class);
                intent.putExtra("doc", doc);
                startActivity(intent);
            }
        });
        return row;
    }

    private void addBgChoice(LinearLayout row, String label, final String type, final String value) {
        boolean selected = bgType.equals(type) && bgValue.equals(value);
        Button b = choiceBtn(label, selected);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                bgType = type; bgValue = value;
                saveSetting("bg_type", bgType); saveSetting("bg_value", bgValue);
                applyBackground(); buildSettings();
            }
        });
        row.addView(b, lp(1f, dp(44)));
    }

    private void openCustomChooser() {
        new AlertDialog.Builder(this)
                .setTitle("自定义背景")
                .setItems(new CharSequence[]{"🎨 自选颜色", "📷 上传图片"}, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        if (which == 0) openColorPicker();
                        else pickImage(REQ_CUSTOM_IMAGE);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openColorPicker() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(10), dp(20), dp(10));
        final View preview = new View(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(48)));
        col.addView(preview);
        final int[] rgb = {255, 217, 77};
        String[] names = {"红", "绿", "蓝"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView label = new TextView(this);
            label.setText(names[i]);
            col.addView(label);
            SeekBar bar = new SeekBar(this);
            bar.setMax(255); bar.setProgress(rgb[i]);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    rgb[idx] = p;
                    preview.setBackgroundColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            col.addView(bar);
        }
        preview.setBackgroundColor(Color.rgb(rgb[0], rgb[1], rgb[2]));
        new AlertDialog.Builder(this)
                .setTitle("自选颜色")
                .setView(col)
                .setPositiveButton("用这个颜色", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        bgType = "customColor";
                        bgValue = String.format(Locale.US, "#%02X%02X%02X", rgb[0], rgb[1], rgb[2]);
                        saveSetting("bg_type", bgType); saveSetting("bg_value", bgValue);
                        applyBackground(); buildSettings();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }


    // ---------- 桌面图标/昵称 ----------
    private static final String[] ALIAS_CODES = {"sun", "rice", "taiji", "abacus", "gold", "fish"};
    private static final String[] ALIAS_NAMES = {"AliasSun", "AliasRice", "AliasTaiji",
            "AliasAbacus", "AliasGold", "AliasFish"};

    private void applyDesktopIcon() {
        String code = iconChoice.equals("upload") ? "gold" : iconChoice;
        PackageManager pm = getPackageManager();
        try {
            // 先启用所选，再禁用其余，避免桌面一瞬间无入口
            for (int i = 0; i < ALIAS_CODES.length; i++) {
                if (ALIAS_CODES[i].equals(code)) {
                    pm.setComponentEnabledSetting(
                            new ComponentName(this, getPackageName() + "." + ALIAS_NAMES[i]),
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP);
                }
            }
            for (int i = 0; i < ALIAS_CODES.length; i++) {
                if (!ALIAS_CODES[i].equals(code)) {
                    pm.setComponentEnabledSetting(
                            new ComponentName(this, getPackageName() + "." + ALIAS_NAMES[i]),
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP);
                }
            }
            saveSetting("desktop_icon", code);
            toast(iconChoice.equals("upload")
                    ? "桌面图标已设为金秋＝；上传图标请用下面按钮放到桌面"
                    : "桌面图标已更新，稍等片刻在桌面查看");
        } catch (Exception e) {
            toast("桌面图标更新失败，请重试");
        }
    }

    private void pinDesktopShortcut() {
        try {
            ShortcutManager sm = (ShortcutManager) getSystemService(SHORTCUT_SERVICE);
            if (sm == null || !sm.isRequestPinShortcutSupported()) {
                toast("此桌面不支持添加快捷方式");
                return;
            }
            Intent intent = new Intent(this, MainActivity.class);
            intent.setAction(Intent.ACTION_MAIN);
            Icon icon;
            Bitmap custom = iconChoice.equals("upload") ? loadSavedImage("icon_custom.jpg") : null;
            if (custom != null) {
                icon = Icon.createWithBitmap(Bitmap.createScaledBitmap(custom, 192, 192, true));
            } else {
                int res = getResources().getIdentifier("ic_" + iconChoice, "mipmap", getPackageName());
                icon = res != 0 ? Icon.createWithResource(this, res)
                        : Icon.createWithResource(this, R.mipmap.ic_launcher);
            }
            String label = nickname == null || nickname.trim().isEmpty() ? "计算器" : nickname.trim();
            ShortcutInfo info = new ShortcutInfo.Builder(this, "calc_desktop_" + System.currentTimeMillis())
                    .setShortLabel(label)
                    .setLongLabel(label)
                    .setIcon(icon)
                    .setIntent(intent)
                    .build();
            boolean ok = sm.requestPinShortcut(info, null);
            toast(ok ? "已请求放到桌面，请按桌面提示确认" : "添加失败，请重试");
        } catch (Exception e) {
            toast("添加失败：" + e.getMessage());
        }
    }

    private CharSequence privacyText() {
        String body =
            "【隐私政策】\n" +
            "本计算器离线运行，不联网、不收集、不上传任何个人数据，无广告、无追踪。\n" +
            "历史记录、设置、昵称与您上传的图片只保存在本机应用内部，卸载应用即删除。\n" +
            "语音报数使用手机系统语音合成服务，本应用不录音。\n\n" +
            "【免责声明】\n" +
            "计算结果经过两套独立算法核对，但仅供参考；涉及重要金额时请自行复核。\n" +
            "因使用本应用或其结果造成的任何损失，开发者不承担责任。\n\n" +
            "【关于】计算器 3.5，个人工具应用。";
        String warn = "⚠ 重要提醒：本应用支持用户自行反向/逆向修改；修改后出现的任何问题、数据丢失或计算错误均由修改者自行负责，开发者不承担任何责任。";
        SpannableStringBuilder sb = new SpannableStringBuilder(body + "\n\n" + warn);
        int start = sb.length() - warn.length();
        sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(0xFFC62828), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new android.text.style.RelativeSizeSpan(1.15f), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }
}
