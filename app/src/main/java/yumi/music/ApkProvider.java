package yumi.music;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 安装包内容提供者。
 *
 * Android 7.0 起禁止把 file:// 的私有文件交给别的应用（FileUriExposedException，
 * 表现就是点「立即更新」后应用直接闪退）。这里用 content:// 把更新包交给系统安装器，
 * 只暴露应用自己的更新目录下、以 .apk 结尾的文件，且不导出（靠 grantUriPermission 临时授权）。
 */
public class ApkProvider extends ContentProvider {

    public static final String AUTHORITY = BuildConfig.APPLICATION_ID + ".apk";

    public static Uri uriFor(File apk) {
        return Uri.parse("content://" + AUTHORITY + "/" + Uri.encode(apk.getName()));
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    /** 只在应用私有目录里找同名 .apk，杜绝路径穿越 */
    private File resolve(String name) throws FileNotFoundException {
        if (name == null || name.length() == 0) throw new FileNotFoundException("empty");
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.contains("..")) {
            throw new FileNotFoundException(name);
        }
        if (!name.toLowerCase().endsWith(".apk")) throw new FileNotFoundException(name);
        if (getContext() == null) throw new FileNotFoundException(name);
        File[] dirs = {getContext().getExternalFilesDir(null), getContext().getFilesDir()};
        for (int i = 0; i < dirs.length; i++) {
            if (dirs[i] == null) continue;
            File f = new File(dirs[i], name);
            if (f.exists() && f.isFile()) return f;
        }
        throw new FileNotFoundException(name);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri.getLastPathSegment());
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        // v266：部分 ROM（vivo/OPPO/小米）的系统安装器在打开 content:// 之前，
        // 会先查 _display_name / _size；这里返回 null 会被当成“文件不存在”，
        // 表现为点击更新后安装器被调起、但立刻提示无法安装。
        try {
            File f = resolve(uri.getLastPathSegment());
            if (projection == null || projection.length == 0) {
                projection = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
            }
            MatrixCursor c = new MatrixCursor(projection, 1);
            Object[] row = new Object[projection.length];
            for (int i = 0; i < projection.length; i++) {
                String col = projection[i];
                if (OpenableColumns.DISPLAY_NAME.equals(col) || "_display_name".equals(col)) {
                    row[i] = f.getName();
                } else if (OpenableColumns.SIZE.equals(col) || "_size".equals(col)) {
                    row[i] = Long.valueOf(f.length());
                } else {
                    row[i] = null;
                }
            }
            c.addRow(row);
            return c;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
