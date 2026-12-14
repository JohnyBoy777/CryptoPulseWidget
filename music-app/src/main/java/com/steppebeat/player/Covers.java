package com.steppebeat.player;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/** Работа с картинками обложек: чтение, поворот по EXIF, сжатие, заглушки. */
final class Covers {
    private static final String TAG = "Covers";

    private Covers() {
    }

    static File dir(Context ctx) {
        File d = new File(ctx.getApplicationContext().getFilesDir(), "covers");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    private static String newName(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "") + ".jpg";
    }

    /** Картинка из галереи → файл своей обложки. Возвращает имя файла или null. */
    static String saveFromUri(Context ctx, Uri uri) {
        try {
            Bitmap b = decodeUri(ctx, uri, 1024);
            return saveBitmap(ctx, b, "c_");
        } catch (Exception e) {
            Log.w(TAG, "cannot read picked image", e);
            return null;
        }
    }

    /** Фото с камеры (временный файл) → файл своей обложки. */
    static String saveFromFile(Context ctx, File file) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            if (o.outWidth <= 0 || o.outHeight <= 0) {
                return null;
            }
            o.inSampleSize = sampleSize(o.outWidth, o.outHeight, 1024);
            o.inJustDecodeBounds = false;
            Bitmap b = BitmapFactory.decodeFile(file.getAbsolutePath(), o);
            if (b == null) {
                return null;
            }
            int orientation = ExifInterface.ORIENTATION_NORMAL;
            try {
                ExifInterface exif = new ExifInterface(file.getAbsolutePath());
                orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            } catch (IOException ignored) {
                // без поворота
            }
            b = limit(rotate(b, orientation), 1024);
            return saveBitmap(ctx, b, "c_");
        } catch (Exception e) {
            Log.w(TAG, "cannot read camera photo", e);
            return null;
        }
    }

    /** Картинка, найденная внутри аудиофайла → файл обложки из тегов. */
    static String saveEmbedded(Context ctx, byte[] data) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) {
                return null;
            }
            o.inSampleSize = sampleSize(o.outWidth, o.outHeight, 512);
            o.inJustDecodeBounds = false;
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (b == null) {
                return null;
            }
            return saveBitmap(ctx, limit(b, 512), "a_");
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap decodeUri(Context ctx, Uri uri, int maxSide) throws IOException {
        ContentResolver cr = ctx.getContentResolver();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = cr.openInputStream(uri);
        if (in == null) {
            throw new IOException("no stream");
        }
        try {
            BitmapFactory.decodeStream(in, null, o);
        } finally {
            in.close();
        }
        if (o.outWidth <= 0 || o.outHeight <= 0) {
            throw new IOException("not an image");
        }
        o.inSampleSize = sampleSize(o.outWidth, o.outHeight, maxSide);
        o.inJustDecodeBounds = false;
        in = cr.openInputStream(uri);
        if (in == null) {
            throw new IOException("no stream");
        }
        Bitmap b;
        try {
            b = BitmapFactory.decodeStream(in, null, o);
        } finally {
            in.close();
        }
        if (b == null) {
            throw new IOException("cannot decode");
        }
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        InputStream exifIn = null;
        try {
            exifIn = cr.openInputStream(uri);
            if (exifIn != null) {
                ExifInterface exif = new ExifInterface(exifIn);
                orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            }
        } catch (Exception ignored) {
            // без поворота
        } finally {
            if (exifIn != null) {
                try {
                    exifIn.close();
                } catch (IOException ignored) {
                    // ничего
                }
            }
        }
        return limit(rotate(b, orientation), maxSide);
    }

    private static Bitmap rotate(Bitmap b, int orientation) {
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.postRotate(90);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.postRotate(180);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.postRotate(270);
                break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.postScale(1, -1);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.postRotate(90);
                m.postScale(-1, 1);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.postRotate(270);
                m.postScale(-1, 1);
                break;
            default:
                return b;
        }
        try {
            Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            if (r != b) {
                b.recycle();
            }
            return r;
        } catch (OutOfMemoryError e) {
            return b;
        }
    }

    /** Уменьшает картинку, если её длинная сторона больше maxSide. */
    private static Bitmap limit(Bitmap b, int maxSide) {
        int w = b.getWidth();
        int h = b.getHeight();
        int longest = Math.max(w, h);
        if (longest <= maxSide) {
            return b;
        }
        float k = maxSide / (float) longest;
        Bitmap r = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)), true);
        if (r != b) {
            b.recycle();
        }
        return r;
    }

    private static String saveBitmap(Context ctx, Bitmap b, String prefix) {
        File dir = dir(ctx);
        String name = newName(prefix);
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(new File(dir, name));
            b.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.flush();
            return name;
        } catch (IOException e) {
            return null;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {
                    // ничего
                }
            }
        }
    }

    static int sampleSize(int w, int h, int req) {
        int s = 1;
        int smaller = Math.min(w, h);
        while (smaller / (s * 2) >= req) {
            s *= 2;
        }
        return s;
    }

    /** Читает файл картинки так, чтобы меньшая сторона была не меньше reqSize. */
    static Bitmap decodeFile(String path, int reqSize) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) {
                return null;
            }
            o.inSampleSize = sampleSize(o.outWidth, o.outHeight, reqSize);
            o.inJustDecodeBounds = false;
            return BitmapFactory.decodeFile(path, o);
        } catch (Throwable e) {
            return null;
        }
    }

    /** Цветная заглушка с нотой: цвет зависит от seed, поэтому у разных треков разные. */
    static Bitmap placeholder(Context ctx, String seed, int size) {
        int h = seed == null ? 0 : seed.hashCode();
        float hue = Math.abs(h % 360);
        int c1 = Color.HSVToColor(new float[]{hue, 0.55f, 0.62f});
        int c2 = Color.HSVToColor(new float[]{(hue + 50f) % 360f, 0.65f, 0.30f});
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, size, size, c1, c2, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, size, size, p);
        Drawable note = ctx.getDrawable(R.drawable.ic_note);
        if (note != null) {
            note = note.mutate();
            int pad = size * 28 / 100;
            note.setBounds(pad, pad, size - pad, size - pad);
            note.setTint(0xB3FFFFFF);
            note.draw(c);
        }
        return b;
    }

    /** Средний цвет картинки, чуть подтянутый по насыщенности: для подсветки на экране плеера. */
    static int glowColor(Bitmap b) {
        if (b == null) {
            return 0xFF6A3FE0;
        }
        Bitmap s = Bitmap.createScaledBitmap(b, 16, 16, true);
        long r = 0;
        long g = 0;
        long bl = 0;
        int n = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int px = s.getPixel(x, y);
                r += Color.red(px);
                g += Color.green(px);
                bl += Color.blue(px);
                n++;
            }
        }
        if (s != b) {
            s.recycle();
        }
        int avg = Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n));
        float[] hsv = new float[3];
        Color.colorToHSV(avg, hsv);
        hsv[1] = Math.max(hsv[1], 0.45f);
        hsv[2] = Math.max(Math.min(hsv[2], 0.85f), 0.45f);
        return Color.HSVToColor(hsv);
    }
}
