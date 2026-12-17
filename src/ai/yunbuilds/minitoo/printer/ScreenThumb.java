package ai.yunbuilds.minitoo.printer;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ImageView;

/**
 * 预览缩略图：宽度跟着卡片走，高度按 160×128 的 5:4 自动算，
 * 图片再也不会被拉扁。
 */
final class ScreenThumb extends ImageView {

    public ScreenThumb(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        // 宽度吃满卡片，高度按 160:128 算，比例恒为 1.25，绝不留白也绝不压扁
        int width = MeasureSpec.getSize(widthSpec);
        int height = Math.round(width * Screen.H / (float) Screen.W);
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }
}
