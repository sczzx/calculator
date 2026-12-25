package com.example.calculator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Stack;

/**
 * 计算引擎：两套互相独立的算法各算一遍，结果一致才算数。
 * 算法一：递归下降解析。算法二：调度场转逆波兰 + 栈求值。
 * 表达式语法：数字、+ - × ÷ ^、括号、% ² ³ 后缀、√ ∛ sin cos tan 前缀、π、隐式乘法。
 */
public final class Calc {
    private Calc() {}

    public static final class Result {
        public double value;
        public String error; // 非空表示出错/不一致
        Result(double v) { value = v; }
        Result(String e) { error = e; }
        public boolean ok() { return error == null; }
    }

    /** 双重核对入口：两套算法一致才返回结果。deg=true 用角度制。 */
    public static Result eval(String expr, boolean deg) {
        if (expr == null || expr.trim().isEmpty()) return new Result("empty");
        double a, b;
        try { a = new Parser1(tokenize(expr), deg).parse(); }
        catch (CalcException e) { return new Result(e.getMessage()); }
        try { b = evalRpn(expr, deg); }
        catch (CalcException e) { return new Result(e.getMessage()); }
        if (!Double.isFinite(a) || !Double.isFinite(b)) return new Result("overflow");
        double tol = 1e-9 * Math.max(1.0, Math.max(Math.abs(a), Math.abs(b)));
        if (Math.abs(a - b) > tol) return new Result("verify-mismatch");
        return new Result(a);
    }

    static final class CalcException extends Exception {
        CalcException(String m) { super(m); }
    }

    // ---------- 分词（算法一用） ----------
    enum Kind { NUM, OP, LP, RP, FUNC, POST }
    static final class Tok {
        Kind kind; double num; String s;
        Tok(Kind k, String s) { kind = k; this.s = s; }
        Tok(double n) { kind = Kind.NUM; num = n; s = String.valueOf(n); }
    }

    static List<Tok> tokenize(String expr) throws CalcException {
        List<Tok> out = new ArrayList<Tok>();
        int i = 0, n = expr.length();
        while (i < n) {
            char c = expr.charAt(i);
            if (c == ' ' || c == ',') { i++; continue; }
            if (Character.isDigit(c) || c == '.') {
                int j = i; boolean dot = false;
                while (j < n && (Character.isDigit(expr.charAt(j)) || expr.charAt(j) == '.')) {
                    if (expr.charAt(j) == '.') { if (dot) throw new CalcException("bad-number"); dot = true; }
                    j++;
                }
                String num = expr.substring(i, j);
                if (num.equals(".")) throw new CalcException("bad-number");
                out.add(new Tok(Double.parseDouble(num)));
                i = j; continue;
            }
            if (expr.startsWith("sin", i) || expr.startsWith("cos", i) || expr.startsWith("tan", i)) {
                out.add(new Tok(Kind.FUNC, expr.substring(i, i + 3))); i += 3; continue;
            }
            switch (c) {
                case '+': case '-': case '×': case '÷': case '^': case '*': case '/':
                    out.add(new Tok(Kind.OP, String.valueOf(c == '*' ? '×' : c == '/' ? '÷' : c))); i++; break;
                case '(': out.add(new Tok(Kind.LP, "(")); i++; break;
                case ')': out.add(new Tok(Kind.RP, ")")); i++; break;
                case '%': case '²': case '³': out.add(new Tok(Kind.POST, String.valueOf(c))); i++; break;
                case '√': case '∛': out.add(new Tok(Kind.FUNC, String.valueOf(c))); i++; break;
                case 'π': out.add(new Tok(Math.PI)); i++; break;
                default: throw new CalcException("bad-char");
            }
        }
        // 补齐未闭合的左括号
        int open = 0;
        for (Tok t : out) { if (t.kind == Kind.LP) open++; else if (t.kind == Kind.RP) open--; }
        if (open < 0) throw new CalcException("paren");
        for (int k = 0; k < open; k++) out.add(new Tok(Kind.RP, ")"));
        return out;
    }

    // ---------- 算法一：递归下降 ----------
    static final class Parser1 {
        private final List<Tok> toks; private int pos; private final boolean deg;
        Parser1(List<Tok> t, boolean deg) { toks = t; this.deg = deg; }
        double parse() throws CalcException {
            double v = expr();
            if (pos != toks.size()) throw new CalcException("trailing");
            return check(v);
        }
        private Tok peek() { return pos < toks.size() ? toks.get(pos) : null; }
        private double expr() throws CalcException {
            double v = term();
            while (true) {
                Tok t = peek();
                if (t != null && t.kind == Kind.OP && (t.s.equals("+") || t.s.equals("-"))) {
                    pos++; double r = term();
                    v = t.s.equals("+") ? v + r : v - r;
                } else return v;
            }
        }
        private double term() throws CalcException {
            double v = factor();
            while (true) {
                Tok t = peek();
                if (t != null && t.kind == Kind.OP && (t.s.equals("×") || t.s.equals("÷"))) {
                    pos++; double r = factor();
                    if (t.s.equals("÷")) { if (r == 0) throw new CalcException("div-zero"); v = v / r; }
                    else v = v * r;
                } else if (t != null && (t.kind == Kind.NUM || t.kind == Kind.LP || t.kind == Kind.FUNC)) {
                    v = v * factor(); // 隐式乘法
                } else return v;
            }
        }
        private double factor() throws CalcException { // 次方右结合
            double base = unary();
            Tok t = peek();
            if (t != null && t.kind == Kind.OP && t.s.equals("^")) {
                pos++; double e = factor();
                double v = Math.pow(base, e);
                if (Double.isNaN(v)) throw new CalcException("pow");
                return v;
            }
            return base;
        }
        private double unary() throws CalcException {
            Tok t = peek();
            if (t != null && t.kind == Kind.OP && t.s.equals("-")) { pos++; return -unary(); }
            if (t != null && t.kind == Kind.OP && t.s.equals("+")) { pos++; return unary(); }
            return postfix();
        }
        private double postfix() throws CalcException {
            double v = primary();
            while (true) {
                Tok t = peek();
                if (t != null && t.kind == Kind.POST) {
                    pos++;
                    if (t.s.equals("%")) v = v / 100.0;
                    else if (t.s.equals("²")) v = v * v;
                    else v = v * v * v;
                } else return v;
            }
        }
        private double primary() throws CalcException {
            Tok t = peek();
            if (t == null) throw new CalcException("incomplete");
            if (t.kind == Kind.NUM) { pos++; return t.num; }
            if (t.kind == Kind.LP) {
                pos++; double v = expr();
                Tok r = peek();
                if (r == null || r.kind != Kind.RP) throw new CalcException("paren");
                pos++; return v;
            }
            if (t.kind == Kind.FUNC) {
                pos++; double arg = unary();
                return applyFunc(t.s, arg, deg);
            }
            throw new CalcException("incomplete");
        }
    }

    static double applyFunc(String f, double x, boolean deg) throws CalcException {
        double v;
        if (f.equals("√")) { if (x < 0) throw new CalcException("sqrt-neg"); v = Math.sqrt(x); }
        else if (f.equals("∛")) v = Math.cbrt(x);
        else {
            double rad = deg ? Math.toRadians(x) : x;
            if (f.equals("sin")) v = Math.sin(rad);
            else if (f.equals("cos")) v = Math.cos(rad);
            else v = Math.tan(rad);
        }
        return check(v);
    }

    static double check(double v) throws CalcException {
        if (Double.isNaN(v)) throw new CalcException("nan");
        if (Double.isInfinite(v)) throw new CalcException("overflow");
        return v;
    }

    // ---------- 算法二：调度场 + 逆波兰栈求值（独立分词） ----------
    static double evalRpn(String expr, boolean deg) throws CalcException {
        // 独立分词为字符串 token
        List<String> toks = new ArrayList<String>();
        int i = 0, n = expr.length();
        while (i < n) {
            char c = expr.charAt(i);
            if (c == ' ' || c == ',') { i++; continue; }
            if (Character.isDigit(c) || c == '.') {
                int j = i;
                while (j < n && (Character.isDigit(expr.charAt(j)) || expr.charAt(j) == '.')) j++;
                toks.add(expr.substring(i, j)); i = j; continue;
            }
            if (expr.startsWith("sin", i) || expr.startsWith("cos", i) || expr.startsWith("tan", i)) {
                toks.add(expr.substring(i, i + 3)); i += 3; continue;
            }
            toks.add(String.valueOf(c == '*' ? '×' : c == '/' ? '÷' : c)); i++;
        }
        int open = 0;
        for (String t : toks) { if (t.equals("(")) open++; else if (t.equals(")")) open--; }
        if (open < 0) throw new CalcException("paren");
        for (int k = 0; k < open; k++) toks.add(")");

        // 插入隐式乘法与一元负号标记 u-
        List<String> norm = new ArrayList<String>();
        String prev = null;
        for (String t : toks) {
            boolean prevValue = prev != null && (isNumber(prev) || prev.equals(")") || prev.equals("%")
                    || prev.equals("²") || prev.equals("³") || prev.equals("π"));
            boolean curValue = isNumber(t) || t.equals("(") || t.equals("π")
                    || t.equals("√") || t.equals("∛") || t.equals("sin") || t.equals("cos") || t.equals("tan");
            if (prevValue && curValue) norm.add("×");
            if (t.equals("-") && (prev == null || prev.equals("(") || isBinaryOp(prev))) norm.add("u-");
            else if (t.equals("+") && (prev == null || prev.equals("(") || isBinaryOp(prev))) { /* 一元正号丢弃 */ }
            else norm.add(t);
            prev = t;
        }

        List<String> out = new ArrayList<String>();
        Stack<String> ops = new Stack<String>();
        for (String t : norm) {
            if (isNumber(t) || t.equals("π")) out.add(t);
            else if (t.equals("%") || t.equals("²") || t.equals("³")) out.add(t); // 后缀直接输出
            else if (isFunc(t)) ops.push(t);
            else if (t.equals("(")) ops.push(t);
            else if (t.equals(")")) {
                while (!ops.isEmpty() && !ops.peek().equals("(")) out.add(ops.pop());
                if (ops.isEmpty()) throw new CalcException("paren");
                ops.pop();
                if (!ops.isEmpty() && isFunc(ops.peek())) out.add(ops.pop());
            } else { // 二元/一元运算符
                while (!ops.isEmpty() && !ops.peek().equals("(")) {
                    String top = ops.peek();
                    if (isFunc(top)) { out.add(ops.pop()); continue; }
                    int pTop = prec(top), pCur = prec(t);
                    boolean rightAssoc = t.equals("^") || t.equals("u-");
                    if (pTop > pCur || (pTop == pCur && !rightAssoc)) out.add(ops.pop());
                    else break;
                }
                ops.push(t);
            }
        }
        while (!ops.isEmpty()) {
            String o = ops.pop();
            if (o.equals("(")) throw new CalcException("paren");
            out.add(o);
        }

        Stack<Double> st = new Stack<Double>();
        for (String t : out) {
            if (isNumber(t)) st.push(Double.parseDouble(t));
            else if (t.equals("π")) st.push(Math.PI);
            else if (t.equals("%")) st.push(pop(st) / 100.0);
            else if (t.equals("²")) { double x = pop(st); st.push(x * x); }
            else if (t.equals("³")) { double x = pop(st); st.push(x * x * x); }
            else if (t.equals("u-")) st.push(-pop(st));
            else if (isFunc(t)) st.push(applyFunc2(t, pop(st), deg));
            else {
                double r = pop(st), l = pop(st), v;
                if (t.equals("+")) v = l + r;
                else if (t.equals("-")) v = l - r;
                else if (t.equals("×")) v = l * r;
                else if (t.equals("÷")) { if (r == 0) throw new CalcException("div-zero"); v = l / r; }
                else if (t.equals("^")) { v = Math.pow(l, r); if (Double.isNaN(v)) throw new CalcException("pow"); }
                else throw new CalcException("bad-op");
                st.push(check(v));
            }
        }
        if (st.size() != 1) throw new CalcException("incomplete");
        return check(st.pop());
    }

    // 第二套函数公式（与第一套写法不同，互相核对）
    static double applyFunc2(String f, double x, boolean deg) throws CalcException {
        double v;
        if (f.equals("√")) { if (x < 0) throw new CalcException("sqrt-neg"); v = Math.pow(x, 0.5); }
        else if (f.equals("∛")) v = Math.signum(x) * Math.pow(Math.abs(x), 1.0 / 3.0);
        else {
            double rad = deg ? x * Math.PI / 180.0 : x;
            if (f.equals("sin")) v = Math.sin(rad);
            else if (f.equals("cos")) v = Math.cos(rad);
            else v = Math.sin(rad) / Math.cos(rad);
        }
        return check(v);
    }

    private static double pop(Stack<Double> st) throws CalcException {
        if (st.isEmpty()) throw new CalcException("incomplete");
        return st.pop();
    }
    private static boolean isNumber(String t) {
        return !t.isEmpty() && (Character.isDigit(t.charAt(0)) || t.charAt(0) == '.');
    }
    private static boolean isBinaryOp(String t) {
        return t.equals("+") || t.equals("-") || t.equals("×") || t.equals("÷") || t.equals("^");
    }
    private static boolean isFunc(String t) {
        return t.equals("√") || t.equals("∛") || t.equals("sin") || t.equals("cos") || t.equals("tan");
    }
    private static int prec(String op) {
        if (op.equals("+") || op.equals("-")) return 1;
        if (op.equals("×") || op.equals("÷")) return 2;
        if (op.equals("u-")) return 5;
        if (op.equals("^")) return 4;
        return 0;
    }

    // ---------- 格式化：5 位小数 ----------
    public static String format(double v) {
        if (v == 0) return "0";
        double av = Math.abs(v);
        if (av >= 1e15 || av < 0.000005) {
            String s = String.format(Locale.US, "%.5e", v);
            return s.replace("e+", "e");
        }
        String s = String.format(Locale.US, "%.5f", v);
        if (s.contains(".")) {
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        if (s.equals("-0")) s = "0";
        return s; // 结果不加千位逗号，避免误判为小数点/分隔符
    }

    public static String formatPlain(double v) { // 存回算式用，不带千分位、不用科学计数法
        double av = Math.abs(v);
        if (av >= 1e15 || (av > 0 && av < 0.000005)) {
            // 展开成普通小数串，续算时分词器能解析（科学计数法的 e 会被拒）
            return new java.math.BigDecimal(String.format(Locale.US, "%.5f", v))
                    .stripTrailingZeros().toPlainString();
        }
        return format(v);
    }

    // ---------- 中文朗读 ----------
    private static final String[] CN_DIGITS = {"零","一","二","三","四","五","六","七","八","九"};
    private static final String[] CN_UNITS = {"", "十", "百", "千"};

    public static String numberToChinese(String num) {
        try {
            boolean neg = num.startsWith("-");
            if (neg) num = num.substring(1);
            num = num.replace(",", "");
            if (num.contains("e") || num.contains("E")) {
                double d = Double.parseDouble(num);
                return (neg ? "负" : "") + String.format(Locale.US, "%.5g", d);
            }
            String intPart = num, frac = "";
            int dot = num.indexOf('.');
            if (dot >= 0) { intPart = num.substring(0, dot); frac = num.substring(dot + 1); }
            if (intPart.isEmpty()) intPart = "0";
            StringBuilder sb = new StringBuilder();
            if (neg) sb.append("负");
            sb.append(intToChinese(intPart));
            if (!frac.isEmpty()) {
                sb.append("点");
                for (char c : frac.toCharArray()) if (Character.isDigit(c)) sb.append(CN_DIGITS[c - '0']);
            }
            return sb.toString();
        } catch (Exception e) { return num; }
    }

    private static String intToChinese(String s) {
        s = s.replaceFirst("^0+(?!$)", "");
        if (s.length() > 12) { // 太长逐位念
            StringBuilder sb = new StringBuilder();
            for (char c : s.toCharArray()) sb.append(CN_DIGITS[c - '0']);
            return sb.toString();
        }
        long v = Long.parseLong(s);
        if (v == 0) return "零";
        String[] big = {"", "万", "亿"};
        StringBuilder result = new StringBuilder();
        int group = 0;
        while (v > 0) {
            int part = (int) (v % 10000);
            if (part > 0) {
                String seg = fourDigits(part);
                result.insert(0, seg + big[group]);
            } else if (result.length() > 0 && result.charAt(0) != '零') {
                result.insert(0, "零");
            }
            v /= 10000; group++;
        }
        String r = result.toString().replaceAll("零+", "零").replaceAll("零$", "");
        if (r.startsWith("一十")) r = r.substring(1);
        return r;
    }

    private static String fourDigits(int part) {
        StringBuilder sb = new StringBuilder();
        boolean zeroPending = false;
        for (int i = 3; i >= 0; i--) {
            int d = (part / (int) Math.pow(10, i)) % 10;
            if (d == 0) { if (sb.length() > 0) zeroPending = true; }
            else {
                if (zeroPending) { sb.append("零"); zeroPending = false; }
                sb.append(CN_DIGITS[d]).append(CN_UNITS[i]);
            }
        }
        return sb.toString();
    }

    /** 把算式转成朗读文本（中文）。 */
    public static String exprToSpeechZh(String expr) {
        StringBuilder sb = new StringBuilder();
        int i = 0, n = expr.length();
        while (i < n) {
            char c = expr.charAt(i);
            if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(expr.charAt(i + 1)))) {
                int j = i;
                while (j < n && (Character.isDigit(expr.charAt(j)) || expr.charAt(j) == '.')) j++;
                sb.append(numberToChinese(expr.substring(i, j)));
                i = j; continue;
            }
            if (expr.startsWith("sin", i)) { sb.append("正弦"); i += 3; continue; }
            if (expr.startsWith("cos", i)) { sb.append("余弦"); i += 3; continue; }
            if (expr.startsWith("tan", i)) { sb.append("正切"); i += 3; continue; }
            switch (c) {
                case '+': sb.append("加"); break;
                case '-': sb.append("减"); break;
                case '×': sb.append("乘"); break;
                case '÷': sb.append("除以"); break;
                case '^': sb.append("的次方"); break;
                case '√': sb.append("根号"); break;
                case '∛': sb.append("立方根号"); break;
                case '%': sb.append("百分之"); break;
                case '²': sb.append("的平方"); break;
                case '³': sb.append("的立方"); break;
                case 'π': sb.append("派"); break;
                case '(': sb.append("括号"); break;
                case ')': break;
                default: break;
            }
            i++;
        }
        return sb.toString();
    }

    /**
     * TTS 单次播报参数音量（KEY_PARAM_VOLUME）。
     * 单一主控制原则：响度只由媒体流（STREAM_MUSIC，滑杆/系统音量键）决定，
     * 参数音量不再随滑杆二次衰减（旧版 0.8 参数 × 80% 媒体流叠加变小，
     * 且每次播报把系统音量同步回滑杆值，用户调大系统音量被立刻压回）。
     * 固定留 0.92 余量防三星等机型媒体流拉满时削波破音；滑杆 0% 为静音。
     */
    public static float voiceVolumeFloat(int percent) {
        int p = Math.max(0, Math.min(100, percent));
        if (p == 0) return 0f;
        return 0.92f;
    }

    /**
     * 语音音量百分比转媒体流音量档位（唯一响度主控制）。
     * 感知曲线 pow(p/100, 0.7)：中低段更响、听感均匀；100% 为最大档（免提外放），0% 为 0，
     * 非零至少 1 档保证可闻。
     */
    public static int streamVolumeIndex(int percent, int maxIndex) {
        if (maxIndex <= 0) return 0;
        int p = Math.max(0, Math.min(100, percent));
        if (p == 0) return 0;
        if (p == 100) return maxIndex;
        return Math.max(1, Math.min(maxIndex,
                Math.round(maxIndex * (float) Math.pow(p / 100.0, 0.7))));
    }

    /**
     * TTS 引擎尝试顺序：三星机优先三星引擎，其次 Google，最后系统默认（空串）；
     * 非三星机优先 Google，其次三星，最后默认。未安装的引擎不加入。
     */
    public static List<String> ttsEngineOrder(String manufacturer,
            boolean samsungInstalled, boolean googleInstalled) {
        List<String> out = new ArrayList<String>();
        boolean isSamsung = manufacturer != null
                && manufacturer.toLowerCase(Locale.US).contains("samsung");
        if (isSamsung) {
            if (samsungInstalled) out.add("com.samsung.SMT");
            if (googleInstalled) out.add("com.google.android.tts");
        } else {
            if (googleInstalled) out.add("com.google.android.tts");
            if (samsungInstalled) out.add("com.samsung.SMT");
        }
        out.add("");
        return out;
    }

    /** 声音特效声波相位：cycleMs 一圈，ring 为第几圈（错开相位），返回 0..1。 */
    public static float voiceWavePhase(long elapsedMs, int ring, long cycleMs) {
        if (cycleMs <= 0) return 0f;
        float t = (elapsedMs % cycleMs) / (float) cycleMs + ring * 0.22f;
        return t - (float) Math.floor(t);
    }

    /** 声波半径比例：开启向外扩散，关闭向内收回。 */
    public static float voiceWaveRadiusFrac(float phase, boolean on) {
        float p = Math.max(0f, Math.min(1f, phase));
        float frac = on ? p : 1f - p;
        return 0.30f + 0.38f * frac;
    }
}
