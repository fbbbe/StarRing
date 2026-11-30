package com.example.starring;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

/**
 * activity_galaxy.xml의 galaxyBackground ImageView에 설정된 기존 PNG를
 * 그대로 사용하여 패럴랙스(느린 드래그/약한 줌) 배경을 그린다.
 * MIRROR 타일링으로 이미지의 끝 부분도 자연스럽게 연결한다.
 */
public class GalaxyParallaxBackgroundView extends View {

    // 아래 두 숫자만 바꾸면 배경 이동 강도와 확대 강도를 조절할 수 있다.
    // 천체 이동이 100px일 때 배경은 18px만 이동.
    private static final float BACKGROUND_DRAG = 0.18f;
    // 2배 줌 시 배경 약 1.12배 확대(천체는 2배).
    private static final float BACKGROUND_ZOOM_POWER = 0.16f;

    private final Bitmap bitmap;
    private final BitmapShader shader;
    private final Paint paint = new Paint(
            Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Matrix matrix = new Matrix();
    private final ImageView.ScaleType sourceScaleType;
    private final Matrix sourceImageMatrix;

    private float cameraX;
    private float cameraY;
    private float cameraZoom = 1f;

    /** 기존 배경 ImageView를 제거하기 전에 전달해야 한다. */
    public GalaxyParallaxBackgroundView(Context context, ImageView originalImage) {
        super(context);
        if (originalImage == null) {
            throw new IllegalArgumentException("원본 배경 ImageView가 없습니다.");
        }

        Drawable drawable = originalImage.getDrawable();
        if (drawable == null) drawable = originalImage.getBackground();
        if (drawable == null) {
            throw new IllegalArgumentException("기존 배경 PNG를 찾지 못했습니다.");
        }

        bitmap = bitmapOf(drawable);
        sourceScaleType = originalImage.getScaleType();
        sourceImageMatrix = new Matrix(originalImage.getImageMatrix());
        shader = new BitmapShader(bitmap,
                Shader.TileMode.MIRROR, Shader.TileMode.MIRROR);
        paint.setShader(shader);
        paint.setAlpha(originalImage.getImageAlpha());
        paint.setColorFilter(originalImage.getColorFilter());
        setWillNotDraw(false);
    }

    /** GalaxyView에서 화면 이동/핀치 줌이 변경되면 호출. */
    public void setCamera(float offsetX, float offsetY, float zoom) {
        if (cameraX == offsetX && cameraY == offsetY && cameraZoom == zoom) {
            return;
        }
        cameraX = offsetX;
        cameraY = offsetY;
        cameraZoom = Math.max(0.1f, zoom);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || bitmap.isRecycled()) return;

        float bw = bitmap.getWidth();
        float bh = bitmap.getHeight();
        float sx;
        float sy;
        float tx;
        float ty;
        float cover = Math.max(w / bw, h / bh);
        float contain = Math.min(w / bw, h / bh);

        // 기존 ImageView가 사용하던 스케일 방식과 같은 최초 배치.
        if (sourceScaleType == ImageView.ScaleType.FIT_XY) {
            sx = w / bw;
            sy = h / bh;
            tx = 0f;
            ty = 0f;
        } else if (sourceScaleType == ImageView.ScaleType.MATRIX) {
            matrix.set(sourceImageMatrix);
            float strength = (float) Math.pow(cameraZoom, BACKGROUND_ZOOM_POWER);
            matrix.postScale(strength, strength, w * 0.5f, h * 0.5f);
            matrix.postTranslate(cameraX * BACKGROUND_DRAG,
                    cameraY * BACKGROUND_DRAG);
            shader.setLocalMatrix(matrix);
            canvas.drawRect(0, 0, w, h, paint);
            return;
        } else {
            float scale;
            if (sourceScaleType == ImageView.ScaleType.CENTER) {
                scale = 1f;
            } else if (sourceScaleType == ImageView.ScaleType.CENTER_INSIDE) {
                scale = Math.min(1f, contain);
            } else if (sourceScaleType == ImageView.ScaleType.FIT_CENTER
                    || sourceScaleType == ImageView.ScaleType.FIT_START
                    || sourceScaleType == ImageView.ScaleType.FIT_END) {
                scale = contain;
            } else {
                // CENTER_CROP 및 기본값
                scale = cover;
            }

            sx = scale;
            sy = scale;
            tx = (w - bw * sx) * 0.5f;
            ty = (h - bh * sy) * 0.5f;
            if (sourceScaleType == ImageView.ScaleType.FIT_START) {
                tx = 0f;
                ty = 0f;
            } else if (sourceScaleType == ImageView.ScaleType.FIT_END) {
                tx = w - bw * sx;
                ty = h - bh * sy;
            }
        }

        // 배경은 기존 PNG의 디자인을 그대로 사용하고 이동/확대만 느리게 적용.
        float strength = (float) Math.pow(cameraZoom, BACKGROUND_ZOOM_POWER);
        float finalScaleX = sx * strength;
        float finalScaleY = sy * strength;
        float positionX = tx + (bw * sx * (1f - strength) * 0.5f)
                + cameraX * BACKGROUND_DRAG;
        float positionY = ty + (bh * sy * (1f - strength) * 0.5f)
                + cameraY * BACKGROUND_DRAG;

        matrix.reset();
        matrix.setScale(finalScaleX, finalScaleY);
        matrix.postTranslate(positionX, positionY);
        shader.setLocalMatrix(matrix);

        // MIRROR: PNG의 끝에서 반전된 이미지로 이어져 빈 공간/끊긴 선이 없다.
        canvas.drawRect(0f, 0f, w, h, paint);
    }

    /** BitmapDrawable이면 원본 PNG 픽셀을 그대로 재사용한다. */
    private static Bitmap bitmapOf(Drawable drawable) {
        if (drawable instanceof BitmapDrawable) {
            Bitmap result = ((BitmapDrawable) drawable).getBitmap();
            if (result != null && !result.isRecycled()) return result;
        }

        // PNG가 래핑된 Drawable이어도 동일한 화면을 비트맵으로 한 번만 렌더링.
        int width = Math.max(1, drawable.getIntrinsicWidth());
        int height = Math.max(1, drawable.getIntrinsicHeight());
        float shrink = Math.min(1f, 2048f / Math.max(width, height));
        int outW = Math.max(1, Math.round(width * shrink));
        int outH = Math.max(1, Math.round(height * shrink));

        Bitmap result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        Canvas offscreen = new Canvas(result);
        Rect oldBounds = new Rect(drawable.getBounds());
        drawable.setBounds(0, 0, outW, outH);
        drawable.draw(offscreen);
        drawable.setBounds(oldBounds);
        return result;
    }
}
