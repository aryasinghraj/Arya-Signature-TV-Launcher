package com.gathin.tvhome;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Draws the refined translucent Apple tvOS Liquid Glass floating dock behind the first (dock) row.
 * Lets wallpaper colors and cosmic details show softly through while keeping app icons sharp,
 * plus subtle pagination dots and a minimal down chevron hinting at more apps below.
 */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mist = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotActive = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotDim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chevron = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path chevronPath = new Path();
    private final RectF rect = new RectF();

    private final float namesRoom;
    private final boolean lightGlass;
    private final boolean evenPadding;
    private float shaderTop = Float.NaN, shaderBottom = Float.NaN;
    private final boolean bandVisible;
    private final boolean singleRow;
    private final boolean bandAll;

    DockDecoration(int dockSize, float density, boolean translucent, boolean names, int opacity, boolean lightGlass,
                   boolean evenPadding, boolean bandVisible, boolean singleRow, boolean bandAll) {
        this.dockSize = dockSize;
        this.singleRow = singleRow;
        this.bandAll = singleRow && bandAll;
        this.density = density;
        this.namesRoom = names ? 22 * density : 0;
        this.lightGlass = lightGlass;
        this.evenPadding = evenPadding;
        this.bandVisible = bandVisible;
        // Translucent base tint so golden/bright wallpaper details soften gently instead of boxing out.
        int baseAlpha = lightGlass ? 0x24 : Math.max(0x18, Math.min(0x8C, Math.round(opacity * 1.4f)));
        band.setColor((baseAlpha << 24) | 0x10131C);
        mist.setColor(0x160B0E17);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.1f * density);
        edge.setColor(lightGlass ? 0x4DFFFFFF : translucent ? 0x2EFFFFFF : 0x26FFFFFF);
        topHighlight.setStyle(Paint.Style.STROKE);
        topHighlight.setStrokeWidth(1.2f * density);
        topHighlight.setColor(0x66FFFFFF);
        dotActive.setColor(0xCCFFFFFF);
        dotDim.setColor(0x4DFFFFFF);
        chevron.setStyle(Paint.Style.STROKE);
        chevron.setStrokeWidth(1.8f * density);
        chevron.setStrokeCap(Paint.Cap.ROUND);
        chevron.setStrokeJoin(Paint.Join.ROUND);
        chevron.setColor(0x66FFFFFF);
    }

    static float radiusPx(float tileRadiusPx, float paddingPx) {
        return tileRadiusPx + paddingPx;
    }

    static float evenPaddingPx(int innerWidthPx, int columns, int tileWidthPx, float roomPx) {
        float gap = columns > 0 ? innerWidthPx / (float) columns - tileWidthPx : 0f;
        return Math.max(0f, Math.min(gap, roomPx));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0 && (singleRow || pos < dockSize)) {
            outRect.top = (int) (6 * density);
            outRect.bottom = (int) (18 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!bandVisible) return;
        boolean any = false;
        int cardWidth = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || (!bandAll && pos >= dockSize)) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float r = l + card.getWidth();
            float b = t + card.getHeight();
            cardWidth = card.getWidth();
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        float pad = 14 * density;
        float sidePad = 22 * density;
        float side = Math.max(0f, Math.min(sidePad, Math.min(rect.left, parent.getWidth() - rect.right) - density));
        float radius = AppAdapter.cornerRadius(cardWidth, density);
        if (evenPadding) {
            int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            float room = (singleRow ? rect.top : Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) - density;
            float even = evenPaddingPx(inner, dockSize, cardWidth, room);
            rect.inset(-even, -even);
            radius = radiusPx(radius, even);
        } else {
            rect.inset(singleRow ? -sidePad : -side, -pad);
            radius = 26 * density;
        }
        if (singleRow) {
            rect.left = Math.max(rect.left, density);
            rect.right = Math.min(rect.right, parent.getWidth() - density);
        }
        rect.bottom += namesRoom + (6f * density);

        // Soft ultra-translucent Liquid Glass vertical sheen (never solid or opaque).
        if (lightGlass && (rect.top != shaderTop || rect.bottom != shaderBottom)) {
            band.setShader(new LinearGradient(
                    0, rect.top, 0, rect.bottom,
                    new int[]{0x2EFFFFFF, 0x16FFFFFF, 0x0E0E131D, 0x1AFFFFFF},
                    new float[]{0f, 0.35f, 0.78f, 1f},
                    Shader.TileMode.CLAMP));
            edge.setColor(0x52FFFFFF);
            shaderTop = rect.top;
            shaderBottom = rect.bottom;
        }

        // Subtle cool frost layer + luminous translucent glass gradient + hairline rim
        c.drawRoundRect(rect, radius, radius, mist);
        c.drawRoundRect(rect, radius, radius, band);
        c.drawRoundRect(rect, radius, radius, edge);

        // Delicate specular highlight along top straight edge
        float insetX = Math.min(radius, rect.width() * 0.25f);
        c.drawLine(rect.left + insetX, rect.top + 0.6f * density,
                rect.right - insetX, rect.top + 0.6f * density, topHighlight);

        // Subtle reference-inspired pagination dots + tiny chevron if more apps sit below the dock
        int totalItems = parent.getAdapter() != null ? parent.getAdapter().getItemCount() : 0;
        if (!singleRow && totalItems > dockSize) {
            float cx = rect.centerX();
            float dotY = rect.bottom - 7.5f * density;
            float dotR = 2.4f * density;
            c.drawCircle(cx - 5f * density, dotY, dotR, dotActive);
            c.drawCircle(cx + 5f * density, dotY, dotR, dotDim);

            float chY = rect.bottom + 9f * density;
            if (chY + 6f * density < parent.getHeight()) {
                chevronPath.reset();
                chevronPath.moveTo(cx - 8f * density, chY - 3f * density);
                chevronPath.lineTo(cx, chY + 2.5f * density);
                chevronPath.lineTo(cx + 8f * density, chY - 3f * density);
                c.drawPath(chevronPath, chevron);
            }
        }
    }
}
