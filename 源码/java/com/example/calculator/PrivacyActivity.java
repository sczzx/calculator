package com.example.calculator;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 关于与协议文档独立全屏页（设置列表每行点开一页）。
 * 仅版式参考常见应用的关于页，文字按本计算器实际情况撰写，
 * 不编造公司主体、联系方式或备案号。
 * Intent extra "doc" 取值：update/agreement/license/privacy/permissions/personal/opensource/disclaimer，
 * 缺省为 privacy（兼容旧入口）。
 */
public class PrivacyActivity extends Activity {

    public static final String VERSION = "3.5";

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String doc = getIntent() == null ? null : getIntent().getStringExtra("doc");
        if (doc == null) doc = "privacy";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFBF7EC);

        // 顶部标题 + 返回
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(10), dp(10), dp(10), dp(8));
        Button back = new Button(this);
        back.setText("‹ 返回");
        back.setTextColor(Color.WHITE);
        back.setTextSize(16);
        back.setAllCaps(false);
        back.setBackground(rounded(0xFFFF8A00, 14));
        back.setMinWidth(0);
        back.setMinHeight(0);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(96), dp(52));
        backLp.setMargins(dp(3), dp(3), dp(8), dp(3));
        head.addView(back, backLp);
        TextView title = new TextView(this);
        title.setText(titleOf(doc));
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF222222);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(head, new LinearLayout.LayoutParams(-1, -2));

        // 正文可滚动，白底圆角卡片
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(4), dp(14), dp(28));
        TextView body = new TextView(this);
        body.setText(format(bodyOf(doc)));
        body.setTextColor(0xFF222222);
        body.setTextSize(16);
        body.setLineSpacing(dp(4), 1.18f);
        body.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = rounded(Color.WHITE, 14);
        bg.setStroke(dp(1), 0xFFE3D9BE);
        body.setBackground(bg);
        col.addView(body, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(col, new android.widget.FrameLayout.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        setContentView(root);
    }

    private String titleOf(String doc) {
        if ("update".equals(doc)) return "检查更新";
        if ("agreement".equals(doc)) return "用户协议";
        if ("license".equals(doc)) return "相关许可证";
        if ("permissions".equals(doc)) return "应用权限申请与使用";
        if ("personal".equals(doc)) return "个人信息收集设置";
        if ("opensource".equals(doc)) return "开源组件声明";
        if ("disclaimer".equals(doc)) return "免责声明";
        return "隐私政策及简明版";
    }

    /**
     * 轻量排版标记：行首 "# " 为章节标题（加粗放大），
     * 行首 "! " 为红色粗体大字提醒，行首 "* " 为红色加粗重点句。
     */
    private CharSequence format(String text) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int kind = 0;
            if (line.startsWith("# ")) { kind = 1; line = line.substring(2); }
            else if (line.startsWith("! ")) { kind = 2; line = line.substring(2); }
            else if (line.startsWith("* ")) { kind = 3; line = line.substring(2); }
            int start = sb.length();
            sb.append(line);
            int end = sb.length();
            if (kind == 1 && end > start) {
                sb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(1.14f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (kind == 2 && end > start) {
                sb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new ForegroundColorSpan(0xFFC62828), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(1.16f), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (kind == 3 && end > start) {
                sb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new ForegroundColorSpan(0xFFC62828), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (i < lines.length - 1) sb.append("\n");
        }
        return sb;
    }

    private static final String WARN =
            "⚠ 重要提醒：本应用支持用户自行修改、逆向工程、反向编译与二次开发；"
            + "但修改后免责——修改版出现的问题、计算错误、数据丢失、安全风险、"
            + "与原版不兼容等一切后果，均由修改者/使用者自行负责，"
            + "原开发者不承担任何责任，也不提供修改版的技术支持；"
            + "修改版不得冒充原版或原开发者名义发布。";

    private String bodyOf(String doc) {
        if ("update".equals(doc)) return
            "# 当前版本\n"
            + "计算器 · 版本 " + VERSION + "\n\n"
            + "* 本应用离线运行、不联网，无法自动检查或下载更新。\n\n"
            + "# 如何更新\n"
            + "1. 新版本以安装包（APK）形式提供时，下载后直接覆盖安装即可。\n"
            + "2. 覆盖安装会保留本机历史记录、存档、备注与设置，请勿先卸载旧版。\n"
            + "3. 卸载应用会删除全部本地数据，且无法恢复。\n\n"
            + "# 更新说明\n"
            + "每次更新的具体变化，以提供安装包时附带的说明为准。安装前建议确认安装包来源可靠；"
            + "来源不明的安装包可能被他人修改，请谨慎安装。";

        if ("agreement".equals(doc)) return
            "# 一、关于本应用\n"
            + "本计算器是一款个人工具应用，提供四则运算、科学计算、历史记录与语音报数等功能，"
            + "离线运行，无广告。\n\n"
            + "# 二、使用方式\n"
            + "1. 您可以在自己的设备上免费使用本应用进行日常计算。\n"
            + "2. 请勿利用本应用从事违反法律法规的活动。\n"
            + "3. 计算结果仅供参考，涉及重要金额、合同或财务结算时，请务必自行复核。\n\n"
            + "# 三、数据与隐私\n"
            + "本应用不收集、不上传任何个人数据；历史记录、设置与您上传的图片只保存在本机。"
            + "详情请查看“隐私政策及简明版”。\n\n"
            + "# 四、修改、逆向与二次开发\n"
            + "本应用源码按 MIT 开源许可分享（见“相关许可证”）。\n"
            + "* 支持用户自行修改、逆向工程、反向编译、二次开发本应用。\n"
            + "* 修改后免责：修改版出现的问题、计算错误、数据丢失、安全风险、与原版不兼容等，"
            + "由修改者/使用者自行负责，原开发者不承担责任、不提供修改版支持。\n"
            + "* 修改版不得冒充原版或原开发者名义发布；分发修改版时请使用您自己的签名与名称，"
            + "并保留 MIT 许可声明。\n\n"
            + "! " + WARN + "\n\n"
            + "# 五、协议变更\n"
            + "本协议如有更新，将随新版本一同提供；继续使用新版本即视为接受更新后的协议。";

        if ("license".equals(doc)) return
            "# 开源许可（MIT）\n"
            + "本应用源码采用 MIT 许可证分享。您可以自由使用、复制、修改、合并、发布和分发本软件，"
            + "但须在副本中保留版权与许可声明。\n\n"
            + "# MIT License 要点\n"
            + "Permission is hereby granted, free of charge, to any person obtaining a copy of this "
            + "software and associated documentation files, to deal in the Software without restriction, "
            + "including the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or "
            + "sell copies of the Software, subject to including the copyright notice and this permission "
            + "notice in all copies or substantial portions of the Software.\n\n"
            + "* 本软件按“现状”提供，不附带任何明示或暗示的担保；因使用本软件产生的任何索赔或责任，作者不承担责任。\n\n"
            + "# 说明\n"
            + "应用的签名密钥不属于开源内容，不随源码分发；自行构建的版本请使用您自己的签名。";

        if ("permissions".equals(doc)) return
            "# 权限清单\n"
            + "* 本应用只申请一个权限：声音调节（MODIFY_AUDIO_SETTINGS）。\n\n"
            + "用途：调节语音报数音量、切换扬声器外放，滑杆拉满时达到免提外放最大响度；"
            + "三星等手机需要此授权报数才够响。此权限不能录音、不能监听通话。\n\n"
            + "除此之外，本应用不申请：网络、位置、通讯录、短信、通话记录、相机、麦克风、"
            + "相册/存储、通知等任何权限。仍无联网、无广告。\n\n"
            + "# 声音调节授权\n"
            + "设置 → 语音音量下方有“声音调节授权 / 系统声音设置”按钮，可跳转本应用系统设置页；"
            + "若报数仍很小，请在那里允许声音调节并调大媒体音量。\n\n"
            + "# 其他功能无需权限\n"
            + "1. 计算与历史记录在本机内部完成，不需要联网。\n"
            + "2. 上传背景/图标图片时，由系统图片选择器提供您选中的图片，本应用不需要相册权限，"
            + "图片只保存在本机应用内部。\n"
            + "3. 语音报数使用手机系统自带的语音合成（TTS）服务，本应用不录音、不需要麦克风权限。\n"
            + "4. 桌面图标切换与桌面快捷方式只改变桌面入口样式，不读取桌面数据。\n\n"
            + "# 查看方式\n"
            + "您可以在手机“设置 → 应用 → 计算器 → 权限”中核对：只应有声音调节一项。";

        if ("personal".equals(doc)) return
            "# 收集情况\n"
            + "* 本应用不收集任何个人信息。\n\n"
            + "本应用不要求注册或登录，不收集姓名、手机号、身份证号、位置、设备标识等信息，"
            + "无广告、无追踪、无第三方统计，也不会向任何服务器发送数据。\n\n"
            + "# 本机保存的数据\n"
            + "以下数据只保存在您的手机本机，不属于“收集”：\n"
            + "1. 计算历史、存档与备注；\n"
            + "2. 应用设置（昵称、图标、语言、背景、音量等）；\n"
            + "3. 您主动上传的背景/图标图片。\n\n"
            + "# 您的控制权\n"
            + "1. 历史存档条数可在设置中调整为 0～100，设为 0 即不保存存档。\n"
            + "2. 清空显示屏记录只清显示，不影响存档；卸载应用将删除全部本地数据。\n"
            + "3. 因数据只在本机，开发者无法查看、导出或删除您的数据。";

        if ("opensource".equals(doc)) return
            "# 开源组件声明\n"
            + "本应用使用安卓（Android）系统平台提供的标准接口开发，包括界面、存储、"
            + "语音合成（TTS）调用与桌面快捷方式等系统能力。\n\n"
            + "# 第三方组件\n"
            + "* 本应用未集成任何第三方广告、统计、推送或社交组件。\n\n"
            + "语音报数由手机系统自带的语音合成服务完成，该服务由您的设备厂商或系统提供，"
            + "其数据处理方式以系统服务自身的说明为准；本应用只把要朗读的文字交给系统朗读，"
            + "不录音、不保存语音。\n\n"
            + "# 本应用源码\n"
            + "本应用源码按 MIT 开源许可分享，详情见“相关许可证”。";

        if ("disclaimer".equals(doc)) return
            "! " + WARN + "\n\n"
            + "# 一、计算结果\n"
            + "1. 计算结果经过两套独立算法核对一致后才显示和保存，但仍仅供参考。\n"
            + "2. 涉及重要金额、合同、财务结算、工程测量等事项时，请务必自行复核。\n"
            + "3. 因使用本应用或其计算结果造成的任何损失，开发者不承担责任。\n\n"
            + "# 二、软件现状\n"
            + "本应用按“现状”提供，不保证在所有设备、系统版本上完全无误运行；"
            + "不同手机的语音合成、桌面图标刷新等系统行为可能略有差异。\n\n"
            + "# 三、数据风险\n"
            + "历史记录与设置只保存在本机。卸载应用、清除应用数据或设备损坏都可能导致数据丢失，"
            + "重要记录请自行另行保存。\n\n"
            + "# 四、修改、逆向工程与反向编译\n"
            + "* 支持用户自行修改、逆向工程、反向编译、二次开发本应用。\n"
            + "* 修改后免责：修改版出现的问题、计算错误、数据丢失、安全风险、"
            + "与原版不兼容等一切后果，由修改者/使用者自行负责。\n"
            + "* 原开发者不承担修改版的任何责任，也不提供修改版的技术支持；"
            + "修改版不得冒充原版或原开发者名义发布。\n\n"
            + "! " + WARN;

        // privacy：简明版 + 完整版
        return
            "# 简明版\n"
            + "* 本计算器离线运行，不联网、不收集、不上传任何个人数据，无广告、无追踪、无第三方统计。\n"
            + "* 本应用只申请声音调节一个权限（报数音量与扬声器外放），不联网。\n"
            + "历史记录、设置、昵称与您上传的背景/图标图片，只保存在本机应用内部；"
            + "卸载应用即删除，覆盖安装更新会保留。语音报数使用系统语音合成服务，本应用不录音。\n\n"
            + "# 完整版\n\n"
            + "# 一、我们收集什么\n"
            + "什么都不收集。本应用不要求注册登录，不读取通讯录、位置、短信、通话记录、"
            + "相册等信息，也不向任何服务器发送数据。\n\n"
            + "# 二、数据保存在哪里\n"
            + "1. 历史记录、存档、备注、设置、应用昵称，只保存在本机应用内部存储中。\n"
            + "2. 您主动上传的背景/图标图片，压缩后保存在本机应用内部，不上传。\n"
            + "3. 数据不与网页版或其他设备同步，开发者无法查看您的数据。\n\n"
            + "# 三、语音报数\n"
            + "1. 语音报数使用手机系统自带的语音合成（TTS）服务，本应用不录音、不保存语音。\n"
            + "2. 语音音量调过后会同步手机媒体音量，拉满为免提外放响度，"
            + "可在设置中随时调整或关闭语音。\n\n"
            + "# 四、桌面图标与快捷方式\n"
            + "切换桌面图标、把昵称和图标放到桌面，只改变桌面入口样式，不上传任何信息。\n\n"
            + "# 五、数据删除\n"
            + "1. 存档条数可在设置中设为 0～100；清空显示屏记录只清显示，不影响存档。\n"
            + "2. 卸载应用会删除全部本地数据；覆盖安装更新会保留历史记录。\n\n"
            + "# 六、未成年人\n"
            + "本应用为通用计算工具，不针对未成年人收集任何信息。\n\n"
            + "# 七、政策更新\n"
            + "本政策如有更新，将随新版本一同提供。\n\n"
            + "! " + WARN;
    }
}
