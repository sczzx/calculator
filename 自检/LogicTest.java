package com.example.calculator;

import java.util.Random;

/** 逻辑自检：双算法核对引擎用例 + 随机模糊测试。 */
public class LogicTest {
    static int passed = 0, failed = 0;

    static void expect(String expr, boolean deg, double want) {
        Calc.Result r = Calc.eval(expr, deg);
        boolean ok = r.ok() && Math.abs(r.value - want) < 1e-9 * Math.max(1, Math.abs(want));
        if (ok) passed++;
        else { failed++; System.out.println("FAIL " + expr + " want=" + want
                + " got=" + (r.ok() ? r.value : r.error)); }
    }

    static void expectError(String expr, boolean deg) {
        Calc.Result r = Calc.eval(expr, deg);
        if (!r.ok()) passed++;
        else { failed++; System.out.println("FAIL(error expected) " + expr + " got=" + r.value); }
    }

    static void expectFmt(double v, String want) {
        String got = Calc.format(v);
        if (got.equals(want)) passed++;
        else { failed++; System.out.println("FAIL fmt " + v + " want=" + want + " got=" + got); }
    }

    static void checkSpeech(String expr, String want) {
        String got = Calc.exprToSpeechZh(expr);
        if (got.equals(want)) passed++;
        else { failed++; System.out.println("FAIL speech " + expr + " want=" + want + " got=" + got); }
    }

    static void expectGesture(float dy, float dx, boolean kbHidden, boolean archiveOpen,
                              boolean inScroll, boolean canUp, boolean canDown, int want) {
        int got = GestureLogic.swipeAction(dy, dx, 24, kbHidden, archiveOpen,
                inScroll, canUp, canDown);
        if (got == want) passed++;
        else { failed++; System.out.println("FAIL gesture dy=" + dy + " dx=" + dx
                + " kbHidden=" + kbHidden + " archive=" + archiveOpen
                + " inScroll=" + inScroll + " canUp=" + canUp + " canDown=" + canDown
                + " want=" + want + " got=" + got); }
    }


    static void checkWrap(String expr, int width, String want) {
        String got = ExprWrap.wrap(expr, width, new ExprWrap.Measurer() {
            public float measure(String str) { return str.length(); }
        });
        boolean ok = got.equals(want);
        // 验收：除最后一行外每行以运算符结尾；去掉换行后数字组完整不丢字
        String[] lines = got.split("\n", -1);
        for (int i = 0; i + 1 < lines.length; i++) {
            String ln = lines[i];
            char last = ln.isEmpty() ? 0 : ln.charAt(ln.length() - 1);
            if ("+-×÷^=".indexOf(last) < 0) ok = false;
        }
        if (!got.replace("\n", "").replace(" ", "").replace("\u2009", "")
                .equals(expr.replace(" ", "").replace("\u2009", ""))) ok = false;
        if (ok) passed++;
        else { failed++; System.out.println("FAIL wrap " + expr + " w=" + width
                + " want=[" + want.replace("\n", "|") + "] got=[" + got.replace("\n", "|") + "]"); }
    }

    static void checkSpaced(String expr, String want) {
        String got = ExprWrap.spaced(expr);
        if (got.equals(want) && !got.contains(",")) passed++;
        else { failed++; System.out.println("FAIL spaced " + expr + " want=[" + want + "] got=[" + got + "]"); }
    }

    public static void main(String[] args) {
        expect("2+1", true, 3);
        expect("56+36+36", true, 128);
        expect("2+3×4", true, 14);
        expect("(2+3)×4", true, 20);
        expect("8÷2×3", true, 12);
        expect("10-2-3", true, 5);
        expect("2×3+4×5", true, 26);
        expect("-5+3", true, -2);
        expect("3-9", true, -6);
        expect("1÷3", true, 1.0 / 3);
        expect("0.1+0.2", true, 0.3);
        expect("100×2÷4+3-1", true, 52);
        expect("(56%)+639+65", true, 704.56);
        expect("50%", true, 0.5);
        expect("9²", true, 81);
        expect("2³", true, 8);
        expect("2^10", true, 1024);
        expect("2^3^2", true, 512);
        expect("-2^2", true, 4);
        expect("2^-2", true, 0.25);
        expect("√9", true, 3);
        expect("√(4)", true, 2);
        expect("2+√9", true, 5);
        expect("∛27", true, 3);
        expect("∛(8)", true, 2);
        expect("√2", true, Math.sqrt(2));
        expect("sin30", true, 0.5);
        expect("cos60", true, 0.5);
        expect("tan45", true, 1);
        expect("sin(π÷2)", false, 1);
        expect("cos0", false, 1);
        expect("π", true, Math.PI);
        expect("2π", true, 2 * Math.PI);
        expect("2(3+4)", true, 14);
        expect("(2)(3)", true, 6);
        expect("(8)÷2", true, 4);
        expect("(8)×2", true, 16);
        expect("(8)×3", true, 24);
        expect("1÷(4)", true, 0.25);
        expectError("1÷0", true);
        expectError("0÷0", true);
        expectError("√-1", true);
        expectError("2+", true);
        expectError("(2+3))", true);
        expectError("10^400", true);
        expectError("", true);
        expectFmt(1.0 / 3, "0.33333");
        expectFmt(128, "128");
        expectFmt(5376, "5376"); // 千位不要逗号，免误判
        expectFmt(-4, "-4");
        expectFmt(704.56, "704.56");
        expectFmt(0, "0");
        expectFmt(1264, "1264");
        expectFmt(-1234567.5, "-1234567.5");
        expectFmt(1000000, "1000000");
        checkSpeech("56+36", "五十六加三十六");
        if (Calc.numberToChinese("128").equals("一百二十八")) passed++;
        else { failed++; System.out.println("FAIL speech 128"); }
        if (Calc.numberToChinese("0.33333").equals("零点三三三三三")) passed++;
        else { failed++; System.out.println("FAIL speech decimal"); }

        Random rnd = new Random(42);
        for (int i = 0; i < 600; i++) {
            StringBuilder sb = new StringBuilder();
            double want = buildRandom(rnd, sb, 0);
            Calc.Result r = Calc.eval(sb.toString(), true);
            boolean ok = r.ok() && Math.abs(r.value - want) < 1e-6 * Math.max(1, Math.abs(want));
            if (ok) passed++;
            else { failed++; System.out.println("FAIL fuzz " + sb + " want=" + want
                    + " got=" + (r.ok() ? r.value : r.error)); }
        }



        // ---- 审查增补：隐式乘法/超大续算/格式化往返 ----
        expect("2π", true, 2 * Math.PI);
        expect("(2+1)(3+1)", true, 12);
        expect("2(3+4)", true, 14);
        expect("(9)2", true, 18);
        expect("50%%", true, 0.005);
        expect("√√16", true, 2);
        expect("sin30+cos60", true, 1.0);
        expect("tan45", true, 1.0);
        expect("1÷3×3", true, 1.0);
        expectError("√-9", true);
        expectError("0^-1", true);
        if (Calc.eval(Calc.formatPlain(1.5e15) + "+1", true).ok()) passed++; else { failed++; System.out.println("FAIL formatPlain huge roundtrip"); }
        if (!Calc.formatPlain(1.5e15).contains("e")) passed++; else { failed++; System.out.println("FAIL formatPlain scientific"); }
        if (Calc.formatPlain(0.000001).equals("0")) passed++; else { failed++; System.out.println("FAIL formatPlain tiny"); }

        // ---- 滑动手势判定 ----
        // 下滑隐藏键盘：不在列表内 / 列表已到顶
        expectGesture(100, 0, false, false, false, false, false, GestureLogic.ACT_HIDE_KB);
        expectGesture(100, 0, false, false, true, false, true, GestureLogic.ACT_HIDE_KB);
        // 列表还能向上滚时不接管（先滚列表）
        expectGesture(100, 0, false, false, true, true, true, GestureLogic.ACT_NONE);
        // 键盘已隐藏时下滑无动作
        expectGesture(100, 0, true, false, false, false, false, GestureLogic.ACT_NONE);
        // 上滑恢复键盘：不在列表内 / 列表已到底
        expectGesture(-100, 0, true, false, false, false, false, GestureLogic.ACT_SHOW_KB);
        expectGesture(-100, 0, true, false, true, true, false, GestureLogic.ACT_SHOW_KB);
        // 列表还能向下滚时不接管
        expectGesture(-100, 0, true, false, true, true, true, GestureLogic.ACT_NONE);
        // 键盘可见+存档展开+上滑到底收起存档
        expectGesture(-100, 0, false, true, true, true, false, GestureLogic.ACT_COLLAPSE_ARCHIVE);
        // 键盘可见+存档未展开上滑无动作
        expectGesture(-100, 0, false, false, false, false, false, GestureLogic.ACT_NONE);
        // 移动太小 / 横向为主不接管（按钮点按不受影响）
        expectGesture(10, 0, false, false, false, false, false, GestureLogic.ACT_NONE);
        expectGesture(60, 80, false, false, false, false, false, GestureLogic.ACT_NONE);
        expectGesture(-60, -80, true, false, false, false, false, GestureLogic.ACT_NONE);
        // 整个显示屏滑动：空白/当前区/顶部（列表外）不受列表滚动状态影响
        expectGesture(100, 0, false, false, false, true, true, GestureLogic.ACT_HIDE_KB);
        expectGesture(-100, 0, true, false, false, true, true, GestureLogic.ACT_SHOW_KB);
        expectGesture(-100, 0, false, true, false, true, true, GestureLogic.ACT_COLLAPSE_ARCHIVE);
        // ---- 语音音量映射 ----
        if (Calc.voiceVolumeFloat(0) == 0f) passed++; else { failed++; System.out.println("FAIL vol 0"); }
        if (Calc.voiceVolumeFloat(80) == 0.92f) passed++; else { failed++; System.out.println("FAIL vol 80"); }
        if (Calc.voiceVolumeFloat(100) == 0.92f) passed++; else { failed++; System.out.println("FAIL vol 100"); }
        if (Calc.voiceVolumeFloat(150) == 0.92f && Calc.voiceVolumeFloat(-5) == 0f) passed++; else { failed++; System.out.println("FAIL vol clamp"); }
        if (Calc.streamVolumeIndex(100, 15) == 15) passed++; else { failed++; System.out.println("FAIL stream max"); }
        if (Calc.streamVolumeIndex(0, 15) == 0) passed++; else { failed++; System.out.println("FAIL stream 0"); }
        if (Calc.streamVolumeIndex(80, 15) == 13) passed++; else { failed++; System.out.println("FAIL stream 80"); }
        if (Calc.streamVolumeIndex(1, 15) == 1) passed++; else { failed++; System.out.println("FAIL stream min audible"); }
        if (Calc.streamVolumeIndex(50, 0) == 0) passed++; else { failed++; System.out.println("FAIL stream no max"); }
        // 单一主控制：参数音量不随滑杆二次衰减（防双重衰减变小/拉满削波）
        if (Calc.voiceVolumeFloat(20) == Calc.voiceVolumeFloat(100)) passed++; else { failed++; System.out.println("FAIL vol single control"); }
        // 感知曲线中段更响：50% 应高于线性一半档位
        if (Calc.streamVolumeIndex(50, 15) == 9) passed++; else { failed++; System.out.println("FAIL stream curve 50"); }
        if (Calc.streamVolumeIndex(20, 15) >= 4) passed++; else { failed++; System.out.println("FAIL stream curve 20"); }
        // ---- 声音特效声波 ----
        if (Calc.voiceWavePhase(0, 0, 800) == 0f) passed++; else { failed++; System.out.println("FAIL wave phase 0"); }
        if (Math.abs(Calc.voiceWavePhase(400, 0, 800) - 0.5f) < 0.001f) passed++; else { failed++; System.out.println("FAIL wave phase half"); }
        if (Calc.voiceWavePhase(800, 0, 800) == 0f) passed++; else { failed++; System.out.println("FAIL wave phase wrap"); }
        if (Calc.voiceWavePhase(100, 1, 0) == 0f) passed++; else { failed++; System.out.println("FAIL wave phase bad cycle"); }
        if (Calc.voiceWaveRadiusFrac(0f, true) < Calc.voiceWaveRadiusFrac(1f, true)) passed++; else { failed++; System.out.println("FAIL wave expand"); }
        if (Calc.voiceWaveRadiusFrac(0f, false) > Calc.voiceWaveRadiusFrac(1f, false)) passed++; else { failed++; System.out.println("FAIL wave retract"); }
        // ---- 三星 TTS 引擎顺序 ----
        if (Calc.ttsEngineOrder("samsung", true, true).toString()
                .equals("[com.samsung.SMT, com.google.android.tts, ]")) passed++;
        else { failed++; System.out.println("FAIL tts order samsung"); }
        if (Calc.ttsEngineOrder("realme", true, true).toString()
                .equals("[com.google.android.tts, com.samsung.SMT, ]")) passed++;
        else { failed++; System.out.println("FAIL tts order other"); }
        if (Calc.ttsEngineOrder("SAMSUNG", false, true).toString()
                .equals("[com.google.android.tts, ]")) passed++;
        else { failed++; System.out.println("FAIL tts order no samsung engine"); }
        if (Calc.ttsEngineOrder(null, false, false).toString().equals("[]")
                || Calc.ttsEngineOrder(null, false, false).size() == 1) passed++;
        else { failed++; System.out.println("FAIL tts order default only"); }
        // ---- 连续跟手拖动：比例映射/吸附/接管判定 ----
        if (GestureLogic.fracForDrag(0f, 0f, 600f) == 0f) passed++; else { failed++; System.out.println("FAIL drag 0"); }
        if (Math.abs(GestureLogic.fracForDrag(0f, 300f, 600f) - 0.5f) < 0.001f) passed++; else { failed++; System.out.println("FAIL drag half 1:1"); }
        if (GestureLogic.fracForDrag(0f, 900f, 600f) == 1f) passed++; else { failed++; System.out.println("FAIL drag clamp full"); }
        if (GestureLogic.fracForDrag(1f, -300f, 600f) == 0.5f) passed++; else { failed++; System.out.println("FAIL drag up restore"); }
        if (GestureLogic.fracForDrag(0.5f, -900f, 600f) == 0f) passed++; else { failed++; System.out.println("FAIL drag clamp normal"); }
        if (GestureLogic.fracForDrag(0.5f, 100f, 0f) == 0.5f) passed++; else { failed++; System.out.println("FAIL drag no travel"); }
        if (GestureLogic.kbHeightForFrac(600, 0f) == 600 && GestureLogic.kbHeightForFrac(600, 0.5f) == 300
                && GestureLogic.kbHeightForFrac(600, 1f) == 0) passed++; else { failed++; System.out.println("FAIL kb height frac"); }
        if (GestureLogic.snapStage(0.2f, 0f) == 0f) passed++; else { failed++; System.out.println("FAIL snap near 0"); }
        if (GestureLogic.snapStage(0.3f, 0f) == 0.5f) passed++; else { failed++; System.out.println("FAIL snap near half"); }
        if (GestureLogic.snapStage(0.8f, 0f) == 1f) passed++; else { failed++; System.out.println("FAIL snap near full"); }
        if (GestureLogic.snapStage(0.1f, 1.5f) == 0.5f) passed++; else { failed++; System.out.println("FAIL snap fling down"); }
        if (GestureLogic.snapStage(0.9f, -1.5f) == 0.5f) passed++; else { failed++; System.out.println("FAIL snap fling up"); }
        if (GestureLogic.snapStage(1f, 1.5f) == 1f && GestureLogic.snapStage(0f, -1.5f) == 0f) passed++; else { failed++; System.out.println("FAIL snap fling ends"); }
        if (GestureLogic.canStartDrag(100, 0, 24, 0.5f, false, false, false, false)) passed++; else { failed++; System.out.println("FAIL can drag mid down"); }
        if (GestureLogic.canStartDrag(-100, 0, 24, 0.5f, false, false, false, false)) passed++; else { failed++; System.out.println("FAIL can drag mid up"); }
        if (!GestureLogic.canStartDrag(100, 0, 24, 1f, false, false, false, false)) passed++; else { failed++; System.out.println("FAIL cannot drag beyond full"); }
        if (!GestureLogic.canStartDrag(-100, 0, 24, 0f, false, false, false, false)) passed++; else { failed++; System.out.println("FAIL cannot drag above normal"); }
        if (GestureLogic.canStartDrag(-100, 0, 24, 0f, true, false, false, false)) passed++; else { failed++; System.out.println("FAIL archive up drag"); }
        if (!GestureLogic.canStartDrag(100, 0, 24, 0f, false, true, true, true)) passed++; else { failed++; System.out.println("FAIL list scroll first down"); }
        if (!GestureLogic.canStartDrag(-100, 0, 24, 1f, false, true, true, true)) passed++; else { failed++; System.out.println("FAIL list scroll first up"); }
        if (Math.abs(GestureLogic.archiveFracForDrag(-150f, 600f) - 0.25f) < 0.001f) passed++; else { failed++; System.out.println("FAIL archive frac"); }
        if (GestureLogic.archiveShouldCollapse(0.4f, 0f) && !GestureLogic.archiveShouldCollapse(0.2f, 0f)
                && GestureLogic.archiveShouldCollapse(0.1f, -1.5f)) passed++; else { failed++; System.out.println("FAIL archive collapse decision"); }

        // ---- 显示排版：半个空格 + 结果无千位逗号 ----
        checkSpaced("56+63", "56\u2009+\u200963");
        checkSpaced("56+63+653=1264", "56\u2009+\u200963\u2009+\u2009653\u2009=\u20091264");
        checkSpaced("-56+63", "-56\u2009+\u200963");
        checkSpaced("sin30+√9", "sin30\u2009+\u2009√9");
        checkSpaced("(56+63)×2", "(56\u2009+\u200963)\u2009×\u20092");
        checkSpaced("Ans+3", "Ans\u2009+\u20093");
        checkSpaced("2^-2", "2\u2009^\u2009-2");
        checkSpaced("1,264+5,376", "1264\u2009+\u20095376");
        // ---- 算式换行：数字组完整同行、放不下整组下移、行尾运算符 ----
        checkWrap(ExprWrap.spaced("56+63+653+63+63+56+65+63+96+23+63=1264"), 35,
                "56\u2009+\u200963\u2009+\u2009653\u2009+\u200963\u2009+\u200963\u2009+\u200956\u2009+\u2009"
                + "65\u2009+\n63\u2009+\u200996\u2009+\u200923\u2009+\u200963\u2009=\u20091264");
        checkWrap(ExprWrap.spaced("12345+67890+1"), 10, "12345\u2009+\n67890\u2009+\u20091");
        checkWrap(ExprWrap.spaced("56+56"), 5, "56\u2009+\n56");
        checkWrap(ExprWrap.spaced("sin30+cos60=1"), 8, "sin30\u2009+\ncos60\u2009=\n1");
        checkWrap(ExprWrap.spaced("√9+∛27"), 6, "√9\u2009+\n∛27");
        checkWrap(ExprWrap.spaced("1879×0.0025=4.6975"), 14, "1879\u2009×\n0.0025\u2009=\n4.6975");
        checkWrap(ExprWrap.spaced("(56+63)×2"), 8, "(56\u2009+\n63)\u2009×\u20092");
        checkWrap(ExprWrap.spaced("-56+63"), 5, "-56\u2009+\n63");
        checkWrap(ExprWrap.spaced("63+63=126"), 20, "63\u2009+\u200963\u2009=\u2009126");
        checkWrap(ExprWrap.spaced("100÷3-25×4"), 9, "100\u2009÷\u20093\u2009-\n25\u2009×\u20094");
        System.out.println("LogicTest: passed=" + passed + " failed=" + failed);
        if (failed > 0) System.exit(1);
    }

    static double buildRandom(Random rnd, StringBuilder sb, int depth) {
        if (depth > 3 || rnd.nextInt(3) == 0) {
            int v = rnd.nextInt(50) + 1;
            sb.append(v);
            return v;
        }
        sb.append('(');
        double a = buildRandom(rnd, sb, depth + 1);
        int op = rnd.nextInt(4);
        StringBuilder rhs = new StringBuilder();
        double b = buildRandom(rnd, rhs, depth + 1);
        if (op == 3 && b == 0) op = 0;
        sb.append("+-×÷".charAt(op));
        sb.append(rhs);
        sb.append(')');
        switch (op) {
            case 0: return a + b;
            case 1: return a - b;
            case 2: return a * b;
            default: return a / b;
        }
    }
}
