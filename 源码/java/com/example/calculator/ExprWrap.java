package com.example.calculator;

import java.util.ArrayList;
import java.util.List;

/**
 * 算式换行：按“数字组 + 运算符”整体分段再贪心排版。
 * 每行以运算符（+ − × ÷ ^ = 等）结尾，下一行从下一个数字组开始；
 * 单个数字组（及 sin30、√9、π、结果数）绝不拆开跨行。
 * 纯 Java 无安卓依赖，供 LogicTest 单元测试。
 */
public final class ExprWrap {
    private ExprWrap() {}

    public interface Measurer {
        float measure(String s);
    }

    private static boolean isDigitOrDot(char c) {
        return Character.isDigit(c) || c == '.';
    }

    private static boolean isBinaryOp(char c) {
        return c == '+' || c == '-' || c == '×' || c == '÷' || c == '^' || c == '=';
    }

    /** 半个空格：细空格 U+2009，数字组与运算符之间视觉留半格。 */
    public static final char THIN = '\u2009';

    private static boolean isSpace(char c) {
        return c == ' ' || c == THIN || c == '\u200a' || c == '\u202f';
    }

    /**
     * 显示用排版：数字组与二元运算符之间加半个空格（56 + 63），
     * 一元负号、函数名、√、百分/平方等后缀仍贴着数字；千位逗号一律去掉。
     * 只改显示字符串，不改存储的算式与计算。
     */
    public static String spaced(String s) {
        if (s == null || s.isEmpty()) return s == null ? "" : s;
        StringBuilder out = new StringBuilder();
        boolean expectOperand = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ',') continue; // 千位逗号不显示，避免误判
            if (isSpace(c)) continue; // 原有空格统一由细空格重排
            if (isBinaryOp(c) && !expectOperand) {
                out.append(THIN).append(c).append(THIN);
                expectOperand = true;
                continue;
            }
            if (Character.isLetter(c)) {
                // 函数名整体：sin 后等数字（sin30 贴紧）；Ans 是完整操作数
                int j = i;
                while (j < s.length() && Character.isLetter(s.charAt(j))) j++;
                String word = s.substring(i, j);
                out.append(word);
                expectOperand = !(word.equals("Ans") || word.equals("ans"));
                i = j - 1;
                continue;
            }
            out.append(c);
            if (Character.isDigit(c) || c == '.' || c == ')' || c == '%' || c == '²' || c == '³' || c == 'π') {
                expectOperand = false;
            } else if (c == '(' || c == '√' || c == '∛') {
                expectOperand = true;
            }
            // 一元正负号保持 expectOperand=true，贴着后面的数字
        }
        return out.toString();
    }

    /**
     * 把算式切成分段：每段以运算符结尾（如 "56+"、"63 ="），
     * 或为不可拆的整体（如 "sin30"、"√9"、"1264"、"(8)"）。
     */
    public static List<String> segments(String s) {
        List<String> out = new ArrayList<String>();
        if (s == null || s.isEmpty()) return out;
        StringBuilder cur = new StringBuilder();
        // 前缀（sin/√/(/一元负号等）等待与后面的数字组拼成一段
        boolean expectOperand = true;
        int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (isSpace(c)) {
                // 细空格跟随当前段（运算符前的半格在段内，运算符后的半格
                // 进入下一段段首）；排版到行首时再去掉，保证行尾是运算符
                cur.append(c);
                i++;
                continue;
            }
            if (isDigitOrDot(c)) {
                // 数字组整体（含小数点），绝不拆；显示已无千位逗号
                int j = i;
                while (j < n && isDigitOrDot(s.charAt(j))) j++;
                cur.append(s, i, j);
                i = j;
                expectOperand = false;
                continue;
            }
            if (Character.isLetter(c)) {
                // 函数名 sin/cos/tan/Ans 整体，作为前缀与后面数字拼段
                int j = i;
                while (j < n && Character.isLetter(s.charAt(j))) j++;
                String word = s.substring(i, j);
                if (!expectOperand && cur.length() > 0 && !endsWithSpace(cur)) {
                    // 隐式乘法如 2sin30：先结束上一段
                    out.add(cur.toString());
                    cur.setLength(0);
                }
                cur.append(word);
                i = j;
                // Ans 是完整操作数；sin/cos/tan 还等后面的数字
                expectOperand = !(word.equals("Ans") || word.equals("ans"));
                continue;
            }
            if (c == 'π') {
                if (!expectOperand && cur.length() > 0 && !endsWithSpace(cur)) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
                cur.append(c);
                i++;
                expectOperand = false;
                continue;
            }
            if (c == '√' || c == '∛' || c == '(') {
                if (!expectOperand && cur.length() > 0 && !endsWithSpace(cur)) {
                    // 隐式乘法如 2(3+4)、(2)(3)：先结束上一段
                    out.add(cur.toString());
                    cur.setLength(0);
                }
                cur.append(c);
                i++;
                expectOperand = true;
                continue;
            }
            if (c == ')' || c == '%' || c == '²' || c == '³') {
                // 后缀贴着前面的数字组
                cur.append(c);
                i++;
                expectOperand = false;
                continue;
            }
            if (isBinaryOp(c)) {
                if (expectOperand && (c == '-' || c == '+')) {
                    // 一元正负号是前缀，贴着后面的数字
                    cur.append(c);
                    i++;
                    continue;
                }
                // 二元运算符收尾本段：每行以运算符结尾靠它
                cur.append(c);
                out.add(cur.toString());
                cur.setLength(0);
                i++;
                expectOperand = true;
                continue;
            }
            // 其它字符（备注文字等）逐字成段，可在字间换行
            if (cur.length() > 0 && !expectOperand) {
                out.add(cur.toString());
                cur.setLength(0);
            }
            cur.append(c);
            i++;
            expectOperand = false;
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private static boolean endsWithSpace(StringBuilder sb) {
        return sb.length() > 0 && isSpace(sb.charAt(sb.length() - 1));
    }

    private static String ltrim(String s) {
        int i = 0;
        while (i < s.length() && isSpace(s.charAt(i))) i++;
        return s.substring(i);
    }

    /**
     * 按可用宽度排版，插入换行符。maxWidth<=0 时原样返回。
     * 单段比整行还宽时独占一行不拆（数字组完整优先）。
     */
    public static String wrap(String s, float maxWidth, Measurer m) {
        if (s == null || s.isEmpty() || maxWidth <= 0 || m == null) return s == null ? "" : s;
        List<String> segs = segments(s);
        StringBuilder out = new StringBuilder();
        float lineW = 0;
        boolean lineEmpty = true;
        for (String seg : segs) {
            String text = lineEmpty ? ltrim(seg) : seg;
            if (text.isEmpty()) continue;
            float w = m.measure(text);
            if (!lineEmpty && lineW + w > maxWidth) {
                out.append('\n');
                text = ltrim(seg);
                if (text.isEmpty()) { lineEmpty = true; lineW = 0; continue; }
                w = m.measure(text);
                lineW = 0;
                lineEmpty = true;
            }
            out.append(text);
            lineW += w;
            lineEmpty = false;
        }
        return out.toString();
    }
}
