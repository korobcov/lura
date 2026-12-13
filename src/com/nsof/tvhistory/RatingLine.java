package com.nsof.tvhistory;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;

/** The shared title metadata line, including the rating logos used by both detail views. */
final class RatingLine {

    private RatingLine() {}

    static CharSequence make(Context context, String year, String kind, int season, int episode,
                             String appName, double rating, String ratings) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (year != null) sb.append(year);
        if (kind != null) { sep(sb); sb.append(kind); }
        if (season > 0 && episode > 0) {
            sep(sb); sb.append(T.seasonEpisode(season, episode));
        }
        if (appName != null) {
            sep(sb);
            sb.append(appName);
        }
        if (rating > 0) {
            sep(sb);
            appendRating(context, sb, R.drawable.ic_tmdb,
                    String.format(java.util.Locale.ROOT, "%.1f", rating));
        }
        if (ratings != null && !ratings.isEmpty()) {
            for (String part : ratings.split("\\|")) {
                int at = part.indexOf('=');
                if (at <= 0) continue;
                String source = part.substring(0, at);
                String value = part.substring(at + 1);
                int iconRes = "imdb".equals(source) ? R.drawable.ic_imdb
                        : "rt".equals(source) ? R.drawable.ic_rt
                        : "meta".equals(source) ? R.drawable.ic_mc : 0;
                if (iconRes == 0) continue;
                sep(sb);
                appendRating(context, sb, iconRes, value);
            }
        }
        return sb;
    }

    private static void appendRating(Context context, SpannableStringBuilder sb, int iconRes, String value) {
        Drawable logo = null;
        try {
            logo = context.getResources().getDrawable(iconRes);
        } catch (Throwable ignored) {
        }
        if (logo == null) {
            sb.append(value);
            return;
        }
        int size = dp(context, 22);
        Bitmap bmp = toBitmap(logo, size);
        if (bmp == null) {
            sb.append(value);
            return;
        }
        int at = sb.length();
        sb.append("\uFFFC");
        sb.setSpan(new ImageSpan(context, bmp, ImageSpan.ALIGN_CENTER), at, at + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(" ").append(value);
    }

    private static void sep(SpannableStringBuilder sb) {
        if (sb.length() > 0) sb.append("  •  ");
    }

    private static Bitmap toBitmap(Drawable drawable, int size) {
        try {
            int w = drawable.getIntrinsicWidth();
            int h = drawable.getIntrinsicHeight();
            int bw = size;
            int bh = size;
            if (w > 0 && h > 0) {
                if (w >= h) bh = Math.max(1, Math.round((float) size * h / w));
                else bw = Math.max(1, Math.round((float) size * w / h));
            }
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            drawable.setBounds(0, 0, bw, bh);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
