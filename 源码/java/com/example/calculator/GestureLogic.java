package com.example.calculator;

/** 滑动手势纯逻辑判定（无安卓依赖，可单元测试）。dy>0 手指向下，dy<0 手指向上。
 *  连续跟手拖动：expandFrac 0=正常（键盘全显），0.5=扩大档，1=全屏（键盘隐藏只剩把手）。
 *  手指移动多少像素，显示屏底边就移动多少像素（1:1 跟手）。 */
final class GestureLogic {
    static final int ACT_NONE = 0, ACT_HIDE_KB = 1, ACT_SHOW_KB = 2, ACT_COLLAPSE_ARCHIVE = 3;
    static final float[] STAGES = {0f, 0.5f, 1f};

    private GestureLogic() {}

    static int swipeAction(float dy, float dx, float slop, boolean kbHidden,
                           boolean archiveOpen, boolean inScroll,
                           boolean canScrollUp, boolean canScrollDown) {
        if (Math.abs(dy) < slop) return ACT_NONE;
        if (Math.abs(dy) < Math.abs(dx) * 1.5f) return ACT_NONE; // 横向为主不接管
        if (dy > 0) { // 下滑：放大显示屏、隐藏键盘
            if (kbHidden) return ACT_NONE;
            if (inScroll && canScrollUp) return ACT_NONE; // 列表先滚到顶
            return ACT_HIDE_KB;
        } else { // 上滑：恢复键盘 / 收起存档
            if (inScroll && canScrollDown) return ACT_NONE; // 列表先滚到底
            if (kbHidden) return ACT_SHOW_KB;
            if (archiveOpen) return ACT_COLLAPSE_ARCHIVE;
            return ACT_NONE;
        }
    }

    /** 连续拖动是否可接管：下滑需未全屏；上滑需已扩大或存档展开；列表内先滚到边缘。 */
    static boolean canStartDrag(float dy, float dx, float slop, float expandFrac,
                                boolean archiveOpen, boolean inScroll,
                                boolean canScrollUp, boolean canScrollDown) {
        if (Math.abs(dy) < slop) return false;
        if (Math.abs(dy) < Math.abs(dx) * 1.5f) return false;
        if (dy > 0) {
            if (expandFrac >= 1f) return false;
            if (inScroll && canScrollUp) return false;
            return true;
        } else {
            if (expandFrac <= 0f && !archiveOpen) return false;
            if (inScroll && canScrollDown) return false;
            return true;
        }
    }

    static float clampFrac(float f) {
        return f < 0f ? 0f : f > 1f ? 1f : f;
    }

    /** 跟手映射：dy 为扣掉接管阈值后的有效位移，travel 为键盘区正常高度（像素）。
     *  dy == travel 时正好从正常拖到全屏，显示屏底边与手指 1:1 移动。 */
    static float fracForDrag(float startFrac, float dy, float travel) {
        if (travel <= 0f) return clampFrac(startFrac);
        return clampFrac(startFrac + dy / travel);
    }

    /** 存档收起跟手映射：上滑 dy<0，g 0=存档全展，1=完全收起。 */
    static float archiveFracForDrag(float dy, float travel) {
        if (travel <= 0f) return 0f;
        return clampFrac(-dy / travel);
    }

    static int kbHeightForFrac(int normalHeight, float frac) {
        if (normalHeight <= 0) return 0;
        return Math.round(normalHeight * (1f - clampFrac(frac)));
    }

    /** 松手吸附档位：快速甩动去相邻档，慢拖去最近档（0 / 0.5 / 1）。
     *  velocityPxPerMs >0 手指向下甩，<0 向上甩。 */
    static float snapStage(float frac, float velocityPxPerMs) {
        float f = clampFrac(frac);
        if (velocityPxPerMs > 0.8f) { // 下甩：去比当前大的下一档
            for (float s : STAGES) if (s > f + 0.01f) return s;
            return 1f;
        }
        if (velocityPxPerMs < -0.8f) { // 上甩：去比当前小的上一档
            for (int i = STAGES.length - 1; i >= 0; i--)
                if (STAGES[i] < f - 0.01f) return STAGES[i];
            return 0f;
        }
        float best = STAGES[0];
        for (float s : STAGES) if (Math.abs(s - f) < Math.abs(best - f)) best = s;
        return best;
    }

    /** 存档松手判定：收起进度过 35% 或快速上甩则收起，否则弹回展开。 */
    static boolean archiveShouldCollapse(float g, float velocityPxPerMs) {
        return g > 0.35f || velocityPxPerMs < -0.8f;
    }
}
