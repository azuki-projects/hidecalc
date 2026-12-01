package com.calculator.nijigger;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import androidx.core.content.FileProvider;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

public class MainActivity extends Activity {
    private static final int PICK_FILE = 10;
    private static final int CREATE_RESTORE = 11;
    private static final String PREFS = "calc_secure_settings";
    private static final String KEY_ALIAS = "calculator_pro_max_vault_key";
    private LinearLayout root;
    private TextView expressionView;
    private TextView resultView;
    private String expression = "";
    private File pendingRestore;
    private String pendingRestoreName = "restored-file";
    private String pendingRestoreMime = "application/octet-stream";
    private File pendingExternalPreview;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16, 21, 18));
        getWindow().setNavigationBarColor(Color.rgb(16, 21, 18));
        showCalculator();
        if (!getPreferences(0).contains("pin_hash")) {
            root.post(this::showCreatePinDialog);
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private void baseScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(18));
        root.setBackgroundColor(Color.rgb(16, 21, 18));
        setContentView(root);
    }

    private void showCalculator() {
        baseScreen();

        TextView brand = text("CALCULATOR PRO MAX", 13, Color.rgb(57, 217, 138));
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(0.12f);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, new LinearLayout.LayoutParams(-1, dp(42)));

        LinearLayout display = new LinearLayout(this);
        display.setOrientation(LinearLayout.VERTICAL);
        display.setGravity(Gravity.BOTTOM | Gravity.END);
        display.setPadding(dp(18), dp(16), dp(18), dp(18));
        display.setBackground(shape(Color.rgb(27, 37, 31), 22));
        LinearLayout.LayoutParams displayParams = new LinearLayout.LayoutParams(-1, 0, 1.15f);
        displayParams.setMargins(0, dp(10), 0, dp(18));
        root.addView(display, displayParams);

        expressionView = text(expression.isEmpty() ? "0" : expression, 30, Color.WHITE);
        expressionView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        expressionView.setMaxLines(2);
        display.addView(expressionView, new LinearLayout.LayoutParams(-1, 0, 1));

        resultView = text("Ready", 17, Color.rgb(150, 170, 158));
        resultView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        display.addView(resultView);

        String[][] keys = {
                {"AC", "DEL", "%", "÷"},
                {"7", "8", "9", "×"},
                {"4", "5", "6", "−"},
                {"1", "2", "3", "+"},
                {"±", "0", ".", "="}
        };
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        grid.setRowCount(5);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 2.25f));

        for (String[] row : keys) {
            for (String key : row) {
                Button b = new Button(this);
                b.setText(key);
                b.setTextSize(20);
                b.setAllCaps(false);
                b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                int bg = Color.rgb(35, 47, 40);
                int fg = Color.rgb(238, 246, 240);
                if (key.equals("=")) {
                    bg = Color.rgb(57, 217, 138);
                    fg = Color.rgb(10, 25, 16);
                } else if ("÷×−+%".contains(key) || key.equals("AC") || key.equals("DEL")) {
                    bg = Color.rgb(47, 72, 57);
                    fg = Color.rgb(117, 239, 174);
                }
                b.setTextColor(fg);
                b.setBackground(shape(bg, 18));
                b.setPadding(0, 0, 0, 0);
                GridLayout.LayoutParams p = new GridLayout.LayoutParams();
                p.width = 0;
                p.height = 0;
                p.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                p.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
                p.setMargins(dp(4), dp(4), dp(4), dp(4));
                grid.addView(b, p);
                b.setOnClickListener(v -> onCalculatorKey(key));
            }
        }
    }

    private void onCalculatorKey(String key) {
        if (key.equals("AC")) {
            expression = "";
            resultView.setText("Ready");
        } else if (key.equals("DEL")) {
            if (!expression.isEmpty()) expression = expression.substring(0, expression.length() - 1);
        } else if (key.equals("=")) {
            calculateOrUnlock();
            return;
        } else if (key.equals("±")) {
            if (!expression.isEmpty()) expression = expression.startsWith("-")
                    ? expression.substring(1) : "-" + expression;
        } else {
            String value = key.equals("÷") ? "/" : key.equals("×") ? "*" : key.equals("−") ? "-" : key;
            expression += value;
        }
        expressionView.setText(expression.isEmpty() ? "0" : expression);
    }

    private void calculateOrUnlock() {
        String raw = expression.trim();
        if (raw.matches("[0-9]{6}") && verifyPin(raw)) {
            expression = "";
            showVault();
            return;
        }
        try {
            double value = new CalculatorParser(raw).parse();
            if (Double.isNaN(value) || Double.isInfinite(value)) throw new IllegalArgumentException();
            String output;
            if (Math.abs(value - Math.rint(value)) < 0.0000000001 && Math.abs(value) < 1e15) {
                output = String.format(Locale.US, "%.0f", value);
            } else {
                output = String.format(Locale.US, "%.10f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
            }
            resultView.setText("= " + output);
            expression = output;
            expressionView.setText(output);
        } catch (Exception e) {
            resultView.setText("Invalid expression");
        }
    }

    private void showCreatePinDialog() {
        EditText first = pinInput();
        new AlertDialog.Builder(this)
                .setTitle("Create your 6-digit passcode")
                .setMessage("Choose a private passcode. You will enter it on the calculator and press = to open your vault.")
                .setView(first)
                .setCancelable(false)
                .setPositiveButton("Continue", (d, w) -> {
                    String pin = first.getText().toString();
                    if (!pin.matches("[0-9]{6}")) {
                        toast("Passcode must contain exactly 6 digits.");
                        showCreatePinDialog();
                        return;
                    }
                    confirmPin(pin);
                }).show();
    }

    private void confirmPin(String firstPin) {
        EditText second = pinInput();
        new AlertDialog.Builder(this)
                .setTitle("Confirm passcode")
                .setView(second)
                .setCancelable(false)
                .setPositiveButton("Save", (d, w) -> {
                    String pin = second.getText().toString();
                    if (!firstPin.equals(pin)) {
                        toast("Passcodes do not match.");
                        showCreatePinDialog();
                        return;
                    }
                    savePin(pin);
                    toast("Passcode created.");
                })
                .setNegativeButton("Cancel", (d, w) -> showCreatePinDialog())
                .show();
    }

    private EditText pinInput() {
        EditText e = new EditText(this);
        e.setInputType( android.text.InputType.TYPE_CLASS_NUMBER |
                android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setSingleLine(true);
        e.setHint("6 digits");
        e.setLetterSpacing(0.35f);
        e.setTextSize(22);
        e.setGravity(Gravity.CENTER);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});
        return e;
    }

    private void savePin(String pin) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            byte[] hash = derivePin(pin, salt);
            getPreferences(0).edit()
                    .putString("pin_salt", Base64.getEncoder().encodeToString(salt))
                    .putString("pin_hash", Base64.getEncoder().encodeToString(hash))
                    .apply();
        } catch (Exception e) {
            toast("Could not save passcode.");
        }
    }

    private byte[] derivePin(String pin, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 150000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private boolean verifyPin(String pin) {
        try {
            String saltText = getPreferences(0).getString("pin_salt", null);
            String hashText = getPreferences(0).getString("pin_hash", null);
            if (saltText == null || hashText == null) return false;
            byte[] salt = Base64.getDecoder().decode(saltText);
            byte[] expected = Base64.getDecoder().decode(hashText);
            return MessageDigest.isEqual(expected, derivePin(pin, salt));
        } catch (Exception e) {
            return false;
        }
    }

    private void showVault() {
        baseScreen();
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(top, new LinearLayout.LayoutParams(-1, dp(54)));

        TextView title = text("Private Vault", 23, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        Button back = smallButton("Calculator");
        top.addView(back);
        back.setOnClickListener(v -> showCalculator());

        TextView subtitle = text("Encrypted files stored privately on this device.", 13, Color.rgb(153, 174, 160));
        subtitle.setPadding(0, dp(4), 0, dp(14));
        root.addView(subtitle);

        Button add = actionButton("+  Add photos or files");
        root.addView(add, new LinearLayout.LayoutParams(-1, dp(54)));
        add.setOnClickListener(v -> openPicker());

        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1);
        sp.topMargin = dp(14);
        root.addView(scroll, sp);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);

        File dir = vaultDir();
        File[] files = dir.listFiles((d, name) -> name.endsWith(".bin"));
        if (files == null || files.length == 0) {
            TextView empty = text("Your vault is empty.\nAdd a photo or file to get started.", 15, Color.rgb(153, 174, 160));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(45), dp(20), dp(45));
            list.addView(empty);
        } else {
            for (File file : files) {
                String[] meta = readMetadata(file);
                String name = meta == null ? "Encrypted item" : meta[0];
                String mime = meta == null ? "application/octet-stream" : meta[1];
                addVaultRow(list, file, name, mime);
            }
        }

        TextView note = text("Note: importing creates an encrypted copy. The original file is not automatically deleted.", 12, Color.rgb(130, 151, 137));
        note.setPadding(0, dp(12), 0, dp(4));
        root.addView(note);
    }

    private void addVaultRow(LinearLayout list, File file, String name, String mime) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(13), dp(10), dp(8), dp(10));
        row.setBackground(shape(Color.rgb(27, 37, 31), 16));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.bottomMargin = dp(9);
        list.addView(row, rp);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView n = text(name, 14, Color.WHITE);
        n.setTypeface(Typeface.DEFAULT_BOLD);
        n.setMaxLines(2);
        labels.addView(n);
        TextView m = text(mime, 11, Color.rgb(145, 167, 152));
        labels.addView(m);

        Button preview = smallButton("Preview");
        row.addView(preview);
        preview.setOnClickListener(v -> previewVaultItem(file, name, mime));

        Button restore = smallButton("Restore");
        row.addView(restore);
        restore.setOnClickListener(v -> {
            pendingRestore = file;
            pendingRestoreName = name;
            pendingRestoreMime = mime;
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType(mime == null || mime.isEmpty() ? "*/*" : mime);
            i.putExtra(Intent.EXTRA_TITLE, name);
            startActivityForResult(i, CREATE_RESTORE);
        });

        Button remove = smallButton("Remove");
        row.addView(remove);
        remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Remove encrypted copy?")
                .setMessage("This permanently deletes this item from the vault. It does not delete the original source file.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> {
                    String id = file.getName().replace(".bin", "");
                    file.delete();
                    new File(vaultDir(), id + ".meta").delete();
                    showVault();
                }).show());
    }


    private void previewVaultItem(File encrypted, String name, String mime) {
        final String detectedMime = detectMime(name, mime);
        final AlertDialog loading = new AlertDialog.Builder(this)
                .setTitle("Preparing preview")
                .setMessage("Decrypting securely…")
                .setCancelable(false)
                .create();
        loading.show();

        // Large videos and audio files must not be decrypted on the UI thread.
        new Thread(() -> {
            File temp = null;
            Exception failure = null;
            try {
                temp = decryptToTemp(encrypted, ".preview");
            } catch (Exception e) {
                failure = e;
            }
            final File readyFile = temp;
            final Exception error = failure;
            runOnUiThread(() -> {
                if (!loading.isShowing()) {
                    if (readyFile != null) readyFile.delete();
                    return;
                }
                loading.dismiss();
                if (isFinishing() || isDestroyed()) {
                    if (readyFile != null) readyFile.delete();
                    return;
                }
                if (error != null || readyFile == null) {
                    toast("Preview failed: " + readableError(error));
                    return;
                }
                try {
                    if (detectedMime.startsWith("image/")) {
                        showImagePreview(readyFile, name);
                    } else if (detectedMime.startsWith("video/") || detectedMime.startsWith("audio/")) {
                        showMediaPreview(readyFile, name, detectedMime);
                    } else {
                        openWithExternalApp(readyFile, name, detectedMime);
                    }
                } catch (Exception e) {
                    readyFile.delete();
                    toast("Preview failed: " + readableError(e));
                }
            });
        }, "vault-preview-decrypt").start();
    }

    private String detectMime(String name, String mime) {
        if (mime != null && !mime.trim().isEmpty()
                && !mime.equalsIgnoreCase("application/octet-stream")
                && !mime.equalsIgnoreCase("binary/octet-stream")) {
            return mime.toLowerCase(Locale.US);
        }
        String lower = name == null ? "" : name.toLowerCase(Locale.US);
        String ext = lower.contains(".") ? lower.substring(lower.lastIndexOf('.') + 1) : "";
        switch (ext) {
            case "jpg": case "jpeg": case "jpe": return "image/jpeg";
            case "png": return "image/png";
            case "gif": return "image/gif";
            case "webp": return "image/webp";
            case "bmp": return "image/bmp";
            case "heic": case "heif": return "image/heic";
            case "avif": return "image/avif";
            case "mp4": case "m4v": return "video/mp4";
            case "mkv": return "video/x-matroska";
            case "webm": return "video/webm";
            case "3gp": return "video/3gpp";
            case "mov": return "video/quicktime";
            case "mp3": return "audio/mpeg";
            case "m4a": case "aac": return "audio/mp4";
            case "wav": return "audio/wav";
            case "ogg": case "oga": return "audio/ogg";
            case "opus": return "audio/opus";
            case "flac": return "audio/flac";
            case "amr": return "audio/amr";
            case "pdf": return "application/pdf";
            case "txt": return "text/plain";
            case "html": case "htm": return "text/html";
            case "doc": return "application/msword";
            case "docx": return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xls": return "application/vnd.ms-excel";
            case "xlsx": return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "ppt": return "application/vnd.ms-powerpoint";
            case "pptx": return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "zip": return "application/zip";
            case "apk": return "application/vnd.android.package-archive";
            default: return "application/octet-stream";
        }
    }

    private void showImagePreview(File temp, String name) {
        ImageView image = new ImageView(this);
        image.setBackgroundColor(Color.BLACK);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.addView(image, new ScrollView.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(name)
                .setView(scroll)
                .setPositiveButton("Close", null)
                .create();
        dialog.setOnDismissListener(d -> {
            try { Glide.with(MainActivity.this).clear(image); } catch (Exception ignored) {}
            temp.delete();
        });
        dialog.show();
        image.setMaxHeight(Math.max(dp(240), getResources().getDisplayMetrics().heightPixels - dp(180)));
        Glide.with(this).load(temp).diskCacheStrategy(DiskCacheStrategy.NONE)
                .skipMemoryCache(true).fitCenter().into(image);
    }

    private void showMediaPreview(File temp, String name, String mime) {
        ExoPlayer player = new ExoPlayer.Builder(this).build();
        PlayerView playerView = new PlayerView(this);
        playerView.setPlayer(player);
        playerView.setUseController(true);
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        playerView.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(8), dp(8), dp(8));
        panel.setBackgroundColor(Color.BLACK);
        TextView filename = text(name, 13, Color.WHITE);
        filename.setMaxLines(2);
        filename.setGravity(Gravity.CENTER);
        panel.addView(filename, new LinearLayout.LayoutParams(-1, dp(38)));
        panel.addView(playerView, new LinearLayout.LayoutParams(-1,
                mime.startsWith("audio/") ? dp(150) : dp(260)));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(mime.startsWith("audio/") ? "Audio player" : "Video player")
                .setView(panel).setPositiveButton("Close", null).create();
        dialog.setOnDismissListener(d -> {
            playerView.setPlayer(null);
            player.release();
            temp.delete();
        });
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException error) {
                toast("Can't play this format: " + readableError(error));
            }
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(temp)));
        player.prepare();
        player.play();
    }

    private void openWithExternalApp(File temp, String name, String mime) {
        try {
            Uri uri = FileProvider.getUriForFile(this,
                    getPackageName() + ".fileprovider", temp);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
            pendingExternalPreview = temp;
            toast("Opening with a compatible app.");
        } catch (ActivityNotFoundException e) {
            temp.delete();
            toast("No compatible app found. Use Restore instead.");
        } catch (Exception e) {
            temp.delete();
            toast("Unable to open file: " + readableError(e));
        }
    }

    private String readableError(Throwable error) {
        String message = error == null ? null : error.getMessage();
        return message == null || message.trim().isEmpty()
                ? "Unsupported or damaged file" : message;
    }

    private File decryptToTemp(File encrypted, String suffix) throws Exception {
        File temp = File.createTempFile("vault_preview_", suffix, getCacheDir());
        boolean success = false;
        try (FileInputStream fis = new FileInputStream(encrypted)) {
            byte[] iv = new byte[12];
            int offset = 0;
            while (offset < iv.length) {
                int count = fis.read(iv, offset, iv.length - offset);
                if (count < 0) throw new IllegalStateException("Invalid vault file");
                offset += count;
            }
            Cipher cipher = newCipher(Cipher.DECRYPT_MODE, iv);
            try (CipherInputStream in = new CipherInputStream(fis, cipher);
                 FileOutputStream out = new FileOutputStream(temp)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                out.getFD().sync();
            }
            success = true;
            return temp;
        } finally {
            if (!success) temp.delete();
        }
    }

    private Button smallButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setTextColor(Color.rgb(57, 217, 138));
        b.setBackground(shape(Color.rgb(42, 61, 49), 12));
        return b;
    }

    private Button actionButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.rgb(10, 25, 16));
        b.setBackground(shape(Color.rgb(57, 217, 138), 16));
        return b;
    }

    private void openPicker() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, PICK_FILE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingExternalPreview != null) {
            pendingExternalPreview.delete();
            pendingExternalPreview = null;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == PICK_FILE) {
            try {
                if (data.getClipData() != null) {
                    for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                        importUri(data.getClipData().getItemAt(i).getUri());
                    }
                } else if (data.getData() != null) {
                    importUri(data.getData());
                }
                toast("Import finished.");
                showVault();
            } catch (Exception e) {
                toast("Import failed: " + e.getMessage());
            }
        } else if (requestCode == CREATE_RESTORE && pendingRestore != null) {
            try {
                decryptToUri(pendingRestore, data.getData());
                toast("File restored.");
            } catch (Exception e) {
                toast("Restore failed: " + e.getMessage());
            }
            pendingRestore = null;
        }
    }

    private void importUri(Uri uri) throws Exception {
        ContentResolver resolver = getContentResolver();
        String name = queryName(uri);
        String mime = resolver.getType(uri);
        if (mime == null) mime = "application/octet-stream";
        String id = UUID.randomUUID().toString();
        File encrypted = new File(vaultDir(), id + ".bin");
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Cannot open selected file");
            Cipher cipher = newCipher(Cipher.ENCRYPT_MODE, null);
            try (FileOutputStream fos = new FileOutputStream(encrypted)) {
                fos.write(cipher.getIV());
                try (CipherOutputStream out = new CipherOutputStream(fos, cipher)) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                }
            }
        }
        writeEncryptedMetadata(new File(vaultDir(), id + ".meta"), name + "\n" + mime);
    }

    private String queryName(Uri uri) {
        String name = "private-file";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int index = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) name = c.getString(index);
            }
        } catch (Exception ignored) {}
        return name == null ? "private-file" : name.replace("\n", "_");
    }

    private File vaultDir() {
        File dir = new File(getFilesDir(), "encrypted_vault");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private SecretKey getVaultKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        Key existing = ks.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private Cipher newCipher(int mode, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        if (mode == Cipher.ENCRYPT_MODE) {
            cipher.init(mode, getVaultKey());
        } else {
            cipher.init(mode, getVaultKey(), new GCMParameterSpec(128, iv));
        }
        return cipher;
    }

    private void writeEncryptedMetadata(File file, String value) throws Exception {
        Cipher cipher = newCipher(Cipher.ENCRYPT_MODE, null);
        byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(cipher.getIV());
            out.write(encrypted);
        }
    }

    private String[] readMetadata(File dataFile) {
        try {
            String id = dataFile.getName().replace(".bin", "");
            File meta = new File(vaultDir(), id + ".meta");
            byte[] all = readAll(meta);
            byte[] iv = new byte[12];
            System.arraycopy(all, 0, iv, 0, 12);
            Cipher cipher = newCipher(Cipher.DECRYPT_MODE, iv);
            byte[] plain = cipher.doFinal(all, 12, all.length - 12);
            String[] parts = new String(plain, StandardCharsets.UTF_8).split("\\n", 2);
            return new String[]{parts[0], parts.length > 1 ? parts[1] : "application/octet-stream"};
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] readAll(File file) throws Exception {
        try (InputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }

    private void decryptToUri(File encrypted, Uri target) throws Exception {
        try (FileInputStream fis = new FileInputStream(encrypted)) {
            byte[] iv = new byte[12];
            if (fis.read(iv) != 12) throw new IllegalStateException("Invalid vault file");
            Cipher cipher = newCipher(Cipher.DECRYPT_MODE, iv);
            try (CipherInputStream in = new CipherInputStream(fis, cipher);
                 OutputStream out = getContentResolver().openOutputStream(target)) {
                if (out == null) throw new IllegalStateException("Cannot create destination");
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            }
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private static class CalculatorParser {
        private final String s;
        private int pos = 0;
        CalculatorParser(String input) { s = input; }

        double parse() {
            if (s.isEmpty()) throw new IllegalArgumentException();
            double value = expression();
            skip();
            if (pos != s.length()) throw new IllegalArgumentException();
            return value;
        }

        private double expression() {
            double value = term();
            while (true) {
                skip();
                if (eat('+')) value += term();
                else if (eat('-')) value -= term();
                else return value;
            }
        }

        private double term() {
            double value = factor();
            while (true) {
                skip();
                if (eat('*')) value *= factor();
                else if (eat('/')) value /= factor();
                else if (eat('%')) value %= factor();
                else return value;
            }
        }

        private double factor() {
            skip();
            if (eat('+')) return factor();
            if (eat('-')) return -factor();
            if (eat('(')) {
                double value = expression();
                skip();
                if (!eat(')')) throw new IllegalArgumentException();
                return value;
            }
            int start = pos;
            boolean dot = false;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (Character.isDigit(c)) pos++;
                else if (c == '.' && !dot) { dot = true; pos++; }
                else break;
            }
            if (start == pos) throw new IllegalArgumentException();
            return Double.parseDouble(s.substring(start, pos));
        }

        private void skip() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        private boolean eat(char c) {
            if (pos < s.length() && s.charAt(pos) == c) { pos++; return true; }
            return false;
        }
    }
}
