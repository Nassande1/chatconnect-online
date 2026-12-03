package ug.futubiz.chatdemo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Original vector-style marks drawn locally; no external artwork or Talkroom branding. */
public final class ShapeMarkView extends View {
    public static final int SPEECH = 0, LIGHTNING = 1, DOLLAR = 2, PROFILE = 3;
    private int kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int green = 0xFF16A765;
    private final int pale = 0xFFE8F6EE;

    public ShapeMarkView(Context context, int kind) { super(context); this.kind = kind; }
    public void setKind(int kind) { this.kind = kind; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float side = Math.min(w, h) * 0.82f;
        canvas.save();
        canvas.translate((w-side)/2f, (h-side)/2f);
        canvas.scale(side/100f, side/100f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(pale);
        canvas.drawCircle(50, 50, 49, paint);
        paint.setColor(green);
        if (kind == SPEECH) {
            Path bubble = new Path();
            bubble.moveTo(22, 29); bubble.quadTo(22, 20, 32, 20); bubble.lineTo(70,20);
            bubble.quadTo(80,20,80,30); bubble.lineTo(80,62); bubble.quadTo(80,72,70,72);
            bubble.lineTo(49,72); bubble.lineTo(34,84); bubble.lineTo(36,72);
            bubble.quadTo(22,72,22,62); bubble.close();
            canvas.drawPath(bubble, paint);
            paint.setColor(0xFFFFFFFF); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(4); paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(38,46,38,53,paint); canvas.drawLine(50,38,50,61,paint); canvas.drawLine(62,43,62,56,paint);
        } else if (kind == LIGHTNING) {
            Path bolt = new Path();
            bolt.moveTo(56,13); bolt.lineTo(31,54); bolt.lineTo(47,54); bolt.lineTo(41,86);
            bolt.lineTo(70,43); bolt.lineTo(53,43); bolt.close();
            canvas.drawPath(bolt, paint);
        } else if (kind == DOLLAR) {
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(8); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
            Path dollar = new Path(); dollar.moveTo(68,31); dollar.cubicTo(60,20,37,20,33,34); dollar.cubicTo(28,49,69,47,67,65); dollar.cubicTo(65,82,42,84,30,70);
            canvas.drawPath(dollar, paint); canvas.drawLine(50,17,50,84,paint);
        } else {
            paint.setStyle(Paint.Style.FILL); canvas.drawCircle(50,37,15,paint);
            canvas.drawRoundRect(24,56,76,82,20,20,paint);
        }
        canvas.restore();
    }
}
