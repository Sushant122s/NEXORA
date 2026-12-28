package com.acf.standalone;


import com.acf.standalone.media.ProNleEffectState;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.acf.standalone.admin.AdminRepository;
import com.acf.standalone.ai.AiChatEngine;
import com.acf.standalone.auth.AuthRepository;
import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.billing.BillingManager;
import com.acf.standalone.cloud.CloudGenEngine;
import com.acf.standalone.core.AppExecutors;
import com.acf.standalone.core.NexoraSelfTestRunner;
import com.acf.standalone.core.SafeLog;
import com.acf.standalone.creator.CreatorToolkit;
import com.acf.standalone.data.SupabaseClient;
import com.acf.standalone.media.MediaLibraryManager;
import com.acf.standalone.media.ProNleVisualKit;
import com.acf.standalone.media.ProNleWorkspaceBuilder;
import com.acf.standalone.media.RealEditorStateBinder;
import com.acf.standalone.media.SeparatedEditorHubController;
import com.acf.standalone.media.AllInOneEditorCatalog;
import com.acf.standalone.media.PhotoEditorEngine;
import com.acf.standalone.media.VideoEditorEngine;
import com.acf.standalone.media.VideoTimelineController;
import com.acf.standalone.media.PhotoLayerEngine;
import com.acf.standalone.security.AppLockManager;
import com.acf.standalone.security.KeyVault;
import com.acf.standalone.ui.UiKit;
import com.acf.standalone.voice.VoiceStudioEngine;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    // Authoritative version comes from app/build.gradle via PackageManager (no hardcoded drift)
    public static final String CREATOR_CREDIT = "Created & Architected by Sushant Pandey";

    private String getInstalledVersionName() {
        return com.acf.standalone.v9.engine.NexoraUpdateManager.INSTANCE.getInstalledVersionName(this);
    }

    private long getInstalledVersionCode() {
        return com.acf.standalone.v9.engine.NexoraUpdateManager.INSTANCE.getInstalledVersionCode(this);
    }

    private static final int REQ_PERMS = 3001;
    private static final int REQ_PICK_VIDEO = 3002;
    private static final int REQ_PICK_AUDIO = 3003;
    private static final int REQ_CAPTURE_VIDEO = 3004;
    private static final int REQ_PICK_PHOTO = 3005;
    private static final int REQ_V9_STUDIO = 3006;
    private volatile boolean mainUpdateCheckStarted = false;
    private com.acf.standalone.v9.engine.NexoraUpdateInfo cachedAvailableUpdate = null;

    // Core Architecture Modules
    private SharedPreferences globalPrefs;
    private KeyVault keyVault;
    private AppLockManager appLock;
    private SupabaseClient supabase;
    private SessionManager session;
    private AuthRepository authRepo;
    private AdminRepository adminRepo;
    private AiChatEngine chatEngine;
    private VoiceStudioEngine voiceEngine;
    private MediaLibraryManager mediaLib;
    private VideoEditorEngine videoEngine;
    private VideoTimelineController timelineCtrl;
    private PhotoLayerEngine photoLayerEngine;
    private PhotoEditorEngine photoEngine;
    private CloudGenEngine cloudGen;
    private BillingManager billing;
    private UiKit ui;

    // Navigation State:
    // 0=Home, 1=Studios, 2=AIChat, 3=Library, 4=Profile
    // Sub-screens: 10=VideoEditor, 11=PhotoEditor, 12=VoiceStudio, 13=CloudGen, 14=CreatorToolkit, 15=AdminDashboard, 16=BillingSupport
    private int screen = 0;
    private int authTab = 0; // 0=SignIn, 1=Register, 2=ForgotPassword
    private long lastBackMs = 0L;
    private volatile boolean busy = false;

    private LinearLayout root;
    private TextView statusText;
    private final List<View> interactiveViews = new ArrayList<>();

    // Video Editor Preview State
    private TextureView videoTextureView;
    private Surface videoSurface;
    private MediaPlayer videoPreviewPlayer;
    private com.acf.standalone.media.ExoPreviewPlayer exoPlayer;
    private volatile boolean isPlayerPrepared = false;
    private volatile boolean autoPlayOnSurfaceReady = true;
    private volatile long lastUserScrubAtMs = 0L;
    private TextView activePlayBtnRef = null;
    private File activePreviewVideo;
    private float baseVideoScaleX = 1f;
    private float baseVideoScaleY = 1f;
    private float liveCanvasZoom = 1f;
    private float liveCanvasPanX = 0f;
    private float liveCanvasPanY = 0f;
    private float liveCanvasRot = 0f;
    private float liveFlipX = 1f;
    private float liveFlipY = 1f;
    private String canvasAspectMode = "9:16";
    private float liveTextNormX = 0.5f;
    private float liveTextNormY = 0.78f;
    private int liveTextColor = Color.WHITE;
    private boolean liveTextBgBox = true;
    private float liveTextSizeSp = 18f;
    private final android.os.Handler mainUiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable activeTcTicker = null;
    private File selectedExternalAudio;
    private File lastExportedVideoFile;
    private Uri lastExportedVideoUri;

    // Photo Editor Preview State
    private ImageView photoImageView;
    private boolean showingOriginalBefore = false;

    // Admin Pagination & Filter State
    private String quickPromptPrefill = "";
    private String adminSearchQuery = "";
    private String adminStatusFilter = "all";
    private int adminPageOffset = 0;
    private static final int ADMIN_PAGE_SIZE = 15;

    // Media Library Filter State
    private String libCategory = "all";
    private String libSearch = "";
    private int libSort = 0;

    private interface BgTask {
        void run() throws Exception;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        installGlobalCrashHandler();
        super.onCreate(savedInstanceState);
        try {
            if (getActionBar() != null) getActionBar().hide();

            globalPrefs = getSharedPreferences("nexora_v8_global", MODE_PRIVATE);
            keyVault = new KeyVault(globalPrefs);
            appLock = new AppLockManager(globalPrefs);
            supabase = new SupabaseClient();
            session = new SessionManager(this, keyVault, supabase);
            authRepo = new AuthRepository(supabase, session);
            adminRepo = new AdminRepository(supabase, session);
            chatEngine = new AiChatEngine(session, keyVault);
            voiceEngine = new VoiceStudioEngine(this, session);
            mediaLib = new MediaLibraryManager(this, session);
            videoEngine = new VideoEditorEngine(this, session);
            timelineCtrl = new VideoTimelineController(this, session);
            photoLayerEngine = new PhotoLayerEngine(this, session);
            photoEngine = new PhotoEditorEngine(this, session);
            cloudGen = new CloudGenEngine(session, keyVault);
            billing = new BillingManager(supabase, session);

            ui = new UiKit(this);
            ui.darkTheme = globalPrefs.getBoolean("dark_theme", true);
            applyBars();

            session.addCleanupHook(() -> {
                releaseVideoPreview();
                activePreviewVideo = null;
                selectedExternalAudio = null;
                lastExportedVideoFile = null;
                lastExportedVideoUri = null;
            });

            if (appLock.requestUnlockIfNeeded(this)) {
                renderLockedScreen();
                return;
            }
            startAppFlow();
        } catch (Throwable t) {
            writeCrashLog(t);
            showSafeCrashDialog(t);
        }
    }

    private void installGlobalCrashHandler() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            writeCrashLog(throwable);
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                try { showSafeCrashDialog(throwable); } catch (Throwable ignored) {}
            }
            if (prev != null) prev.uncaughtException(thread, throwable);
        });
    }

    private void writeCrashLog(Throwable t) {
        if (t == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("NEXORA CRASH @ ").append(new Date()).append("\n");
        sb.append(SafeLog.redact(android.util.Log.getStackTraceString(t))).append("\n");
        byte[] bytes = sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try {
            File extDir = getExternalFilesDir(null);
            if (extDir == null) extDir = getFilesDir();
            File ext = new File(extDir, "nexora_crash.txt");
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(ext)) {
                fos.write(bytes);
            }
        } catch (Throwable ignored) {}
    }

    private void exportCrashLogFile() {
        File extDir = getExternalFilesDir(null);
            if (extDir == null) extDir = getFilesDir();
            File ext = new File(extDir, "nexora_crash.txt");
        if (!ext.exists()) {
            Toast.makeText(this, "No crash log found", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Uri uri = com.acf.standalone.core.LocalMediaProvider.getUriForFile(ext);
            Intent sh = new Intent(Intent.ACTION_SEND);
            sh.setType("text/plain");
            sh.putExtra(Intent.EXTRA_STREAM, uri);
            sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(sh, "Share Redacted Crash Log"));
        } catch (Exception e) {
            Toast.makeText(this, "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showSafeCrashDialog(Throwable t) {
        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
        try {
            String msg = t != null ? SafeLog.redact(t.getClass().getSimpleName() + ": " + t.getMessage()) : "Unknown error";
            new AlertDialog.Builder(this)
                    .setTitle("NEXORA Recovery")
                    .setMessage("Error logged privately to app storage:\n\n" + msg)
                    .setPositiveButton("Export Crash Log", (d, w) -> exportCrashLogFile())
                    .setNegativeButton("OK", null)
                    .show();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        saveRecoverySnapshot();
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveRecoverySnapshot();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        ProNleVisualKit.trimMemory(level);
    }

    private void saveRecoverySnapshot() {
        try {
            if (timelineCtrl != null && !timelineCtrl.getClips().isEmpty()) {
                timelineCtrl.saveProjectToJson("recovery_autosave");
                if (globalPrefs != null) globalPrefs.edit().putBoolean("clean_exit", false).apply();
            }
        } catch (Exception ignored) {}
    }

    private void checkRecoveryOnLaunch() {
        try {
            if (globalPrefs == null || globalPrefs.getBoolean("clean_exit", true)) return;
            File rec = new File(session.getUserDirectory("projects"), "recovery_autosave.json");
            if (rec.exists() && rec.length() > 10L) {
                new AlertDialog.Builder(this)
                        .setTitle("Restore Unsaved Session?")
                        .setMessage("NEXORA detected an unexpected exit. Restore your previous timeline?")
                        .setPositiveButton("Restore", (d, w) -> runTask(() -> {
                            int n = timelineCtrl.loadProjectFromJson(rec);
                            AppExecutors.main(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (!timelineCtrl.getClips().isEmpty()) activePreviewVideo = timelineCtrl.getClips().get(0).sourceFile;
                                screen = 10;
                                renderScreen();
                                Toast.makeText(this, "Restored " + n + " clips to legacy timeline", Toast.LENGTH_SHORT).show();
                            });
                        }))
                        .setNegativeButton("Discard", (d, w) -> rec.delete())
                        .show();
            }
        } catch (Exception ignored) {}
    }

    private void startAppFlow() {
        checkRecoveryOnLaunch();
        if (session.isLoggedIn()) {
            renderScreen();
            return;
        }
        if (session.hasSavedSession()) {
            String savedId = session.getLastLoginIdentifier();
            String savedUid = getSharedPreferences("nexora_v8_session_store", MODE_PRIVATE).getString("active_uid", "");
            if (savedUid.startsWith("offline_")) {
                session.activateOfflineCreatorSession(savedId);
                chatEngine.loadForCurrentUser();
                screen = 1;
                renderScreen();
                return;
            }
            authTab = 0;
            renderAuthScreen("Restoring saved session...");
            AppExecutors.io(() -> {
                try {
                    session.refreshAccessToken();
                    session.syncProfileAndEntitlements();
                    chatEngine.loadForCurrentUser();
                    AppExecutors.main(() -> {
                        screen = 0;
                        renderScreen();
                    });
                } catch (Exception e) {
                    SafeLog.error("MainActivity", "Session restore failed", e);
                    AppExecutors.main(() -> renderAuthScreen("Session expired or offline — Sign in or Continue Offline"));
                }
            });
        } else {
            authTab = 0;
            renderAuthScreen("Sign in with Email or Unique Username");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appLock != null && appLock.isEnabled() && appLock.shouldBlockAccess(this)) {
            renderLockedScreen();
            appLock.requestUnlockIfNeeded(this);
        }
    }

    @Override
    protected void onPause() {
        if (ui != null) ui.stopLiquidWave();
        if (videoPreviewPlayer != null && videoPreviewPlayer.isPlaying()) {
            try { videoPreviewPlayer.pause(); } catch (Exception ignored) {}
        }
        if (voiceEngine != null) voiceEngine.stopAudioPlayerOnly();
        if (appLock != null) appLock.onAppBackgrounded();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (globalPrefs != null && isFinishing()) globalPrefs.edit().putBoolean("clean_exit", true).apply();
        if (activeTcTicker != null) mainUiHandler.removeCallbacks(activeTcTicker);
        if (ui != null) ui.stopLiquidWave();
        releaseVideoPreview();
        if (voiceEngine != null) voiceEngine.shutdown();
        if (photoEngine != null) photoEngine.releaseBitmaps();
        if (photoLayerEngine != null) photoLayerEngine.clearAll();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!session.isLoggedIn()) {
            if (authTab != 0) {
                authTab = 0;
                renderAuthScreen("Sign in with Email or Username");
                return;
            }
            super.onBackPressed();
            return;
        }
        if (screen >= 10) {
            screen = (screen == 15) ? 0 : 1;
            renderScreen();
            return;
        }
        if (screen != 0) {
            screen = 0;
            renderScreen();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackMs < 2000L) {
            super.onBackPressed();
        } else {
            lastBackMs = now;
            Toast.makeText(this, "Press back again to exit NEXORA AI", Toast.LENGTH_SHORT).show();
        }
    }

    private void applyBars() {
        getWindow().setStatusBarColor(ui.darkTheme ? 0xff090B10 : 0xff0891B2);
        getWindow().setNavigationBarColor(ui.darkTheme ? 0xff10131C : 0xffFFFFFF);
        boolean isDebug = (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0; boolean sensitiveScreen = !isDebug && ((!session.isLoggedIn()) || screen == 4 || screen == 15);
        if (sensitiveScreen) {
            getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE,
                    android.view.WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    private void setStatus(String s) {
        AppExecutors.main(() -> {
            if (statusText != null) statusText.setText("  •  " + s);
        });
    }

    private void runTask(BgTask task) {
        if (busy) return;
        busy = true;
        AppExecutors.main(() -> {
            for (View v : interactiveViews) v.setEnabled(false);
            if (statusText != null) statusText.setText("  •  Working...");
        });
        AppExecutors.io(() -> {
            try {
                task.run();
            } catch (Exception e) {
                SafeLog.error("MainActivity", "Task failed", e);
                String msg = e.getMessage() != null ? e.getMessage() : "Operation failed";
                setStatus(msg);
            } finally {
                busy = false;
                AppExecutors.main(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    for (View v : interactiveViews) v.setEnabled(true);
                });
            }
        });
    }

    private void buildShell(boolean showNav, boolean showBack, String status) {
        if (ui != null) ui.stopLiquidWave();
        releaseVideoPreview();
        photoImageView = null;
        interactiveViews.clear();
        applyBars();

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(ui.cBg());

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(ui.dp(18), ui.dp(12), ui.dp(18), ui.dp(8));
        outer.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        if (showBack) {
            TextView back = new TextView(this);
            back.setText("← Back");
            back.setTextColor(Color.WHITE);
            back.setTextSize(11);
            back.setTypeface(Typeface.DEFAULT_BOLD);
            back.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
            back.setBackground(ui.pillGrad(12));
            ui.attachClickFeel(back);
            back.setOnClickListener(v -> onBackPressed());
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-2, -2);
            bLp.rightMargin = ui.dp(10);
            topBar.addView(back, bLp);
        }

        TextView logo = new TextView(this);
        logo.setText(session.isAdmin() ? "✦ NEXORA ADMIN" : "✦ NEXORA STUDIO");
        logo.setTextColor(0xff38BDF8);
        logo.setTextSize(12);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        topBar.addView(logo);

        statusText = new TextView(this);
        statusText.setText("  •  " + status);
        statusText.setTextColor(ui.cSub());
        statusText.setTextSize(11);
        statusText.setSingleLine(true);
        topBar.addView(statusText, new LinearLayout.LayoutParams(0, -2, 1f));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        outer.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(32));
        scroll.addView(root);

        if (showNav) {
            outer.addView(buildBottomNav());
        }

        setContentView(outer);
        ui.animateEntry(root);
    }

    private View buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(10));
        nav.setBackgroundColor(ui.darkTheme ? 0xff10131C : 0xffFFFFFF);
        nav.setElevation(ui.dp(10));

        String[][] tabs = {
                {"⌂", "Home", "0"},
                {"❖", "Studios", "1"},
                {"✦", "SUSHANT AI", "2"},
                {"◷", "Library", "3"},
                {"☺", "Profile", "4"}
        };

        for (String[] t : tabs) {
            int idx = Integer.parseInt(t[2]);
            boolean selected = (idx == screen) || (idx == 1 && screen >= 10 && screen != 15);

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(4));
            ui.attachClickFeel(item);

            if (idx == 2) {
                TextView orb = new TextView(this);
                orb.setText("✦");
                orb.setTextColor(Color.WHITE);
                orb.setTextSize(18);
                orb.setTypeface(Typeface.DEFAULT_BOLD);
                orb.setGravity(Gravity.CENTER);
                orb.setBackground(ui.pillGrad(24));
                item.addView(orb, new LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)));
            } else {
                TextView ico = new TextView(this);
                ico.setText(t[0]);
                ico.setTextSize(16);
                ico.setGravity(Gravity.CENTER);
                ico.setTextColor(selected ? 0xff38BDF8 : ui.cSub());
                item.addView(ico);

                TextView lbl = new TextView(this);
                lbl.setText(t[1]);
                lbl.setTextSize(10);
                lbl.setGravity(Gravity.CENTER);
                lbl.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                lbl.setTextColor(selected ? 0xff38BDF8 : ui.cSub());
                item.addView(lbl);
            }

            item.setOnClickListener(v -> {
                screen = idx;
                renderScreen();
            });
            nav.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return nav;
    }

    private void renderLockedScreen() {
        buildShell(false, false, "Security Lock Active");
        LinearLayout card = ui.card(root, "DEVICE SECURITY LOCK", "NEXORA AI is Locked");
        ui.text(card, "Verify your device PIN, pattern, or fingerprint to unlock your isolated workspace.", 13, false);
        ui.button(card, "Unlock Now", true, interactiveViews, () -> appLock.requestUnlockIfNeeded(this));
    }

    private void renderScreen() {
        if (appLock.shouldBlockAccess(this)) {
            renderLockedScreen();
            return;
        }
        if (!session.isLoggedIn()) {
            renderAuthScreen("Sign in required");
            return;
        }
        switch (screen) {
            case 0: renderHome(); break;
            case 1: renderStudiosHub(); break;
            case 2: renderAiChatScreen(); break;
            case 3: renderMediaLibraryScreen(); break;
            case 4: renderProfileScreen(); break;
            case 10: renderVideoEditorScreen(); break;
            case 11: renderPhotoEditorScreen(); break;
            case 12: renderVoiceStudioScreen(); break;
            case 13: renderCloudGenScreen(); break;
            case 14: renderCreatorToolkitScreen(); break;
            case 15: renderAdminDashboardScreen(); break;
            case 16: renderBillingScreen(); break;
            default: screen = 0; renderHome(); break;
        }
    }

    // ================= AUTHENTICATION (SIGN IN / REGISTER / OTP RESET) =================
    private void addShowPasswordToggle(LinearLayout card, EditText... targets) {
        CheckBox showCb = new CheckBox(this);
        showCb.setText("Show password");
        showCb.setTextSize(12);
        showCb.setTextColor(ui.cSub());
        showCb.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.cAccent()));
        showCb.setMinHeight(ui.dp(40));
        showCb.setOnCheckedChangeListener((b, c) -> {
            for (EditText et : targets) {
                if (et == null) continue;
                int sel = et.getSelectionEnd();
                et.setInputType(c ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                        : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
                et.setSelection(Math.max(0, Math.min(sel, et.getText().length())));
            }
        });
        card.addView(showCb);
    }

    private void renderAuthScreen(String initialStatus) {
        buildShell(false, authTab != 0, initialStatus);
        if (ui != null) ui.stopLiquidWave();

        GradientDrawable heroBg = ui.cosmicHeroGrad(24);
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER);
        hero.setPadding(ui.dp(20), ui.dp(24), ui.dp(20), ui.dp(22));
        hero.setBackground(heroBg);
        ui.startLiquidWave(heroBg);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, -2);
        hLp.bottomMargin = ui.dp(14);
        root.addView(hero, hLp);

        TextView badge = new TextView(this);
        badge.setText("✦ NEXORA STUDIO • v" + getInstalledVersionName());
        badge.setTextColor(0xff22D3EE);
        badge.setTextSize(10);
        badge.setLetterSpacing(0.08f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4));
        badge.setBackground(ui.roundBadge(0x33000000, 99));
        hero.addView(badge);

        TextView title = new TextView(this);
        title.setText(authTab == 1 ? "Create Account" : (authTab == 2 ? "Reset Password" : "Precision Creator Studio"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-2, -2);
        tLp.topMargin = ui.dp(10);
        hero.addView(title, tLp);

        TextView sub = new TextView(this);
        sub.setText(CREATOR_CREDIT);
        sub.setTextColor(0xffCBD5E1);
        sub.setTextSize(11);
        hero.addView(sub);

        // Segmented Auth Mode Switcher
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        tabRow.setBackground(ui.roundBadge(ui.cInput(), 14));
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-1, -2);
        trLp.bottomMargin = ui.dp(14);
        root.addView(tabRow, trLp);
        String[] tabLabels = {"Sign In", "Sign Up", "Reset"};
        for (int i = 0; i < 3; i++) {
            final int ti = i;
            TextView tv = new TextView(this);
            tv.setText(tabLabels[i]);
            tv.setTextSize(12);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10));
            tv.setMinHeight(ui.dp(40));
            boolean sel = (authTab == i);
            tv.setTextColor(sel ? Color.WHITE : ui.cSub());
            if (sel) tv.setBackground(ui.pillGrad(10));
            tv.setOnClickListener(v -> {
                if (authTab == ti) return;
                authTab = ti;
                String msg = ti == 0 ? "Sign in with Email or Username"
                        : (ti == 1 ? "Create your NEXORA account" : "Enter registered email to get code");
                renderAuthScreen(msg);
            });
            tabRow.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
        }

        if (authTab == 0) {
            LinearLayout card = ui.card(root, "SECURE LOGIN", "Sign In with Email or Username");
            EditText idInput = ui.input(card, "Email or Unique Username", false, interactiveViews);
            idInput.setContentDescription("Email or Unique Username");
            String last = session.getLastLoginIdentifier();
            if (!last.isEmpty()) idInput.setText(last);

            EditText passInput = ui.input(card, "Password", true, interactiveViews);
            passInput.setContentDescription("Password");
            addShowPasswordToggle(card, passInput);

            ui.button(card, "Sign In →", true, interactiveViews, () -> {
                String id = idInput.getText().toString();
                String pw = passInput.getText().toString();
                if (id.trim().isEmpty() || pw.isEmpty()) {
                    setStatus("Enter both email/username and password");
                    return;
                }
                passInput.setText("");
                runTask(() -> {
                    authRepo.signIn(id, pw);
                    chatEngine.loadForCurrentUser();
                    AppExecutors.main(() -> {
                        screen = 0;
                        renderScreen();
                    });
                });
            });

            ui.button(card, "Continue Offline (Free Video & Photo Studio)", false, interactiveViews, () -> {
                String typed = idInput.getText() != null ? idInput.getText().toString().trim() : "";
                session.activateOfflineCreatorSession(typed.isEmpty() ? "sushant@nexora.local" : typed);
                chatEngine.loadForCurrentUser();
                screen = 1;
                renderScreen();
            });

            ui.button(card, "Forgot Password? Reset via Email Code", false, interactiveViews, () -> {
                authTab = 2;
                renderAuthScreen("Enter registered email to get verification code");
            });

            LinearLayout regCard = ui.card(root, "NEW TO NEXORA?", "Create a Fresh Studio Account");
            ui.button(regCard, "Create New Account →", false, interactiveViews, () -> {
                authTab = 1;
                renderAuthScreen("Enter your details below");
            });

        } else if (authTab == 1) {
            LinearLayout card = ui.card(root, "NEW REGISTRATION", "Full Name, Unique Username & Email");
            EditText nameIn = ui.input(card, "1. Full Name (e.g. Rahul Kumar)", false, interactiveViews);
            EditText userIn = ui.input(card, "2. Unique Username (3–20 chars, a-z 0-9 _)", false, interactiveViews);
            EditText mailIn = ui.input(card, "3. Email Address", false, interactiveViews);
            mailIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText p1In = ui.input(card, "4. Password (8+ chars, letter + number + symbol)", true, interactiveViews);
            EditText p2In = ui.input(card, "5. Confirm New Password", true, interactiveViews);
            addShowPasswordToggle(card, p1In, p2In);

            ui.button(card, "✓ Create Account", true, interactiveViews, () -> {
                String nm = nameIn.getText().toString();
                String un = userIn.getText().toString();
                String em = mailIn.getText().toString();
                String p1 = p1In.getText().toString();
                String p2 = p2In.getText().toString();
                runTask(() -> {
                    boolean signedIn = authRepo.registerAccount(nm, un, em, p1, p2);
                    if (signedIn) {
                        chatEngine.loadForCurrentUser();
                        AppExecutors.main(() -> {
                            screen = 0;
                            renderScreen();
                        });
                    } else {
                        AppExecutors.main(() -> {
                            authTab = 0;
                            renderAuthScreen("Account created! Verify email if enabled, then Sign In.");
                        });
                    }
                });
            });

            LinearLayout backCard = ui.card(root, "ALREADY REGISTERED?", "Member Login");
            ui.button(backCard, "← Back to Sign In", false, interactiveViews, () -> {
                authTab = 0;
                renderAuthScreen("Sign in with Email or Username");
            });

        } else {
            LinearLayout card = ui.card(root, "ACCOUNT RECOVERY", "Reset Password via Email OTP");
            EditText mailIn = ui.input(card, "1. Registered Email Address", false, interactiveViews);
            mailIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            ui.button(card, "Send Verification Code to Email", false, interactiveViews, () -> {
                String em = mailIn.getText().toString();
                runTask(() -> {
                    authRepo.sendPasswordResetOtp(em);
                    setStatus("Verification code sent to " + em);
                });
            });

            EditText codeIn = ui.input(card, "2. 6-Digit Email Verification Code", false, interactiveViews);
            codeIn.setInputType(InputType.TYPE_CLASS_NUMBER);
            EditText p1In = ui.input(card, "3. New Strong Password (8+ chars)", true, interactiveViews);
            EditText p2In = ui.input(card, "4. Confirm New Password", true, interactiveViews);
            addShowPasswordToggle(card, p1In, p2In);

            ui.button(card, "Verify & Update Password", true, interactiveViews, () -> {
                String em = mailIn.getText().toString();
                String cd = codeIn.getText().toString();
                String p1 = p1In.getText().toString();
                String p2 = p2In.getText().toString();
                runTask(() -> {
                    authRepo.verifyOtpAndResetPassword(em, cd, p1, p2);
                    AppExecutors.main(() -> {
                        authTab = 0;
                        renderAuthScreen("Password updated! Sign in with new password.");
                    });
                });
            });

            ui.button(card, "← Back to Sign In", false, interactiveViews, () -> {
                authTab = 0;
                renderAuthScreen("Sign in with Email or Username");
            });
        }
    }

    // ================= TAB 0: HOME DASHBOARD =================
    private void renderHome() {
        buildShell(true, false, session.isAccountAllowed() ? (session.getPlan().toUpperCase(Locale.US) + " • Active") : "Pending Approval");

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, -2);
        hLp.bottomMargin = ui.dp(16);
        root.addView(header, hLp);

        TextView av = new TextView(this);
        String fn = session.getFriendlyName();
        av.setText((fn != null && !fn.isEmpty() ? fn.substring(0, 1) : "C").toUpperCase(Locale.US));
        av.setTextColor(Color.WHITE);
        av.setTextSize(18);
        av.setTypeface(Typeface.DEFAULT_BOLD);
        av.setGravity(Gravity.CENTER);
        av.setBackground(ui.pillGrad(24));
        header.addView(av, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, -2, 1f);
        cLp.leftMargin = ui.dp(14);
        header.addView(col, cLp);

        TextView greet = new TextView(this);
        greet.setText("Hello, " + session.getFriendlyName() + " 👋");
        greet.setTextColor(ui.cMain());
        greet.setTextSize(19);
        greet.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(greet);

        TextView sub = new TextView(this);
        String handle = session.getUsername().isEmpty() ? "" : ("@" + session.getUsername() + " • ");
        sub.setText(handle + "Credits: " + session.getCreditBalance() + " • " + mediaLib.getFormattedFreeSpace());
        sub.setTextColor(ui.cSub());
        sub.setTextSize(11);
        col.addView(sub);

        TextView planPill = new TextView(this);
        planPill.setText(session.isAdmin() ? "OWNER" : session.getPlan().toUpperCase(Locale.US));
        planPill.setTextColor(Color.WHITE);
        planPill.setTextSize(10);
        planPill.setTypeface(Typeface.DEFAULT_BOLD);
        planPill.setPadding(ui.dp(11), ui.dp(5), ui.dp(11), ui.dp(5));
        planPill.setBackground(ui.pillGrad(12));
        header.addView(planPill);

        // Animated Cosmic Hero Banner with Quick Launch CTA
        GradientDrawable heroBg = ui.cosmicHeroGrad(24);
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
        hero.setBackground(heroBg);
        ui.startLiquidWave(heroBg);
        LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(-1, -2);
        hrLp.bottomMargin = ui.dp(14);
        root.addView(hero, hrLp);

        LinearLayout heroLeft = new LinearLayout(this);
        heroLeft.setOrientation(LinearLayout.VERTICAL);
        hero.addView(heroLeft, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView ht = new TextView(this);
        ht.setText("NEXORA 4K\nCreator Studio");
        ht.setTextColor(Color.WHITE);
        ht.setTextSize(21);
        ht.setTypeface(Typeface.DEFAULT_BOLD);
        heroLeft.addView(ht);

        TextView hs = new TextView(this);
        hs.setText("Video FX • Photo LUTs • Gemini AI • Voice");
        hs.setTextColor(0xffE0F2FE);
        hs.setTextSize(11);
        LinearLayout.LayoutParams hsLp = new LinearLayout.LayoutParams(-2, -2);
        hsLp.topMargin = ui.dp(4);
        hsLp.bottomMargin = ui.dp(10);
        heroLeft.addView(hs, hsLp);

        TextView cta = new TextView(this);
        cta.setText("Launch Video Editor →");
        cta.setTextColor(0xff0F172A);
        cta.setTextSize(12);
        cta.setTypeface(Typeface.DEFAULT_BOLD);
        cta.setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(8));
        cta.setBackground(ui.roundBadge(Color.WHITE, 14));
        ui.attachClickFeel(cta);
        cta.setOnClickListener(v -> { launchNexoraV9Studio(); });
        heroLeft.addView(cta, new LinearLayout.LayoutParams(-2, -2));

        TextView orbIcon = new TextView(this);
        orbIcon.setText("✦");
        orbIcon.setTextColor(Color.WHITE);
        orbIcon.setTextSize(32);
        orbIcon.setGravity(Gravity.CENTER);
        orbIcon.setBackground(ui.roundBadge(0x28FFFFFF, 26));
        hero.addView(orbIcon, new LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)));

        // Horizontal Quick-Start AI Chips
        android.widget.HorizontalScrollView chipScroll = new android.widget.HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(-1, -2);
        csLp.bottomMargin = ui.dp(16);
        root.addView(chipScroll, csLp);

        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);

        ui.chip(chipRow, "🔥 Viral Reel Hook", 0xffEC4899, () -> {
            quickPromptPrefill = "Write 3 viral 5-second Hinglish hooks for a YouTube Short about ";
            screen = 2;
            renderScreen();
        });
        ui.chip(chipRow, "✍️ Hindi Shayari", 0xff8B5CF6, () -> {
            quickPromptPrefill = "Write a deep, emotional 4-line Hindi shayari on ";
            screen = 2;
            renderScreen();
        });
        ui.chip(chipRow, "💻 Code Assistant", 0xff0EA5E9, () -> {
            quickPromptPrefill = "Write clean, working code for ";
            screen = 2;
            renderScreen();
        });
        ui.chip(chipRow, "🎬 30s Video Script", 0xff10B981, () -> {
            quickPromptPrefill = "Create a 30-second high-retention Reels script with visual cues on ";
            screen = 2;
            renderScreen();
        });

        if (session.isAdmin()) {
            LinearLayout adminCard = ui.card(root, "ADMIN CONTROL CENTER", "Customers, Approvals & Audit Logs");
            ui.button(adminCard, "👑 Open Admin Dashboard →", true, interactiveViews, () -> {
                screen = 15;
                renderScreen();
            });
        }

        // Global App Update entry (no longer trapped inside V9 Video Editor)
        if (cachedAvailableUpdate != null) {
            LinearLayout updBanner = ui.card(root, "UPDATE AVAILABLE",
                    "NEXORA v" + cachedAvailableUpdate.getVersionName() + " (" + cachedAvailableUpdate.getVersionCode() + ")");
            ui.text(updBanner, cachedAvailableUpdate.getNotes(), 12, false);
            ui.button(updBanner, "Download & Verify Update →", true, interactiveViews, () ->
                    launchNexoraV9StudioTab("ME"));
        } else {
            ui.settingRow(root, "⬆", "App Version & Updates",
                    "v" + getInstalledVersionName() + " (" + getInstalledVersionCode() + ") • Tap to check updates",
                    0xff0EA5E9, () -> launchNexoraV9StudioTab("ME"));
        }
        triggerGlobalUpdateCheckOnce();

        if (!session.isAccountAllowed()) {
            LinearLayout lockCard = ui.card(root, "ACCOUNT APPROVAL", "Pending Owner Activation");
            ui.text(lockCard, "Status: " + session.getAccountReason() + "\nAsk the owner to approve @" + session.getUsername() + ".", 13, false);
            ui.button(lockCard, "Refresh License Status", true, interactiveViews, () -> runTask(() -> {
                session.syncProfileAndEntitlements();
                AppExecutors.main(this::renderScreen);
            }));
            return;
        }

        // 2-Column Futuristic Bento Grid (Replaces boring vertical button list!)
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(-1, -2);
        r1Lp.bottomMargin = ui.dp(12);
        root.addView(row1, r1Lp);

        ui.bentoTile(row1, "🎬", "Video 4K Studio", "Multi-clip, Beat FX, Audio Sync & MP4", 0xffEC4899, true, () -> { launchNexoraV9Studio(); });
        ui.bentoTile(row1, "🖼", "Photo Pro", "Undo/Redo, HSL, Crop & LUT Filters", 0xff8B5CF6, false, () -> { screen = 11; renderScreen(); });

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(-1, -2);
        r2Lp.bottomMargin = ui.dp(12);
        root.addView(row2, r2Lp);

        ui.bentoTile(row2, "✦", "SUSHANT AI", "Powered by Gemini • Markdown & History", 0xff2563EB, true, () -> { screen = 2; renderScreen(); });
        ui.bentoTile(row2, "🔊", "Neural Voice", "Hindi/English TTS + WAV generator", 0xff0EA5E9, false, () -> { screen = 12; renderScreen(); });

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r3Lp = new LinearLayout.LayoutParams(-1, -2);
        r3Lp.bottomMargin = ui.dp(16);
        root.addView(row3, r3Lp);

        ui.bentoTile(row3, "⚡", "Creator Toolkit", "Hooks, SEO titles, tags & calendar", 0xffF59E0B, true, () -> { screen = 14; renderScreen(); });
        ui.bentoTile(row3, "☁", "Cloud GPU Gen", "fal.ai Text-to-Video & Flux Image", 0xff10B981, false, () -> { screen = 13; renderScreen(); });

        ui.text(root, CREATOR_CREDIT + " • v" + getInstalledVersionName() + " (" + getInstalledVersionCode() + ")", 11, false).setGravity(Gravity.CENTER);
    }

    // ================= TAB 1: STUDIOS HUB =================
    private void renderStudiosHub() {
        buildShell(true, true, "NEXORA Creative Studios");

        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(-1, -2);
        r1Lp.bottomMargin = ui.dp(12);
        root.addView(r1, r1Lp);
        ui.bentoTile(r1, "🎬", "Video Editor 4K", "Free • Multi-Track Timeline, FX, Audio & 4K Export", 0xffEC4899, true, () -> { launchNexoraV9Studio(); });
        ui.bentoTile(r1, "🖼️", "Photo Editor Pro", "Free • Live Sliders, HSL, Layers, Retouch & Export", 0xff8B5CF6, false, () -> { screen = 11; renderScreen(); });

        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(-1, -2);
        r2Lp.bottomMargin = ui.dp(12);
        root.addView(r2, r2Lp);
        ui.bentoTile(r2, "✨", "AI Magic Studio (BYOK)", "Uses Your KeyVault API Key • AI Upscale & Gen", 0xff6366F1, true, () -> { screen = 13; renderScreen(); });
        ui.bentoTile(r2, "🎙️", "Neural Voice & Audio", "Free TTS, Voice FX & Beat Sync", 0xff0EA5E9, false, () -> { screen = 12; renderScreen(); });

        LinearLayout r3 = new LinearLayout(this);
        r3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r3Lp = new LinearLayout.LayoutParams(-1, -2);
        r3Lp.bottomMargin = ui.dp(12);
        root.addView(r3, r3Lp);
        ui.bentoTile(r3, "⚡", "Creator Toolkit", "Hooks, SEO, Scripts & Calendar", 0xffF59E0B, true, () -> { screen = 14; renderScreen(); });
        ui.bentoTile(r3, "🔑", "BYOK API Key Vault", "Manage Gemini, OpenAI, fal.ai Keys", 0xff10B981, false, () -> { screen = 4; renderScreen(); });
    }

    // ================= SCREEN 10: INSTAGRAM-EDITS / CAPCUT FULL-SCREEN NLE STUDIO =================
    private void renderVideoEditorScreen() {
        releaseVideoPreview();
        interactiveViews.clear();
        getWindow().setStatusBarColor(0xff0B0D12);
        getWindow().setNavigationBarColor(0xff0B0D12);

        List<VideoTimelineController.TimelineClip> tClips = timelineCtrl.getClips();
        int selIdx = timelineCtrl.getSelectedIndex();
        if (tClips.isEmpty()) {
            selIdx = -1;
            activePreviewVideo = null;
        } else if (selIdx < 0 || selIdx >= tClips.size()) {
            selIdx = 0;
            timelineCtrl.selectClip(0);
        }
        final int curClipIdx = selIdx;

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(0xff0B0D12);

        // 1. Minimalist Edits Top Header: [✕]   [New project ▾]   [HD/4K]   [Export >]
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(10));

        TextView closeX = new TextView(this);
        closeX.setText("✕");
        closeX.setTextColor(Color.WHITE);
        closeX.setTextSize(18);
        closeX.setPadding(ui.dp(8), ui.dp(4), ui.dp(14), ui.dp(4));
        closeX.setOnClickListener(v -> { screen = 1; renderScreen(); });
        header.addView(closeX);

        TextView projTitle = new TextView(this);
        projTitle.setText("NEXORA Studio ▾");
        projTitle.setTextColor(Color.WHITE);
        projTitle.setTextSize(15);
        projTitle.setTypeface(Typeface.DEFAULT_BOLD);
        projTitle.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        projTitle.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                .setTitle("Project Actions")
                .setItems(new String[]{"📂 Manage Drafts & Auto-Save", "💾 Quick Save Draft", "📂 Restore Latest Draft", "📄 Export Subtitles (.SRT)"}, (d, w) -> {
                    if (w == 0) {
                        com.acf.standalone.media.ProDraftsAndTrackSheet.openDraftsManagerDialog(
                                this, timelineCtrl, session.getUserDirectory("projects"),
                                () -> {
                                    if (!timelineCtrl.getClips().isEmpty()) activePreviewVideo = timelineCtrl.getClips().get(0).sourceFile;
                                    renderVideoEditorScreen();
                                });
                    } else if (w == 1) runTask(() -> {
                        File pj = timelineCtrl.saveProjectToJson("NEXORA_Edits_Draft");
                        AppExecutors.main(() -> Toast.makeText(this, "Saved: " + pj.getName(), Toast.LENGTH_SHORT).show());
                    });
                    else if (w == 2) runTask(() -> {
                        int n = timelineCtrl.loadLatestProject();
                        AppExecutors.main(() -> {
                            if (!timelineCtrl.getClips().isEmpty()) activePreviewVideo = ((timelineCtrl.getClips().isEmpty()) ? null : timelineCtrl.getClips().get(0)).sourceFile;
                            renderVideoEditorScreen();
                            Toast.makeText(this, "Restored " + n + " clips", Toast.LENGTH_SHORT).show();
                        });
                    });
                    else {
                        List<VideoTimelineController.SubtitleCue> cues = timelineCtrl.getSubtitles();
                        if (cues.isEmpty()) { Toast.makeText(this, "No captions added yet", Toast.LENGTH_SHORT).show(); return; }
                        runTask(() -> {
                            StringBuilder srt = new StringBuilder();
                            for (int i = 0; i < cues.size(); i++) {
                                VideoTimelineController.SubtitleCue c = cues.get(i);
                                srt.append(i + 1).append("\n")
                                   .append(String.format(Locale.US, "00:00:%02d,000 --> 00:00:%02d,000\n", (int) c.startSec, (int) c.endSec))
                                   .append(c.text).append("\n\n");
                            }
                            File srtFile = new File(session.getUserDirectory("exports"), "NEXORA_Captions_" + System.currentTimeMillis() + ".srt");
                            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(srtFile)) {
                                fos.write(srt.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                            }
                            mediaLib.exportToPublicDownloads(srtFile, srtFile.getName(), "application/x-subrip");
                            AppExecutors.main(() -> Toast.makeText(this, "Saved Download/" + srtFile.getName(), Toast.LENGTH_LONG).show());
                        });
                    }
                }).show();
        });
        header.addView(projTitle);

        TextView resBadge = new TextView(this);
        boolean is4k = RealEditorStateBinder.SHARED_VIDEO_CFG.ratioPreset == 1;
        resBadge.setText(is4k ? "AI UHD ▾" : "1080P ▾");
        resBadge.setTextColor(Color.WHITE);
        resBadge.setTextSize(12);
        resBadge.setTypeface(Typeface.DEFAULT_BOLD);
        resBadge.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
        resBadge.setOnClickListener(v -> {
            long estMb = Math.max(4L, (timelineCtrl.getTotalDurationMs() / 1000L) * (is4k ? 5L : 2L));
            String[] qOpts = {
                "720p HD • 30 FPS (Compact)",
                "1080p Full HD • 30 FPS (Standard)",
                "1080p Smooth • 60 FPS (High)",
                "4K Ultra HD • 60 FPS (Max Quality)"
            };
            new AlertDialog.Builder(this)
                .setTitle("Export Quality • Est. Size: ~" + estMb + " MB")
                .setItems(qOpts, (d, w) -> {
                    if (w == 0) { RealEditorStateBinder.SHARED_VIDEO_CFG.ratioPreset = 0; RealEditorStateBinder.SHARED_VIDEO_CFG.fpsPreset = 2; }
                    else if (w == 1) { RealEditorStateBinder.SHARED_VIDEO_CFG.ratioPreset = 3; RealEditorStateBinder.SHARED_VIDEO_CFG.fpsPreset = 2; }
                    else if (w == 2) { RealEditorStateBinder.SHARED_VIDEO_CFG.ratioPreset = 3; RealEditorStateBinder.SHARED_VIDEO_CFG.fpsPreset = 3; }
                    else { RealEditorStateBinder.SHARED_VIDEO_CFG.ratioPreset = 1; RealEditorStateBinder.SHARED_VIDEO_CFG.fpsPreset = 3; }
                    renderVideoEditorScreen();
                }).show();
        });
        header.addView(resBadge);

        TextView exportPill = new TextView(this);
        exportPill.setText("Export");
        exportPill.setTextColor(Color.BLACK);
        exportPill.setTextSize(13);
        exportPill.setTypeface(Typeface.DEFAULT_BOLD);
        exportPill.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8));
        GradientDrawable epBg = new GradientDrawable();
        epBg.setColor(Color.parseColor("#22D3EE"));
        epBg.setCornerRadius(ui.dp(18));
        exportPill.setBackground(epBg);
        exportPill.setOnClickListener(v -> {
            if (busy) { Toast.makeText(this, "Export/Task already running...", Toast.LENGTH_SHORT).show(); return; }
            if (timelineCtrl.getClips().isEmpty()) {
                Toast.makeText(this, "Tap + on the timeline to add a video clip first!", Toast.LENGTH_SHORT).show();
                return;
            }
            com.acf.standalone.media.ProNleProSheets.openProExportDialog(this, timelineCtrl.getTotalDurationMs(), () -> {
            LinearLayout expBox = new LinearLayout(this);
            expBox.setOrientation(LinearLayout.VERTICAL);
            expBox.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(12));
            TextView expStatusTv = new TextView(this);
            expStatusTv.setText("Preparing 1080p/4K timeline render...");
            expStatusTv.setTextColor(Color.WHITE);
            expStatusTv.setTextSize(13);
            expBox.addView(expStatusTv);

            android.widget.ProgressBar expProg = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            expProg.setMax(100);
            expProg.setProgress(12);
            LinearLayout.LayoutParams epLp = new LinearLayout.LayoutParams(-1, -2);
            epLp.topMargin = ui.dp(12);
            expBox.addView(expProg, epLp);

            AlertDialog expDlg = new AlertDialog.Builder(this)
                .setTitle("Exporting Video")
                .setView(expBox)
                .setCancelable(false)
                .setNegativeButton("Cancel", (d, w) -> timelineCtrl.cancelExport())
                .create();
            expDlg.show();

            final int[] stepPct = {15};
            final File expAudio = selectedExternalAudio;
            final boolean expHasAudio = (expAudio != null);
            final double expAudioOffset = RealEditorStateBinder.SHARED_VIDEO_CFG.audioSyncOffsetSec;
            final int expRatio = RealEditorStateBinder.SHARED_VIDEO_CFG.ratioPreset;
            final int expFilter = RealEditorStateBinder.SHARED_VIDEO_CFG.filterPreset;
            AppExecutors.io(() -> timelineCtrl.exportTimelineWithTransitionsAndSubtitles(
                expAudio,
                expHasAudio,
                expAudioOffset,
                expRatio,
                expFilter,
                new VideoTimelineController.ExportListener() {
                    @Override public void onProgress(String status) {
                        AppExecutors.main(() -> {
                            stepPct[0] = Math.min(92, stepPct[0] + 18);
                            expProg.setProgress(stepPct[0]);
                            expStatusTv.setText(status + " (" + stepPct[0] + "%)");
                            projTitle.setText(status);
                        });
                    }
                    @Override public void onSuccess(File outputFile) {
                        lastExportedVideoFile = outputFile;
                        activePreviewVideo = outputFile;
                        try {
                            lastExportedVideoUri = mediaLib.exportToPublicDownloads(outputFile, outputFile.getName(), "video/mp4");
                            AppExecutors.main(() -> {
                                expProg.setProgress(100);
                                if (expDlg.isShowing()) expDlg.dismiss();
                                projTitle.setText("NEXORA Studio ▾");
                                new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("Export Complete (100%)")
                                    .setMessage("Saved to Download/" + outputFile.getName())
                                    .setPositiveButton("Share Video", (d, w) -> {
                                        try {
                                            Uri shareUri = lastExportedVideoUri != null ? lastExportedVideoUri : com.acf.standalone.core.LocalMediaProvider.getUriForFile(outputFile);
                                            Intent sh = new Intent(Intent.ACTION_SEND);
                                            sh.setType("video/mp4");
                                            sh.putExtra(Intent.EXTRA_STREAM, shareUri);
                                            sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                            startActivity(Intent.createChooser(sh, "Share Exported Video"));
                                        } catch (Exception ignored) {}
                                    })
                                    .setNegativeButton("Done", (d, w) -> renderVideoEditorScreen())
                                    .show();
                            });
                        } catch (Exception dlEx) {
                            AppExecutors.main(() -> {
                                if (expDlg.isShowing()) expDlg.dismiss();
                                Toast.makeText(MainActivity.this, "Exported internally: " + dlEx.getMessage(), Toast.LENGTH_LONG).show();
                            });
                        }
                    }
                    @Override public void onError(String error) {
                        AppExecutors.main(() -> {
                            if (expDlg.isShowing()) expDlg.dismiss();
                            projTitle.setText("NEXORA Studio ▾");
                            Toast.makeText(MainActivity.this, "Render Error: " + error, Toast.LENGTH_LONG).show();
                        });
                    }
                }
            ));
            });
        });
        header.addView(exportPill);
        shell.addView(header);

        // 2. Explicit 40% Screen Height Video Monitor Canvas + First-Frame Fallback Preview
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int monitorH = Math.max(ui.dp(200), (int)(screenH * 0.40f));
        android.widget.FrameLayout stageFrame = new android.widget.FrameLayout(this);
        stageFrame.setBackgroundColor(0xff05070B);
        LinearLayout.LayoutParams sfLp = new LinearLayout.LayoutParams(-1, monitorH);
        sfLp.leftMargin = ui.dp(12);
        sfLp.rightMargin = ui.dp(12);
        shell.addView(stageFrame, sfLp);

        videoTextureView = new TextureView(this);
        android.widget.FrameLayout.LayoutParams tvLp = new android.widget.FrameLayout.LayoutParams(-1, -1);
        tvLp.gravity = Gravity.CENTER;
        if ("16:9".equals(canvasAspectMode)) {
            tvLp.height = Math.max(ui.dp(170), (int) (monitorH * 0.62f));
        } else if ("1:1".equals(canvasAspectMode)) {
            int sq = Math.min(getResources().getDisplayMetrics().widthPixels - ui.dp(24), monitorH);
            tvLp.width = sq;
            tvLp.height = sq;
        }
        stageFrame.addView(videoTextureView, tvLp);

        // Live Draggable On-Canvas Subtitle / Text Overlay
        final TextView liveOverlayText = new TextView(this);
        liveOverlayText.setTextColor(liveTextColor);
        liveOverlayText.setTextSize(liveTextSizeSp);
        liveOverlayText.setTypeface(Typeface.DEFAULT_BOLD);
        liveOverlayText.setGravity(Gravity.CENTER);
        liveOverlayText.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
        if (liveTextBgBox) {
            GradientDrawable tbBg = new GradientDrawable();
            tbBg.setColor(0xAA000000);
            tbBg.setCornerRadius(ui.dp(8));
            liveOverlayText.setBackground(tbBg);
        }
        List<VideoTimelineController.SubtitleCue> initSubs = timelineCtrl.getSubtitles();
        double initSec = timelineCtrl.getPlayheadMs() / 1000.0;
        String initVis = null;
        for (VideoTimelineController.SubtitleCue sc0 : initSubs) {
            if (initSec >= sc0.startSec && initSec <= sc0.endSec) { initVis = sc0.text; break; }
        }
        if (initVis != null) {
            liveOverlayText.setText(initVis);
            liveOverlayText.setVisibility(View.VISIBLE);
        } else {
            liveOverlayText.setText("");
            liveOverlayText.setVisibility(View.GONE);
        }
        android.widget.FrameLayout.LayoutParams ltOverlayLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
        ltOverlayLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        ltOverlayLp.bottomMargin = ui.dp(26);
        final float[] txtDrag = {0f, 0f};
        liveOverlayText.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                txtDrag[0] = v.getX() - ev.getRawX();
                txtDrag[1] = v.getY() - ev.getRawY();
                return true;
            } else if (ev.getAction() == android.view.MotionEvent.ACTION_MOVE) {
                float nx = Math.max(8f, Math.min(stageFrame.getWidth() - v.getWidth() - 8f, ev.getRawX() + txtDrag[0]));
                float ny = Math.max(8f, Math.min(stageFrame.getHeight() - v.getHeight() - 8f, ev.getRawY() + txtDrag[1]));
                v.setX(nx);
                v.setY(ny);
                liveTextNormX = nx / Math.max(1f, stageFrame.getWidth());
                liveTextNormY = ny / Math.max(1f, stageFrame.getHeight());
                return true;
            }
            return false;
        });
        stageFrame.addView(liveOverlayText, ltOverlayLp);

        if (com.acf.standalone.media.ProTimelinePowerActions.safeZoneEnabled) {
            stageFrame.addView(new com.acf.standalone.media.ProTimelinePowerActions.SafeZoneOverlayView(this),
                    new android.widget.FrameLayout.LayoutParams(-1, -1));
        }
        if (tClips.isEmpty()) {
            TextView centerImport = new TextView(this);
            centerImport.setText("🎬 Tap Here to Import Video");
            centerImport.setTextColor(Color.WHITE);
            centerImport.setTextSize(14);
            centerImport.setTypeface(Typeface.DEFAULT_BOLD);
            centerImport.setGravity(Gravity.CENTER);
            centerImport.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12));
            GradientDrawable ciBg = new GradientDrawable();
            ciBg.setColor(0xFF1E293B);
            ciBg.setCornerRadius(ui.dp(16));
            ciBg.setStroke(2, 0xFF38BDF8);
            centerImport.setBackground(ciBg);
            android.widget.FrameLayout.LayoutParams ciLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
            ciLp.gravity = Gravity.CENTER;
            centerImport.setOnClickListener(v -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setType("video/*");
                startActivityForResult(i, REQ_PICK_VIDEO);
            });
            stageFrame.addView(centerImport, ciLp);
        }
        TextView fsBtn = new TextView(this);
        fsBtn.setText("⛶");
        fsBtn.setTextColor(Color.WHITE);
        fsBtn.setTextSize(14);
        fsBtn.setGravity(Gravity.CENTER);
        fsBtn.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6));
        GradientDrawable fsBg = new GradientDrawable();
        fsBg.setColor(0x880B0D12);
        fsBg.setCornerRadius(ui.dp(10));
        fsBtn.setBackground(fsBg);
        android.widget.FrameLayout.LayoutParams fsLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
        fsLp.gravity = Gravity.BOTTOM | Gravity.END;
        fsLp.rightMargin = ui.dp(10);
        fsLp.bottomMargin = ui.dp(10);
        final boolean[] isExpanded = {false};
        fsBtn.setOnClickListener(v -> {
            isExpanded[0] = !isExpanded[0];
            sfLp.height = isExpanded[0] ? Math.max(ui.dp(340), (int)(screenH * 0.62f)) : monitorH;
            stageFrame.setLayoutParams(sfLp);
        });
        stageFrame.addView(fsBtn, fsLp);
        ProNleVisualKit.applyLiveGradeToTextureView(videoTextureView, ProNleVisualKit.LIVE_VIDEO_GRADE);

        // True CapCut 2-Finger Pinch, Drag & Rotate on Canvas (Does NOT auto-create keyframes unless keyframe mode is active)
        final GradientDrawable transformBorder = new GradientDrawable();
        transformBorder.setColor(Color.TRANSPARENT);
        transformBorder.setStroke(ui.dp(2), Color.parseColor("#38BDF8"));

        final android.view.ScaleGestureDetector pinchDetector = new android.view.ScaleGestureDetector(
                this, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(android.view.ScaleGestureDetector d) {
                        float sf = d.getScaleFactor();
                        if (Float.isNaN(sf) || Float.isInfinite(sf) || sf < 0.5f || sf > 2.0f) return true;
                        liveCanvasZoom = Math.max(0.35f, Math.min(5.0f, liveCanvasZoom * sf));
                        applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot, 1f);
                        return true;
                    }
                });

        final float[] prevMid = {0f, 0f};
        final float[] prevAngle = {0f};
        final boolean[] hasPrevTwo = {false};
        final boolean[] didTransform = {false};

        stageFrame.setOnTouchListener((v, ev) -> {
            List<VideoTimelineController.TimelineClip> nowClips = timelineCtrl.getClips();
            if (nowClips.isEmpty()) return false;
            if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);

            pinchDetector.onTouchEvent(ev);
            int act = ev.getActionMasked();
            int pCount = ev.getPointerCount();

            if (act == android.view.MotionEvent.ACTION_DOWN) {
                prevMid[0] = ev.getX();
                prevMid[1] = ev.getY();
                hasPrevTwo[0] = false;
                didTransform[0] = false;
                stageFrame.setForeground(transformBorder);
                return true;
            } else if (act == android.view.MotionEvent.ACTION_POINTER_DOWN && pCount >= 2) {
                prevMid[0] = (ev.getX(0) + ev.getX(1)) * 0.5f;
                prevMid[1] = (ev.getY(0) + ev.getY(1)) * 0.5f;
                prevAngle[0] = (float) Math.toDegrees(Math.atan2(ev.getY(1) - ev.getY(0), ev.getX(1) - ev.getX(0)));
                hasPrevTwo[0] = true;
                return true;
            } else if (act == android.view.MotionEvent.ACTION_MOVE) {
                if (pCount >= 2) {
                    float midX = (ev.getX(0) + ev.getX(1)) * 0.5f;
                    float midY = (ev.getY(0) + ev.getY(1)) * 0.5f;
                    float ang = (float) Math.toDegrees(Math.atan2(ev.getY(1) - ev.getY(0), ev.getX(1) - ev.getX(0)));
                    if (hasPrevTwo[0]) {
                        float dx2 = midX - prevMid[0];
                        float dy2 = midY - prevMid[1];
                        liveCanvasPanX = Math.max(-900f, Math.min(900f, liveCanvasPanX + dx2));
                        liveCanvasPanY = Math.max(-900f, Math.min(900f, liveCanvasPanY + dy2));
                        float dAng = ang - prevAngle[0];
                        while (dAng > 180f) dAng -= 360f;
                        while (dAng < -180f) dAng += 360f;
                        if (Math.abs(dAng) > 1.8f && !pinchDetector.isInProgress()) {
                            liveCanvasRot = (liveCanvasRot + dAng) % 360f;
                        }
                        applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot, 1f);
                    }
                    prevMid[0] = midX;
                    prevMid[1] = midY;
                    prevAngle[0] = ang;
                    hasPrevTwo[0] = true;
                    didTransform[0] = true;
                } else if (pCount == 1 && !hasPrevTwo[0] && !pinchDetector.isInProgress()) {
                    float dx = ev.getX() - prevMid[0];
                    float dy = ev.getY() - prevMid[1];
                    if (Math.hypot(dx, dy) > 4f) {
                        liveCanvasPanX = Math.max(-900f, Math.min(900f, liveCanvasPanX + dx));
                        liveCanvasPanY = Math.max(-900f, Math.min(900f, liveCanvasPanY + dy));
                        applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot, 1f);
                        didTransform[0] = true;
                    }
                    prevMid[0] = ev.getX();
                    prevMid[1] = ev.getY();
                }
                return true;
            } else if (act == android.view.MotionEvent.ACTION_POINTER_UP) {
                hasPrevTwo[0] = false;
                if (pCount >= 2) {
                    int remIdx = ev.getActionIndex() == 0 ? 1 : 0;
                    prevMid[0] = ev.getX(remIdx);
                    prevMid[1] = ev.getY(remIdx);
                }
                return true;
            } else if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) {
                stageFrame.setForeground(null);
                hasPrevTwo[0] = false;
                if (didTransform[0]) {
                    int targetIdx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
                    if (targetIdx >= 0 && targetIdx < nowClips.size()) {
                        VideoTimelineController.TimelineClip targetClip = nowClips.get(targetIdx);
                        boolean nearExistingKf = false;
                        if (!targetClip.keyframes.isEmpty()) {
                            long cStart = 0L;
                            for (int k = 0; k < targetIdx; k++) cStart += nowClips.get(k).effectiveDurationMs();
                            long relMs = Math.max(0L, timelineCtrl.getPlayheadMs() - cStart);
                            for (VideoTimelineController.ClipKeyframe kf : targetClip.keyframes) {
                                if (Math.abs(kf.timeOffsetMs - relMs) <= 450L) { nearExistingKf = true; break; }
                            }
                        }
                        if (nearExistingKf) {
                            int kCount = timelineCtrl.addOrUpdateKeyframeAtPlayhead(targetIdx, liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, 1.0f, "Ease");
                            Toast.makeText(MainActivity.this, "◆ Keyframe #" + kCount + " updated", Toast.LENGTH_SHORT).show();
                        } else {
                            timelineCtrl.setClipBaseFraming(targetIdx, liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot);
                        }
                    }
                }
                return true;
            }
            return true;
        });

        if (activePreviewVideo == null && !tClips.isEmpty()) {
            activePreviewVideo = tClips.get(curClipIdx >= 0 ? curClipIdx : 0).sourceFile;
        }
        final File toPlay = activePreviewVideo;
        videoTextureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                videoSurface = new Surface(st);
                if (toPlay != null && toPlay.exists()) startTexturePlayback(toPlay);
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {}
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { releaseVideoPreview(); return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
        });

        // 3. Transport Bar (Play/Pause, Split, Timecode 00:00 / 00:00, Undo, Redo) — Exact Image 5 Layout
        LinearLayout transport = new LinearLayout(this);
        transport.setOrientation(LinearLayout.HORIZONTAL);
        transport.setGravity(Gravity.CENTER_VERTICAL);
        transport.setPadding(ui.dp(18), ui.dp(10), ui.dp(18), ui.dp(8));

        TextView playBtn = new TextView(this);
        activePlayBtnRef = playBtn;
        playBtn.setText("▶");
        playBtn.setTextColor(Color.WHITE);
        playBtn.setTextSize(18);
        playBtn.setPadding(ui.dp(8), ui.dp(4), ui.dp(16), ui.dp(4));
        playBtn.setOnClickListener(v -> {
            lastUserScrubAtMs = System.currentTimeMillis();
            if (exoPlayer != null) {
                if (exoPlayer.isPlaying()) exoPlayer.pause();
                else exoPlayer.play();
            } else if (videoPreviewPlayer != null && isPlayerPrepared) {
                try {
                    if (videoPreviewPlayer.isPlaying()) {
                        videoPreviewPlayer.pause();
                    } else {
                        videoPreviewPlayer.start();
                    }
                } catch (Exception ignored) {}
            } else if (toPlay != null && toPlay.exists()) {
                startTexturePlayback(toPlay);
            }
            long curP = timelineCtrl != null ? timelineCtrl.getPlayheadMs() : 0L;
            long totD = timelineCtrl != null ? timelineCtrl.getTotalDurationMs() : 0L;
            nexoraSyncPlayUi(curP, totD);
        });
        transport.addView(playBtn);

        TextView kfDiamondBtn = new TextView(this);
        kfDiamondBtn.setText("◆+");
        kfDiamondBtn.setTextColor(Color.parseColor("#FB7185"));
        kfDiamondBtn.setTextSize(15);
        kfDiamondBtn.setTypeface(Typeface.DEFAULT_BOLD);
        kfDiamondBtn.setPadding(ui.dp(6), ui.dp(2), ui.dp(12), ui.dp(2));
        kfDiamondBtn.setOnClickListener(v -> {
            int targetIdx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
            if (targetIdx >= 0 && targetIdx < timelineCtrl.getClips().size()) {
                float nextZoom = (Math.abs(liveCanvasZoom - 1.0f) < 0.03f) ? 1.25f : liveCanvasZoom;
                liveCanvasZoom = nextZoom;
                int kfCount = timelineCtrl.addOrUpdateKeyframeAtPlayhead(targetIdx, nextZoom, liveCanvasPanX, liveCanvasPanY, 1.0f, "Ease");
                applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, 0f, 1f);
                Toast.makeText(this, "Keyframe #" + kfCount + " (◆) at playhead", Toast.LENGTH_SHORT).show();
                renderVideoEditorScreen();
            } else {
                Toast.makeText(this, "Add a video clip first", Toast.LENGTH_SHORT).show();
            }
        });
        transport.addView(kfDiamondBtn);

        TextView kfDelBtn = new TextView(this);
        kfDelBtn.setText("◆-");
        kfDelBtn.setTextColor(Color.parseColor("#9CA3AF"));
        kfDelBtn.setTextSize(14);
        kfDelBtn.setTypeface(Typeface.DEFAULT_BOLD);
        kfDelBtn.setPadding(ui.dp(4), ui.dp(2), ui.dp(10), ui.dp(2));
        kfDelBtn.setOnClickListener(v -> {
            int targetIdx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
            if (targetIdx >= 0 && timelineCtrl.removeKeyframeNearPlayhead(targetIdx)) {
                Toast.makeText(this, "Keyframe removed", Toast.LENGTH_SHORT).show();
                renderVideoEditorScreen();
            } else {
                long nextMs = timelineCtrl.jumpToNextKeyframeMs(targetIdx);
                if (nextMs >= 0) {
                    if (exoPlayer != null) {
                        exoPlayer.seekGlobalMs(timelineCtrl.getClips(), nextMs);
                    } else if (videoPreviewPlayer != null) {
                        try { videoPreviewPlayer.seekTo((int) nextMs); } catch (Exception ignored) {}
                    }
                    Toast.makeText(this, "Jumped to keyframe", Toast.LENGTH_SHORT).show();
                    renderVideoEditorScreen();
                } else {
                    Toast.makeText(this, "Move playhead onto ◆ to remove", Toast.LENGTH_SHORT).show();
                }
            }
        });
        transport.addView(kfDelBtn);

        ProNleVisualKit.VectorIconView splitIc = new ProNleVisualKit.VectorIconView(this, "split", Color.WHITE);
        splitIc.setOnClickListener(v -> {
            if (curClipIdx >= 0 && curClipIdx < tClips.size()) {
                boolean wasPlaying = (exoPlayer != null && exoPlayer.isPlaying()) || (videoPreviewPlayer != null && isPlayerPrepared && videoPreviewPlayer.isPlaying());
                if (!timelineCtrl.splitClipAtPlayheadMs(timelineCtrl.getPlayheadMs())) {
                    Toast.makeText(this, "Move playhead inside clip before splitting", Toast.LENGTH_SHORT).show();
                } else {
                    lastUserScrubAtMs = System.currentTimeMillis();
                    com.acf.standalone.media.ProNleEffectState.markUserSeek(timelineCtrl.getPlayheadMs());
                    autoPlayOnSurfaceReady = wasPlaying;
                    List<VideoTimelineController.TimelineClip> afterSplit = timelineCtrl.getClips();
                    int sAfter = timelineCtrl.getSelectedIndex();
                    if (!afterSplit.isEmpty() && sAfter >= 0 && sAfter < afterSplit.size()) {
                        activePreviewVideo = afterSplit.get(sAfter).sourceFile;
                    }
                    renderVideoEditorScreen();
                }
            }
        });
        transport.addView(splitIc, new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26)));

        long totalMs = Math.max(0L, timelineCtrl.getTotalDurationMs());
        long playMs = Math.max(0L, Math.min(totalMs, timelineCtrl.getPlayheadMs()));
        TextView tcText = new TextView(this);
        tcText.setText(String.format(Locale.US, "%02d:%02d / %02d:%02d",
                (playMs / 1000) / 60, (playMs / 1000) % 60,
                (totalMs / 1000) / 60, (totalMs / 1000) % 60));
        tcText.setTextColor(Color.WHITE);
        tcText.setTextSize(12);
        tcText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tcText.setGravity(Gravity.CENTER);
        tcText.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        transport.addView(tcText);

        ProNleVisualKit.VectorIconView undoIc = new ProNleVisualKit.VectorIconView(this, "undo", Color.WHITE);
        undoIc.setOnClickListener(v -> { if (timelineCtrl.undo()) renderVideoEditorScreen(); });
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26));
        uLp.rightMargin = ui.dp(14);
        transport.addView(undoIc, uLp);

        ProNleVisualKit.VectorIconView redoIc = new ProNleVisualKit.VectorIconView(this, "redo", Color.WHITE);
        redoIc.setOnClickListener(v -> { if (timelineCtrl.redo()) renderVideoEditorScreen(); });
        transport.addView(redoIc, new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26)));

        shell.addView(transport);

        // Seekbar synced to Playhead
        SeekBar scrubBar = new SeekBar(this);
        scrubBar.setMax(1000);
        scrubBar.setProgress(totalMs > 0 ? (int) ((playMs * 1000L) / totalMs) : 0);
        scrubBar.setPadding(ui.dp(18), 0, ui.dp(18), ui.dp(4));
        scrubBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u || totalMs <= 0) return;
                long ms = (totalMs * p) / 1000L;
                timelineCtrl.seekPlayheadMs(ms);
                tcText.setText(String.format(Locale.US, "%02d:%02d / %02d:%02d",
                        (ms / 1000) / 60, (ms / 1000) % 60,
                        (totalMs / 1000) / 60, (totalMs / 1000) % 60));
                List<VideoTimelineController.TimelineClip> sClips = timelineCtrl.getClips();
                long acc = 0L;
                for (int k = 0; k < sClips.size(); k++) {
                    VideoTimelineController.TimelineClip sc = sClips.get(k);
                    long eff = Math.max(200L, sc.effectiveDurationMs());
                    if (ms <= acc + eff || k == sClips.size() - 1) {
                        long rel = Math.max(0L, Math.min(eff, ms - acc));
                        float[] tr = VideoTimelineController.evaluateClipTransform(sc, rel);
                        liveCanvasZoom = tr[0];
                        liveCanvasPanX = tr[1];
                        liveCanvasPanY = tr[2];
                        applyCanvasTransform(tr[0], tr[1], tr[2], tr[3], tr[4]);
                        if (exoPlayer != null) {
                            exoPlayer.seekGlobalMs(sClips, ms);
                        } else if (videoPreviewPlayer != null && isPlayerPrepared && sc.sourceFile.equals(activePreviewVideo)) {
                            try {
                                int dur = videoPreviewPlayer.getDuration(); int targetMediaMs = dur > 0 ? (int) Math.min(Math.max(1, dur - 10), sc.trimStartMs + rel) : (int) (sc.trimStartMs + rel);
                                videoPreviewPlayer.seekTo(targetMediaMs);
                            } catch (Exception ignored) {}
                        }
                        break;
                    }
                    acc += eff;
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { lastUserScrubAtMs = System.currentTimeMillis(); }
            @Override public void onStopTrackingTouch(SeekBar s) { lastUserScrubAtMs = System.currentTimeMillis(); }
        });
        scrubBar.setVisibility(View.GONE);
        shell.addView(scrubBar);
        if (activeTcTicker != null) {
            mainUiHandler.removeCallbacks(activeTcTicker);
        }
        activeTcTicker = new Runnable() {
            @Override public void run() {
                try {
                    boolean seekLocked = (System.currentTimeMillis() - lastUserScrubAtMs < 650L)
                            || com.acf.standalone.media.ProNleEffectState.isSeekLocked();
                    long curPh = timelineCtrl.getPlayheadMs();
                    long totDur = Math.max(0L, timelineCtrl.getTotalDurationMs());
                    nexoraSyncPlayUi(curPh, totDur);
                    if (seekLocked) {
                        mainUiHandler.postDelayed(this, (exoPlayer != null && exoPlayer.isPlaying()) ? 80L : 250L);
                        return;
                    }
                    if (((exoPlayer != null && exoPlayer.isPlaying()) || (videoPreviewPlayer != null && isPlayerPrepared && videoPreviewPlayer.isPlaying())) && !seekLocked) {
                        List<VideoTimelineController.TimelineClip> nowClips = timelineCtrl.getClips();
                        int aIdx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : 0;
                        if (aIdx >= 0 && aIdx < nowClips.size()) {
                            VideoTimelineController.TimelineClip curClip = nowClips.get(aIdx);
                            long rawMediaMs = (exoPlayer != null) ? exoPlayer.getGlobalPositionMs(nowClips) : Math.max(0L, videoPreviewPlayer.getCurrentPosition());
                            if (curClip.trimEndMs > curClip.trimStartMs && rawMediaMs >= curClip.trimEndMs) {
                                int nextIdx = (aIdx + 1 < nowClips.size()) ? (aIdx + 1) : 0;
                                timelineCtrl.selectClip(nextIdx);
                                VideoTimelineController.TimelineClip nextClip = nowClips.get(nextIdx);
                                if (!nextClip.sourceFile.equals(activePreviewVideo)) {
                                    activePreviewVideo = nextClip.sourceFile;
                                    startTexturePlayback(activePreviewVideo);
                                } else if (exoPlayer != null) {
                                    exoPlayer.seekGlobalMs(nowClips, nextClip.trimStartMs);
                                } else if (videoPreviewPlayer != null) {
                                    videoPreviewPlayer.seekTo((int) nextClip.trimStartMs);
                                }
                            } else {
                                long cStart = 0L;
                                for (int k = 0; k < aIdx; k++) cStart += nowClips.get(k).effectiveDurationMs();
                                long rel = Math.max(0L, Math.min(curClip.effectiveDurationMs(), rawMediaMs - curClip.trimStartMs));
                                long globalPos = cStart + rel;
                                long durPos = Math.max(1L, timelineCtrl.getTotalDurationMs());
                                timelineCtrl.seekPlayheadMs(globalPos);
                                ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS = globalPos;
                                String tickStr = String.format(Locale.US, "%02d:%02d / %02d:%02d",
                                        (globalPos / 1000) / 60, (globalPos / 1000) % 60,
                                        (durPos / 1000) / 60, (durPos / 1000) % 60);
                                tcText.setText(tickStr);
                                View ltc2 = shell.findViewWithTag("capcut_left_timecode");
                                if (ltc2 instanceof TextView) ((TextView) ltc2).setText(tickStr);
                                // H-09: scrubBar is GONE — skipped dead progress update
                                View scView = shell.findViewWithTag("capcut_timeline_scroll");
                                if (scView instanceof android.widget.HorizontalScrollView) {
                                    float dens = getResources().getDisplayMetrics().density;
                                    int pxSec = Math.max(Math.round(26f * dens), Math.round(ProNleWorkspaceBuilder.PX_PER_SEC * dens * ProNleWorkspaceBuilder.TIMELINE_ZOOM));
                                    ((android.widget.HorizontalScrollView) scView).scrollTo(Math.round((globalPos / 1000f) * pxSec), 0);
                                }
                                float[] tr = VideoTimelineController.evaluateClipTransform(curClip, rel);
                                float fxZoom = tr[0], fxTx = tr[1], fxTy = tr[2], fxRot = tr[3], fxAlpha = tr[4];

                                // Live Transition Preview near clip end (last 550ms)
                                long remMs = Math.max(0L, curClip.effectiveDurationMs() - rel);
                                float[] tr5 = {fxZoom, fxTx, fxTy, fxRot, fxAlpha};
                                if (curClip.transitionOut != VideoTimelineController.TransitionType.NONE && remMs < 550L) {
                                    float tp = 1f - (remMs / 550f);
                                    com.acf.standalone.media.ProEffectsTransitionsCatalog.applyLiveTransitionTransform(
                                            curClip.transitionOut,
                                            com.acf.standalone.media.ProEffectsTransitionsCatalog.activeTransitionLabel,
                                            tp, tr5);
                                }

                                // Live Video Effect Preview (only within [effectStartMs, effectEndMs])
                                String activeFx = ProNleEffectState.activeEffect;
                                float fxInt = Math.max(0.05f, ProNleEffectState.intensity / 100f);
                                float fxSpd = ProNleEffectState.speed;
                                if (ProNleEffectState.isEffectActiveAt(globalPos)) {
                                    com.acf.standalone.media.ProEffectsTransitionsCatalog.applyLiveEffectTransform(
                                            activeFx, globalPos, fxInt, fxSpd, tr5);
                                }
                                fxZoom = tr5[0]; fxTx = tr5[1]; fxTy = tr5[2]; fxRot = tr5[3]; fxAlpha = tr5[4];

                                if (!curClip.keyframes.isEmpty()) {
                                    liveCanvasZoom = fxZoom;
                                    liveCanvasPanX = fxTx;
                                    liveCanvasPanY = fxTy;
                                }
                                applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, fxRot, fxAlpha);
                                if (videoTextureView != null) {
                                    ProNleVisualKit.applyGpuLiveEffect(
                                            videoTextureView,
                                            ProNleEffectState.isEffectActiveAt(globalPos) ? activeFx : "None",
                                            fxInt);
                                }

                                // Sync Live Text Overlay to current playhead second
                                double curSec = globalPos / 1000.0;
                                String visibleCaption = null;
                                for (VideoTimelineController.SubtitleCue sc : timelineCtrl.getSubtitles()) {
                                    if (curSec >= sc.startSec && curSec <= sc.endSec) {
                                        visibleCaption = sc.text;
                                    }
                                }
                                if (visibleCaption != null) {
                                    liveOverlayText.setText(com.acf.standalone.media.ProNleKaraokeCaptionsHelper.buildLiveHighlightedLine(
                                            visibleCaption, curSec - 0.1, curSec + 2.9, curSec, "Yellow Pop"));
                                    liveOverlayText.setVisibility(View.VISIBLE);
                                } else {
                                    liveOverlayText.setText("");
                                    liveOverlayText.setVisibility(View.GONE);
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {}
                mainUiHandler.postDelayed(this, 80L);
            }
        };
        mainUiHandler.postDelayed(activeTcTicker, 350L);

        // 4. CapCut Multi-Track Filmstrip Timeline (Mute + Filmstrip + +Add Audio + +Add Text)
        String subSum = timelineCtrl.getSubtitles().isEmpty() ? "" : (timelineCtrl.getSubtitles().size() + " captions");
        ProNleWorkspaceBuilder.ACTIVE_AUDIO_FILE = selectedExternalAudio;
        ProNleWorkspaceBuilder.ACTIVE_BEAT_MARKERS = timelineCtrl.getBeatMarkers();
        String audSum = selectedExternalAudio != null ? selectedExternalAudio.getName() : null;
        boolean tmpMuted = !tClips.isEmpty();
        for (VideoTimelineController.TimelineClip mc : tClips) {
            if (mc.volume > 0f) { tmpMuted = false; break; }
        }
        final boolean anyMuted = tmpMuted;
        final View timelineView = ProNleWorkspaceBuilder.buildEditsFilmstripTimeline(
                this, tClips, curClipIdx, playMs, anyMuted, audSum, subSum,
                idx -> {
                    List<VideoTimelineController.TimelineClip> latest = timelineCtrl.getClips();
                    if (idx >= 0 && idx < latest.size()) {
                        timelineCtrl.selectClip(idx);
                        VideoTimelineController.TimelineClip picked = latest.get(idx);
                        activePreviewVideo = picked.sourceFile;
                        float[] initTr = VideoTimelineController.evaluateClipTransform(picked, 0L);
                        liveCanvasZoom = initTr[0];
                        liveCanvasPanX = initTr[1];
                        liveCanvasPanY = initTr[2];
                        liveCanvasRot = initTr[3];
                        liveFlipX = 1f;
                        liveFlipY = 1f;
                        renderVideoEditorScreen();
                    }
                },
                idx -> {
                    timelineCtrl.selectClip(idx);
                    View sh = shell.findViewWithTag("nexora_editor_sheet");
                    if (sh instanceof LinearLayout) {
                        ProNleWorkspaceBuilder.openTransitionSheet(this, (LinearLayout) sh, idx, new ProNleWorkspaceBuilder.StudioDockCallback() {
                            @Override public void onApplyTransition(String transitionName) {
                                timelineCtrl.setClipTransitionOut(idx, safeTransition(transitionName));
                                renderVideoEditorScreen();
                            }
                            @Override public void onApplyTransitionToAll(String transitionName) {
                                VideoTimelineController.TransitionType tt = safeTransition(transitionName);
                                for (int k = 0; k < timelineCtrl.getClips().size(); k++) {
                                    timelineCtrl.setClipTransitionOut(k, tt);
                                }
                                Toast.makeText(MainActivity.this, "Applied " + transitionName + " to all clips", Toast.LENGTH_SHORT).show();
                                renderVideoEditorScreen();
                            }
                        });
                    }
                },
                () -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setType("video/*");
                    startActivityForResult(i, REQ_PICK_VIDEO);
                },
                () -> {
                    boolean nextMute = !anyMuted;
                    timelineCtrl.toggleMuteAllClips(nextMute);
                    if (videoPreviewPlayer != null) {
                        float v = nextMute ? 0f : 1f;
                        videoPreviewPlayer.setVolume(v, v);
                    }
                    Toast.makeText(this, nextMute ? "Original sounds muted" : "Original sounds unmuted", Toast.LENGTH_SHORT).show();
                    renderVideoEditorScreen();
                },
                () -> {
                    if (curClipIdx < 0) { Toast.makeText(this, "Import a video clip first", Toast.LENGTH_SHORT).show(); return; }
                    String[] cOpts = {"3s Clips", "5s Clips", "10s Clips", "15s Clips", "30s Clips"};
                    int[] cSecs = {3, 5, 10, 15, 30};
                    new AlertDialog.Builder(this)
                        .setTitle("AI Clipper • Auto-Split Video")
                        .setItems(cOpts, (d, w) -> {
                            int n = timelineCtrl.autoSplitClipBySeconds(curClipIdx, cSecs[w]);
                            Toast.makeText(this, "Split into " + n + " clips (" + cSecs[w] + "s)", Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        }).show();
                },
                () -> {
                    com.acf.standalone.media.ProDraftsAndTrackSheet.extractCoverToPictures(
                            MainActivity.this, timelineCtrl, activePreviewVideo, session.getUserDirectory("photos"));
                },
                () -> {
                    View sh = shell.findViewWithTag("nexora_editor_sheet");
                    if (sh instanceof LinearLayout) {
                        ProNleWorkspaceBuilder.openAudioSheet(MainActivity.this, (LinearLayout) sh, new ProNleWorkspaceBuilder.StudioDockCallback() {
                            @Override public void onAttachAudio() {
                                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                                i.addCategory(Intent.CATEGORY_OPENABLE);
                                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                i.setType("audio/*");
                                startActivityForResult(i, REQ_PICK_AUDIO);
                            }
                            @Override public void onAttachSpecificAudio(File audioFile) {
                                if (audioFile != null && audioFile.exists()) {
                                    selectedExternalAudio = audioFile;
                                    RealEditorStateBinder.SHARED_VIDEO_CFG.externalAudioFile = audioFile;
                                    if (RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode == 0) RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode = 2;
                                    renderVideoEditorScreen();
                                }
                            }
                            @Override public void onExtractAudio() {
                                runTask(() -> {
                                    File extAud = videoEngine.extractAudioToM4a();
                                    selectedExternalAudio = extAud;
                                    RealEditorStateBinder.SHARED_VIDEO_CFG.externalAudioFile = extAud;
                                    if (RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode == 0) RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode = 2;
                                    mediaLib.exportToPublicDownloads(extAud, extAud.getName(), "audio/mp4");
                                    AppExecutors.main(() -> {
                                        Toast.makeText(MainActivity.this, "Extracted & Attached: " + extAud.getName(), Toast.LENGTH_LONG).show();
                                        renderVideoEditorScreen();
                                    });
                                });
                            }
                            @Override public void onRemoveAudioTrack() {
                                selectedExternalAudio = null;
                                RealEditorStateBinder.SHARED_VIDEO_CFG.externalAudioFile = null;
                                RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode = 0;
                                renderVideoEditorScreen();
                            }
                        });
                    }
                },
                () -> {
                    EditText et = new EditText(this);
                    et.setHint("Enter text / caption...");
                    new AlertDialog.Builder(this)
                        .setTitle("Add Text Overlay")
                        .setView(et)
                        .setPositiveButton("Add", (d, w) -> {
                            String txt = et.getText().toString().trim();
                            if (!txt.isEmpty()) {
                                double st = timelineCtrl.getPlayheadMs() / 1000.0;
                                String posTag = liveTextNormY < 0.35f ? "top" : (liveTextNormY < 0.65f ? "center" : "bottom");
                                timelineCtrl.addSubtitle(txt, st, st + 3.0, posTag, "white");
                                renderVideoEditorScreen();
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                },
                new ProNleWorkspaceBuilder.StudioDockCallback() {
                    @Override public void onTrimClip(int clipIdx, long newStartMs, long newEndMs) {
                        timelineCtrl.trimClipEdges(clipIdx, newStartMs, newEndMs);
                        renderVideoEditorScreen();
                    }
                    @Override public void onTimelineZoomChanged(float newZoom) {
                        renderVideoEditorScreen();
                    }
                    @Override public void onTimelineScrubMs(long ms) {
                        lastUserScrubAtMs = System.currentTimeMillis();
                        com.acf.standalone.media.ProNleEffectState.markUserSeek(ms);
                        ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS = ms;
                        long tMax = Math.max(1L, timelineCtrl.getTotalDurationMs());
                        timelineCtrl.seekPlayheadMs(ms);
                        String fmtTc = String.format(Locale.US, "%02d:%02d / %02d:%02d",
                                (ms / 1000) / 60, (ms / 1000) % 60,
                                (tMax / 1000) / 60, (tMax / 1000) % 60);
                        tcText.setText(fmtTc);
                        View ltc = shell.findViewWithTag("capcut_left_timecode");
                        if (ltc instanceof TextView) ((TextView) ltc).setText(fmtTc);
                        List<VideoTimelineController.TimelineClip> sClips = timelineCtrl.getClips();
                        long acc = 0L;
                        for (int k = 0; k < sClips.size(); k++) {
                            VideoTimelineController.TimelineClip sc = sClips.get(k);
                            long eff = Math.max(200L, sc.effectiveDurationMs());
                            if (ms <= acc + eff || k == sClips.size() - 1) {
                                long rel = Math.max(0L, Math.min(eff, ms - acc));
                                float[] tr = VideoTimelineController.evaluateClipTransform(sc, rel);
                                liveCanvasZoom = tr[0];
                                liveCanvasPanX = tr[1];
                                liveCanvasPanY = tr[2];
                                liveCanvasRot = tr[3];
                                applyCanvasTransform(tr[0], tr[1], tr[2], tr[3], tr[4]);
                                if (exoPlayer != null) {
                                    exoPlayer.seekGlobalMs(sClips, ms);
                                } else if (videoPreviewPlayer != null && isPlayerPrepared && sc.sourceFile.equals(activePreviewVideo)) {
                                    try {
                                        int targetMediaMs = (int) Math.min(Math.max(1, videoPreviewPlayer.getDuration() - 10), sc.trimStartMs + rel);
                                        videoPreviewPlayer.seekTo(targetMediaMs);
                                    } catch (Exception ignored) {}
                                }
                                break;
                            }
                            acc += eff;
                        }
                    }
                }
        );
        shell.addView(timelineView);

        // 5. Crisp Vector Icon Bottom Toolbar + Persistent Dark Bottom Sheet
        Bitmap sampleFrame = null;
        String activeUidV = globalPrefs.getString("user_id", globalPrefs.getString("uid", ""));
        shell.addView(ProNleWorkspaceBuilder.buildEditsVideoBottomToolbar(
                this, (!tClips.isEmpty() && curClipIdx >= 0), videoTextureView, sampleFrame, globalPrefs, keyVault, activeUidV,
                new ProNleWorkspaceBuilder.StudioDockCallback() {
                    @Override public void onPhotoUpdated() {}
                    @Override public void onVideoUpdated() {
                        long ph = timelineCtrl != null ? timelineCtrl.getPlayheadMs() : 0L;
                        float fxZoom = liveCanvasZoom, fxTx = liveCanvasPanX, fxTy = liveCanvasPanY, fxRot = liveCanvasRot, fxAlpha = 1f;
                        if (ProNleEffectState.isEffectActiveAt(ph)) {
                            float fxInt = Math.max(0.05f, ProNleEffectState.intensity / 100f);
                            if ("Shake".equals(ProNleEffectState.activeEffect)) {
                                fxTx += 12f * fxInt;
                                fxRot += 2.5f * fxInt;
                            } else if ("Ripple".equals(ProNleEffectState.activeEffect) || "Diamond Zoom".equals(ProNleEffectState.activeEffect)) {
                                fxZoom *= (1f + 0.08f * fxInt);
                            }
                        }
                        applyCanvasTransform(fxZoom, fxTx, fxTy, fxRot, fxAlpha);
                    }
                    @Override public void onLiveClipVolumeChanged(float volume) {
                        int idx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
                        if (idx >= 0 && idx < timelineCtrl.getClips().size()) {
                            timelineCtrl.setClipVolume(idx, volume);
                        }
                        if (exoPlayer != null) {
                            exoPlayer.setVolume(volume);
                        } else if (videoPreviewPlayer != null) {
                            videoPreviewPlayer.setVolume(volume, volume);
                        }
                    }
                    @Override public void onApplyClipAnimation(String mode, String animName, float durationSec) {
                        int idx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
                        if (idx >= 0 && idx < timelineCtrl.getClips().size()) {
                            timelineCtrl.setClipAnimation(idx, mode, animName, durationSec);
                            float[] tr = VideoTimelineController.evaluateClipTransform(timelineCtrl.getClips().get(idx), 150L);
                            applyCanvasTransform(tr[0], tr[1], tr[2], tr[3], tr[4]);
                            renderVideoEditorScreen();
                        }
                    }
                    @Override public void onAspectRatioChanged(String ratioLabel) {
                        if (ratioLabel.contains("16:9")) canvasAspectMode = "16:9";
                        else if (ratioLabel.contains("1:1")) canvasAspectMode = "1:1";
                        else if (ratioLabel.contains("4:5")) canvasAspectMode = "4:5";
                        else if (ratioLabel.contains("3:4")) canvasAspectMode = "3:4";
                        else if (ratioLabel.contains("2.39:1")) canvasAspectMode = "2.39:1";
                        else if (ratioLabel.contains("9:16")) canvasAspectMode = "9:16";
                        renderVideoEditorScreen();
                    }
                    @Override public void onLiveEffectChanged(String fxName) {
                        if (fxName == null || "None".equalsIgnoreCase(fxName) || com.acf.standalone.media.ProNleEffectState.EFFECT_NONE.equalsIgnoreCase(fxName)) {
                            com.acf.standalone.media.ProNleEffectState.clearEffect();
                        } else {
                            com.acf.standalone.media.ProNleEffectState.setActiveEffect(fxName);
                            com.acf.standalone.media.ProNleEffectState.intensity = ProNleWorkspaceBuilder.ACTIVE_FX_INTENSITY * 100f;
                            com.acf.standalone.media.ProNleEffectState.speed = ProNleWorkspaceBuilder.ACTIVE_FX_SPEED;
                        }
                        renderVideoEditorScreen();
                    }
                    @Override public void onStyleLiveText(int color, boolean hasBgBox, float sizeSp) {
                        liveTextColor = color;
                        liveTextBgBox = hasBgBox;
                        liveTextSizeSp = sizeSp;
                        renderVideoEditorScreen();
                    }
                    @Override public void onReplaceSelectedClip() {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        i.setType("video/*");
                        startActivityForResult(i, REQ_PICK_VIDEO);
                    }
                    @Override public void onLiveVideoSpeedChanged(float speed) {
                        if (exoPlayer != null) {
                            exoPlayer.setSpeed(speed);
                        } else if (videoPreviewPlayer != null && isPlayerPrepared && Build.VERSION.SDK_INT >= 23) {
                            try {
                                android.media.PlaybackParams pp = videoPreviewPlayer.getPlaybackParams();
                                if (pp != null) videoPreviewPlayer.setPlaybackParams(pp.setSpeed(speed));
                            } catch (Exception ignored) {}
                        }
                    }
                    @Override public void onRenderVideoNow() { exportPill.performClick(); }
                    @Override public void onAttachSpecificAudio(File audioFile) {
                        if (audioFile != null && audioFile.exists()) {
                            selectedExternalAudio = audioFile;
                            RealEditorStateBinder.SHARED_VIDEO_CFG.externalAudioFile = audioFile;
                            if (RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode == 0) {
                                RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode = 2;
                            }
                            Toast.makeText(MainActivity.this, "Added audio: " + audioFile.getName(), Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        }
                    }
                    @Override public void onRemoveAudioTrack() {
                        selectedExternalAudio = null;
                        RealEditorStateBinder.SHARED_VIDEO_CFG.externalAudioFile = null;
                        RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode = 0;
                        Toast.makeText(MainActivity.this, "External audio removed", Toast.LENGTH_SHORT).show();
                        renderVideoEditorScreen();
                    }
                    @Override public void onAttachAudio() {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        i.setType("audio/*");
                        startActivityForResult(i, REQ_PICK_AUDIO);
                    }
                    @Override public void onExtractAudio() {
                        runTask(() -> {
                            File extAud = videoEngine.extractAudioToM4a();
                            selectedExternalAudio = extAud;
                            RealEditorStateBinder.SHARED_VIDEO_CFG.externalAudioFile = extAud;
                            if (RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode == 0) {
                                RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode = 2;
                            }
                            mediaLib.exportToPublicDownloads(extAud, extAud.getName(), "audio/mp4");
                            AppExecutors.main(() -> {
                                Toast.makeText(MainActivity.this, "Extracted & Attached: " + extAud.getName(), Toast.LENGTH_LONG).show();
                                renderVideoEditorScreen();
                            });
                        });
                    }
                    @Override public void onAutoSplitSeconds(int seconds) {
                        if (curClipIdx < 0 || curClipIdx >= timelineCtrl.getClips().size()) {
                            Toast.makeText(MainActivity.this, "Add a video clip first!", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        int count = timelineCtrl.autoSplitClipBySeconds(curClipIdx, seconds);
                        Toast.makeText(MainActivity.this, "Auto-Split into " + count + " clips (" + seconds + "s each)!", Toast.LENGTH_LONG).show();
                        renderVideoEditorScreen();
                    }
                    @Override public void onSplitAtPlayhead() {
                        if (timelineCtrl.getClips().isEmpty()) {
                            Toast.makeText(MainActivity.this, "Add a video clip first", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        boolean wasPlaying = (exoPlayer != null && exoPlayer.isPlaying()) || (videoPreviewPlayer != null && isPlayerPrepared && videoPreviewPlayer.isPlaying());
                        int idx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
                        if (timelineCtrl.splitClipAtPlayhead(idx)) {
                            lastUserScrubAtMs = System.currentTimeMillis();
                            com.acf.standalone.media.ProNleEffectState.markUserSeek(timelineCtrl.getPlayheadMs());
                            autoPlayOnSurfaceReady = wasPlaying;
                            int selAfter = timelineCtrl.getSelectedIndex();
                            List<VideoTimelineController.TimelineClip> afterSplit = timelineCtrl.getClips();
                            if (!afterSplit.isEmpty() && selAfter >= 0 && selAfter < afterSplit.size()) {
                                activePreviewVideo = afterSplit.get(selAfter).sourceFile;
                            }
                            int totalC = afterSplit.size();
                            Toast.makeText(MainActivity.this, "Split done! Clips: " + totalC + " (Active #" + (selAfter + 1) + ")", Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        } else {
                            Toast.makeText(MainActivity.this, "Move timeline playhead inside clip (away from edges) to split", Toast.LENGTH_SHORT).show();
                        }
                    }
                    @Override public void onMoveClipLeft() {
                        int idx = timelineCtrl.getSelectedIndex();
                        if (idx > 0 && timelineCtrl.moveClipLeft(idx)) {
                            Toast.makeText(MainActivity.this, "Moved Clip #" + (idx + 1) + " Left", Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        } else {
                            Toast.makeText(MainActivity.this, "Already at leftmost position", Toast.LENGTH_SHORT).show();
                        }
                    }
                    @Override public void onMoveClipRight() {
                        int idx = timelineCtrl.getSelectedIndex();
                        if (idx >= 0 && idx < timelineCtrl.getClips().size() - 1 && timelineCtrl.moveClipRight(idx)) {
                            Toast.makeText(MainActivity.this, "Moved Clip #" + (idx + 1) + " Right", Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        } else if (idx >= 0 && timelineCtrl.getClips().size() == 1) {
                            Toast.makeText(MainActivity.this, "Add another clip to reorder", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(MainActivity.this, "Already at rightmost position", Toast.LENGTH_SHORT).show();
                        }
                    }
                    @Override public void onAddKeyframe() {
                        int targetIdx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
                        if (targetIdx >= 0 && targetIdx < timelineCtrl.getClips().size()) {
                            int kfCount = timelineCtrl.addKeyframeAtPlayhead(targetIdx, 1.15f, 1.0f, "Ease-In-Out");
                            Toast.makeText(MainActivity.this, "Keyframe #" + kfCount + " added to Clip #" + (targetIdx + 1), Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        }
                    }
                    @Override public void onAddAnotherClip() {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        i.setType("video/*");
                        startActivityForResult(i, REQ_PICK_VIDEO);
                    }
                    @Override public void onDuplicateSelectedClip() {
                        if (curClipIdx >= 0 && timelineCtrl.duplicateClip(curClipIdx)) renderVideoEditorScreen();
                    }
                    @Override public void onDeleteSelectedClip() {
                        int idx = timelineCtrl.getSelectedIndex();
                        if (idx >= 0 && timelineCtrl.deleteClip(idx)) {
                            List<VideoTimelineController.TimelineClip> rem = timelineCtrl.getClips();
                            activePreviewVideo = rem.isEmpty() ? null : rem.get(Math.max(0, timelineCtrl.getSelectedIndex())).sourceFile;
                            Toast.makeText(MainActivity.this, rem.isEmpty() ? "Clip removed" : ("Remaining clips: " + rem.size()), Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        }
                    }
                    @Override public void onToggleMuteAll() {
                        List<VideoTimelineController.TimelineClip> live = timelineCtrl.getClips();
                        boolean anyAudible = false;
                        for (VideoTimelineController.TimelineClip mc : live) {
                            if (mc.volume > 0f) { anyAudible = true; break; }
                        }
                        timelineCtrl.toggleMuteAllClips(anyAudible);
                        if (exoPlayer != null) exoPlayer.setVolume(anyAudible ? 0f : 1f);
                        else if (videoPreviewPlayer != null) {
                            float v = anyAudible ? 0f : 1f;
                            videoPreviewPlayer.setVolume(v, v);
                        }
                        renderVideoEditorScreen();
                    }
                    @Override public void onGrabFrame() {
                        if (activePreviewVideo == null || !activePreviewVideo.exists()) return;
                        runTask(() -> {
                            android.media.MediaMetadataRetriever mmr = new android.media.MediaMetadataRetriever();
                            try {
                                mmr.setDataSource(activePreviewVideo.getAbsolutePath());
                                Bitmap frame = mmr.getFrameAtTime(timelineCtrl.getPlayheadMs() * 1000L);
                                if (frame != null) {
                                    File png = new File(session.getUserDirectory("photos"), "Frame_" + System.currentTimeMillis() + ".png");
                                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(png)) {
                                        frame.compress(Bitmap.CompressFormat.PNG, 100, fos);
                                    }
                                    mediaLib.exportToPublicDownloads(png, png.getName(), "image/png");
                                    AppExecutors.main(() -> Toast.makeText(MainActivity.this, "Saved Frame: Download/" + png.getName(), Toast.LENGTH_LONG).show());
                                }
                            } finally { try { mmr.release(); } catch (Exception ignored) {} }
                        });
                    }
                    @Override public void onApplyTransition(String transitionName) {
                        int activeIdx = timelineCtrl.getSelectedIndex();
                        if (activeIdx >= 0 && activeIdx < timelineCtrl.getClips().size()) {
                            try {
                                timelineCtrl.setClipTransitionOut(activeIdx, safeTransition(transitionName));
                                renderVideoEditorScreen();
                            } catch (Exception ignored) {}
                        }
                    }
                    @Override public void onApplyTransitionToAll(String transitionName) {
                        try {
                            VideoTimelineController.TransitionType tt = safeTransition(transitionName);
                            List<VideoTimelineController.TimelineClip> all = timelineCtrl.getClips();
                            for (int i = 0; i < all.size(); i++) {
                                timelineCtrl.setClipTransitionOut(i, tt);
                            }
                            Toast.makeText(MainActivity.this, "Applied " + transitionName + " to all clips", Toast.LENGTH_SHORT).show();
                            renderVideoEditorScreen();
                        } catch (Exception ignored) {}
                    }
                    @Override public void onAddSubtitleText(String text) {
                        double st = timelineCtrl.getPlayheadMs() / 1000.0;
                        timelineCtrl.addSubtitle(text, st, st + 3.0, "bottom", "white");
                        renderVideoEditorScreen();
                    }
                    @Override public void onOpenAiByok(String toolTitle) { screen = 13; renderScreen(); }
                    @Override public void onNavigateToApiVault() { screen = 4; renderScreen(); }
                    @Override public void onOpenVoiceStudio() { screen = 12; renderScreen(); }
                    @Override public void onAddBeatMarker() {
                        long ph = timelineCtrl.getPlayheadMs();
                        timelineCtrl.addBeatAtPlayhead();
                        com.acf.standalone.media.ProNleEffectState.addBeat(ph);
                        ProNleWorkspaceBuilder.ACTIVE_BEAT_MARKERS = timelineCtrl.getBeatMarkers();
                    }
                    @Override public void onRemoveBeatMarker() {
                        long ph = timelineCtrl.getPlayheadMs();
                        timelineCtrl.removeBeatNearPlayhead();
                        com.acf.standalone.media.ProNleEffectState.removeBeatNear(ph, 450L);
                        ProNleWorkspaceBuilder.ACTIVE_BEAT_MARKERS = timelineCtrl.getBeatMarkers();
                    }
                    @Override public void onAutoGenerateBeats(int intensityPercent) {
                        File audioSrc = selectedExternalAudio != null ? selectedExternalAudio : activePreviewVideo;
                        int cnt = timelineCtrl.autoGenerateBeatsFromAudio(audioSrc, intensityPercent);
                        List<Long> latestBeats = timelineCtrl.getBeatMarkers();
                        ProNleWorkspaceBuilder.ACTIVE_BEAT_MARKERS = latestBeats;
                        com.acf.standalone.media.ProNleEffectState.setBeats(latestBeats);
                        Toast.makeText(MainActivity.this, "⚡ Auto-generated " + cnt + " beats", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onRemoveTimelineEffect() {
                        ProNleEffectState.clearEffect();
                        ProNleWorkspaceBuilder.ACTIVE_LIVE_EFFECT = "None";
                        ProNleWorkspaceBuilder.IS_EFFECT_SELECTED = false;
                        renderVideoEditorScreen();
                    }
                    @Override public void onClearBeatMarkers() {
                        timelineCtrl.clearBeatMarkers();
                        com.acf.standalone.media.ProNleEffectState.clearBeats();
                        ProNleWorkspaceBuilder.ACTIVE_BEAT_MARKERS = timelineCtrl.getBeatMarkers();
                        Toast.makeText(MainActivity.this, "Cleared all beat markers", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onFreezeFrameRequested() {
                        com.acf.standalone.media.ProTimelinePowerActions.freezeFrameAtPlayhead(
                                MainActivity.this, timelineCtrl, session.getUserDirectory("imports"),
                                () -> renderVideoEditorScreen());
                    }
                    @Override public void onReverseClipRequested() {
                        com.acf.standalone.media.ProTimelinePowerActions.reverseSelectedClip(
                                MainActivity.this, timelineCtrl, session.getUserDirectory("imports"),
                                () -> renderVideoEditorScreen());
                    }
                    @Override public void onToggleSafeZone() {
                        com.acf.standalone.media.ProTimelinePowerActions.safeZoneEnabled = !com.acf.standalone.media.ProTimelinePowerActions.safeZoneEnabled;
                        Toast.makeText(MainActivity.this, com.acf.standalone.media.ProTimelinePowerActions.safeZoneEnabled ? "9:16 Safe Zone ON" : "Safe Zone OFF", Toast.LENGTH_SHORT).show();
                        renderVideoEditorScreen();
                    }
                    @Override public void onOpenTrackControls() {
                        View sh = shell.findViewWithTag("nexora_editor_sheet");
                        if (sh instanceof LinearLayout) {
                            com.acf.standalone.media.ProDraftsAndTrackSheet.openTrackControlsSheet(
                                    MainActivity.this, (LinearLayout) sh, timelineCtrl,
                                    () -> applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot, 1f));
                        }
                    }
                    @Override public void onTransformAction(String action) {
                        if ("rotate_90".equals(action)) liveCanvasRot = (liveCanvasRot + 90f) % 360f;
                        else if ("flip_h".equals(action)) liveFlipX = -liveFlipX;
                        else if ("flip_v".equals(action)) liveFlipY = -liveFlipY;
                        else if ("reset".equals(action)) {
                            liveCanvasZoom = 1f; liveCanvasPanX = 0f; liveCanvasPanY = 0f; liveCanvasRot = 0f;
                            liveFlipX = 1f; liveFlipY = 1f;
                        }
                        int idx = timelineCtrl.getSelectedIndex() >= 0 ? timelineCtrl.getSelectedIndex() : curClipIdx;
                        if (idx >= 0 && idx < timelineCtrl.getClips().size()) {
                            timelineCtrl.setClipBaseFraming(idx, liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot);
                        }
                        applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot, 1f);
                    }
                    @Override public void onApplyPhotoText(String text) {
                        if (photoEngine != null && photoEngine.hasImage()) {
                            photoEngine.pushUndoSnapshot();
                            photoEngine.getState().watermarkText = text;
                            Bitmap updated = photoEngine.renderPreview();
                            if (photoImageView != null && updated != null) photoImageView.setImageBitmap(updated);
                            Toast.makeText(MainActivity.this, "Text applied to photo", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        ));

        setContentView(shell);
    }


    private void nexoraSyncPlayUi(long posMs, long durMs) {
        boolean playing = false;
        try {
            playing = (exoPlayer != null && exoPlayer.isPlaying()) || (videoPreviewPlayer != null && isPlayerPrepared && videoPreviewPlayer.isPlaying());
        } catch (Exception ignored) {}
        if (activePlayBtnRef != null) {
            activePlayBtnRef.setText(playing ? "⏸" : "▶");
        }
        long safeDur = Math.max(0L, durMs > 0L ? durMs : (timelineCtrl != null ? timelineCtrl.getTotalDurationMs() : 0L));
        long safePos = Math.max(0L, Math.min(safeDur, posMs));
        String fmt = String.format(Locale.US, "%02d:%02d / %02d:%02d",
                (safePos / 1000L) / 60L, (safePos / 1000L) % 60L,
                (safeDur / 1000L) / 60L, (safeDur / 1000L) % 60L);
        View rootView = getWindow() != null ? getWindow().getDecorView() : null;
        if (rootView != null) {
            View ltc = rootView.findViewWithTag("capcut_left_timecode");
            if (ltc instanceof TextView) {
                ((TextView) ltc).setText(fmt);
            }
        }
    }

    private void releaseVideoPreview() {
        isPlayerPrepared = false;
        if (exoPlayer != null) {
            try { exoPlayer.release(); } catch (Exception ignored) {}
            exoPlayer = null;
        }
        if (activePlayBtnRef != null) {
            activePlayBtnRef.setText("▶");
        }
        if (videoPreviewPlayer != null) {
            try {
                if (videoPreviewPlayer.isPlaying()) videoPreviewPlayer.stop();
                videoPreviewPlayer.release();
            } catch (Exception ignored) {}
            videoPreviewPlayer = null;
        }
        nexoraSyncPlayUi(timelineCtrl != null ? timelineCtrl.getPlayheadMs() : 0L, timelineCtrl != null ? timelineCtrl.getTotalDurationMs() : 0L);
    }

    private void startTexturePlayback(File file) {
        if (videoSurface == null || file == null || !file.exists()) return;
        try {
            releaseVideoPreview();
            List<VideoTimelineController.TimelineClip> tClipsExo = timelineCtrl != null ? timelineCtrl.getClips() : null;
            if (tClipsExo != null && !tClipsExo.isEmpty()) {
                exoPlayer = new com.acf.standalone.media.ExoPreviewPlayer(this);
                exoPlayer.setListeners(
                    () -> runOnUiThread(() -> {
                        if (activePlayBtnRef != null) activePlayBtnRef.setText("▶");
                        timelineCtrl.seekPlayheadMs(0L);
                        ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS = 0L;
                    }),
                    () -> runOnUiThread(() -> {
                        if (activePlayBtnRef != null) activePlayBtnRef.setText(exoPlayer != null && exoPlayer.isPlaying() ? "⏸" : "▶");
                    })
                );
                exoPlayer.attachSurface(videoSurface);
                exoPlayer.loadTimelineClips(tClipsExo, timelineCtrl.getPlayheadMs(), autoPlayOnSurfaceReady);
                isPlayerPrepared = true;
                autoPlayOnSurfaceReady = true;
                return;
            }
            videoPreviewPlayer = new MediaPlayer();
            videoPreviewPlayer.setSurface(videoSurface);
            videoPreviewPlayer.setDataSource(file.getAbsolutePath());
            videoPreviewPlayer.setLooping(false);
            videoPreviewPlayer.setOnPreparedListener(mp -> {
                isPlayerPrepared = true;
                int vw = mp.getVideoWidth();
                int vh = mp.getVideoHeight();
                if (vw > 0 && vh > 0 && videoTextureView != null && videoTextureView.getWidth() > 0 && videoTextureView.getHeight() > 0) {
                    float videoAspect = (float) vw / vh;
                    float viewAspect = (float) videoTextureView.getWidth() / videoTextureView.getHeight();
                    float sx = 1f, sy = 1f;
                    if (videoAspect > viewAspect) sy = viewAspect / videoAspect;
                    else sx = videoAspect / viewAspect;
                    baseVideoScaleX = sx;
                    baseVideoScaleY = sy;
                    applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot, 1f);
                }
                mp.setOnCompletionListener(doneMp -> {
                    if (activePlayBtnRef != null) activePlayBtnRef.setText("▶");
                    timelineCtrl.seekPlayheadMs(0L);
                    ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS = 0L;
                });
                List<VideoTimelineController.TimelineClip> curList = timelineCtrl.getClips();
                int sIdx = timelineCtrl.getSelectedIndex();
                if (!curList.isEmpty() && sIdx >= 0 && sIdx < curList.size() && curList.get(sIdx).volume == 0f) {
                    mp.setVolume(0f, 0f);
                }
                if (Build.VERSION.SDK_INT >= 23) {
                    float sp = (float) RealEditorStateBinder.SHARED_VIDEO_CFG.speedFactor;
                    if (sp > 0.1f && Math.abs(sp - 1.0f) > 0.01f) {
                        try { mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(sp)); } catch (Exception ignored) {}
                    }
                }
                if (!curList.isEmpty() && sIdx >= 0 && sIdx < curList.size() && curList.get(sIdx).trimStartMs > 0L) {
                    try { mp.seekTo((int) curList.get(sIdx).trimStartMs); } catch (Exception ignored) {}
                }
                if (autoPlayOnSurfaceReady) {
                    mp.start();
                    if (activePlayBtnRef != null) activePlayBtnRef.setText("⏸");
                } else {
                    autoPlayOnSurfaceReady = true;
                    if (activePlayBtnRef != null) activePlayBtnRef.setText("▶");
                }
            });
            videoPreviewPlayer.prepareAsync();
        } catch (Exception e) {
            SafeLog.error("MainActivity", "TextureView playback failed", e);
        }
    }

    // ================= SCREEN 11: FULL-SCREEN DARK PHOTO STUDIO PRO =================
    private void renderPhotoEditorScreen() {
        if (activeTcTicker != null) mainUiHandler.removeCallbacks(activeTcTicker);
        releaseVideoPreview();
        interactiveViews.clear();
        getWindow().setStatusBarColor(0xff0B0D12);
        getWindow().setNavigationBarColor(0xff0B0D12);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(0xff0B0D12);

        // 1. Minimalist Edits Top Header: [✕]   [+ Import]   [Before/After]   [Export >]
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(10));

        TextView closeX = new TextView(this);
        closeX.setText("✕");
        closeX.setTextColor(Color.WHITE);
        closeX.setTextSize(18);
        closeX.setPadding(ui.dp(8), ui.dp(4), ui.dp(14), ui.dp(4));
        closeX.setOnClickListener(v -> { screen = 1; renderScreen(); });
        header.addView(closeX);

        TextView importBtn = new TextView(this);
        importBtn.setText("+ Import Photo");
        importBtn.setTextColor(Color.WHITE);
        importBtn.setTextSize(14);
        importBtn.setTypeface(Typeface.DEFAULT_BOLD);
        importBtn.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        importBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setType("image/*");
            startActivityForResult(i, REQ_PICK_PHOTO);
        });
        header.addView(importBtn);

        TextView baBtn = new TextView(this);
        baBtn.setText(showingOriginalBefore ? "Original" : "Compare");
        baBtn.setTextColor(Color.parseColor("#9CA3AF"));
        baBtn.setTextSize(12);
        baBtn.setPadding(ui.dp(10), ui.dp(6), ui.dp(12), ui.dp(6));
        baBtn.setOnClickListener(v -> {
            if (!photoEngine.hasImage()) return;
            showingOriginalBefore = !showingOriginalBefore;
            photoImageView.setImageBitmap(showingOriginalBefore ? photoEngine.getOriginalBitmap() : photoEngine.getPreviewBitmap());
            baBtn.setText(showingOriginalBefore ? "Original" : "Compare");
        });
        header.addView(baBtn);

        TextView exportPill = new TextView(this);
        exportPill.setText("Export >");
        exportPill.setTextColor(Color.BLACK);
        exportPill.setTextSize(13);
        exportPill.setTypeface(Typeface.DEFAULT_BOLD);
        exportPill.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8));
        GradientDrawable epBg = new GradientDrawable();
        epBg.setColor(Color.WHITE);
        epBg.setCornerRadius(ui.dp(18));
        exportPill.setBackground(epBg);
        exportPill.setOnClickListener(v -> {
            if (!photoEngine.hasImage()) {
                Toast.makeText(this, "Import a photo first!", Toast.LENGTH_SHORT).show();
                return;
            }
            new AlertDialog.Builder(this)
                .setTitle("Export Full-Res Photo")
                .setItems(new String[]{"PNG (Lossless 4K)", "JPG (High Quality 96%)", "WebP (Compact Fast)"}, (d, w) -> runTask(() -> {
                    File out = photoEngine.exportPhoto(w, 96);
                    String warn = photoEngine.getLastExportWarning();
                    if (out == null || !out.exists()) {
                        AppExecutors.main(() -> Toast.makeText(MainActivity.this,
                                warn != null && !warn.isEmpty() ? warn : "Photo export failed", Toast.LENGTH_LONG).show());
                        return;
                    }
                    String mime = w == 1 ? "image/jpeg" : (w == 2 ? "image/webp" : "image/png");
                    mediaLib.exportToPublicDownloads(out, out.getName(), mime);
                    String msg = (warn != null && !warn.isEmpty())
                            ? "⚠ " + warn + " (Saved: Download/" + out.getName() + ")"
                            : "✓ Saved: Download/" + out.getName();
                    AppExecutors.main(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show());
                })).show();
        });
        header.addView(exportPill);
        shell.addView(header);

        // 2. Explicit 54% Screen Height Live Photo Preview Canvas
        int pScreenH = getResources().getDisplayMetrics().heightPixels;
        int pMonitorH = Math.max(ui.dp(280), (int)(pScreenH * 0.54f));
        photoImageView = new ImageView(this);
        photoImageView.setBackgroundColor(0xff05070B);
        photoImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        shell.addView(photoImageView, new LinearLayout.LayoutParams(-1, pMonitorH));

        if (photoEngine.hasImage()) {
            photoImageView.setImageBitmap(showingOriginalBefore ? photoEngine.getOriginalBitmap() : photoEngine.getPreviewBitmap());
        }

        // 3. Undo / Redo + Pro Studio+ Strip
        LinearLayout histBar = new LinearLayout(this);
        histBar.setOrientation(LinearLayout.HORIZONTAL);
        histBar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        histBar.setPadding(ui.dp(18), ui.dp(8), ui.dp(18), ui.dp(4));

        TextView proPhotoBtn = new TextView(this);
        proPhotoBtn.setText("✦ Pro Studio+");
        proPhotoBtn.setTextColor(Color.parseColor("#38BDF8"));
        proPhotoBtn.setTextSize(12);
        proPhotoBtn.setTypeface(Typeface.DEFAULT_BOLD);
        proPhotoBtn.setPadding(ui.dp(8), ui.dp(4), ui.dp(14), ui.dp(4));
        proPhotoBtn.setOnClickListener(v -> {
            View sh = shell.findViewWithTag("nexora_editor_sheet");
            if (sh instanceof LinearLayout) {
                com.acf.standalone.media.ProPhotoStudioPlus.openPhotoProSheet(
                        MainActivity.this, (LinearLayout) sh, photoEngine, photoImageView,
                        session.getUserDirectory("photos"), mediaLib);
            }
        });
        histBar.addView(proPhotoBtn);

        ProNleVisualKit.VectorIconView undoIc = new ProNleVisualKit.VectorIconView(this, "undo", Color.WHITE);
        undoIc.setOnClickListener(v -> { if (photoEngine.hasImage()) photoImageView.setImageBitmap(photoEngine.undo()); });
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26));
        uLp.rightMargin = ui.dp(16);
        histBar.addView(undoIc, uLp);

        ProNleVisualKit.VectorIconView redoIc = new ProNleVisualKit.VectorIconView(this, "redo", Color.WHITE);
        redoIc.setOnClickListener(v -> { if (photoEngine.hasImage()) photoImageView.setImageBitmap(photoEngine.redo()); });
        histBar.addView(redoIc, new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26)));
        shell.addView(histBar);

        // 4. Crisp Vector Icon Bottom Toolbar + Persistent Dark Bottom Sheet
        String activeUidP = globalPrefs.getString("user_id", globalPrefs.getString("uid", ""));
        shell.addView(ProNleWorkspaceBuilder.buildEditsPhotoBottomToolbar(
                this, photoEngine, photoImageView, globalPrefs, keyVault, activeUidP,
                new ProNleWorkspaceBuilder.StudioDockCallback() {
                    @Override public void onPhotoUpdated() {
                        showingOriginalBefore = false;
                        baBtn.setText("Compare");
                    }
                    @Override public void onVideoUpdated() {}
                    @Override public void onLiveVideoSpeedChanged(float speed) {}
                    @Override public void onRenderVideoNow() {}
                    @Override public void onAttachAudio() {}
                    @Override public void onAttachSpecificAudio(File audioFile) {}
                    @Override public void onExtractAudio() {}
                    @Override public void onGrabFrame() {}
                    @Override public void onAutoSplitSeconds(int seconds) {}
                    @Override public void onSplitAtPlayhead() {}
                    @Override public void onMoveClipLeft() {}
                    @Override public void onMoveClipRight() {}
                    @Override public void onAddKeyframe() {}
                    @Override public void onAddAnotherClip() {}
                    @Override public void onDuplicateSelectedClip() {}
                    @Override public void onDeleteSelectedClip() {}
                    @Override public void onToggleMuteAll() {}
                    @Override public void onApplyTransition(String transitionName) {}
                    @Override public void onAddSubtitleText(String text) {}
                    @Override public void onOpenAiByok(String toolTitle) { screen = 13; renderScreen(); }
                    @Override public void onNavigateToApiVault() { screen = 4; renderScreen(); }
                    @Override public void onOpenVoiceStudio() { screen = 12; renderScreen(); }
                    @Override public void onApplyPhotoText(String text) {
                        if (photoEngine != null && photoEngine.hasImage()) {
                            photoEngine.pushUndoSnapshot();
                            photoEngine.getState().watermarkText = text;
                            Bitmap updated = photoEngine.renderPreview();
                            if (photoImageView != null && updated != null) photoImageView.setImageBitmap(updated);
                            Toast.makeText(MainActivity.this, "Text applied to photo", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        ));

        setContentView(shell);
    }

    // ================= TAB 2: SUSHANT AI (POWERED BY GEMINI) =================
    private void renderAiChatScreen() {
        buildShell(true, true, "SUSHANT AI • Gemini");
        AiChatEngine.ChatThread active = chatEngine.getActiveThread();

        LinearLayout cfgCard = ui.card(root, "SUSHANT AI • POWERED BY GEMINI", active.title + " (" + active.folder + ")");
        ui.button(cfgCard, "+ New  |  History  |  Rename  |  Export .MD", false, interactiveViews, () -> {
            List<AiChatEngine.ChatThread> all = chatEngine.getAllThreads("");
            String[] opts = new String[all.size() + 4];
            opts[0] = "+ Create New Chat";
            opts[1] = "✎ Rename Current Chat";
            opts[2] = "📄 Export Current Chat to Markdown (.md)";
            opts[3] = "🧹 Clear Response Cache";
            for (int i = 0; i < all.size(); i++) {
                opts[i + 4] = (all.get(i).pinned ? "📌 " : "💬 ") + all.get(i).title;
            }
            new AlertDialog.Builder(this)
                    .setTitle("SUSHANT AI Conversations")
                    .setItems(opts, (d, w) -> {
                        if (w == 0) {
                            chatEngine.createNewThread("New Chat");
                            renderAiChatScreen();
                        } else if (w == 1) {
                            EditText renIn = new EditText(this);
                            renIn.setText(active.title);
                            renIn.setSingleLine(true);
                            new AlertDialog.Builder(this)
                                    .setTitle("Rename Conversation")
                                    .setView(renIn)
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Save", (d2, w2) -> {
                                        if (chatEngine.renameThread(active.id, renIn.getText().toString())) {
                                            renderAiChatScreen();
                                            setStatus("Conversation renamed");
                                        }
                                    }).show();
                        } else if (w == 2) {
                            runTask(() -> {
                                File md = chatEngine.exportActiveThreadToMarkdown();
                                mediaLib.exportToPublicDownloads(md, md.getName(), "text/markdown");
                                setStatus("Exported Download/" + md.getName());
                            });
                        } else if (w == 3) {
                            chatEngine.clearCacheForCurrentUser();
                            setStatus("Response cache cleared");
                        } else {
                            chatEngine.selectThread(all.get(w - 4).id);
                            renderAiChatScreen();
                        }
                    }).show();
        });

        Spinner provSpin = ui.spinner(cfgCard, AiChatEngine.PROVIDERS);
        provSpin.setSelection(AiChatEngine.safeProviderIndex(active.providerIndex));
        Spinner personaSpin = ui.spinner(cfgCard, AiChatEngine.PERSONAS);
        for (int pi = 0; pi < AiChatEngine.PERSONAS.length; pi++) {
            if (AiChatEngine.PERSONAS[pi].equals(active.persona)) { personaSpin.setSelection(pi); break; }
        }
        EditText modelIn = ui.input(cfgCard, "Model ID (e.g. gemini-3.5-flash-lite)", false, interactiveViews);
        modelIn.setText(active.modelId);

        if (active.messages.size() <= 1) {
            LinearLayout emptyCard = ui.card(root, "QUICK PROMPTS", "Start a Hindi or English chat with SUSHANT AI");
            ui.text(emptyCard, "• \"Mujhe 30s AI editing reel ka viral hook aur script likho\"\n• \"Debug this Android RecyclerView crash step by step\"\n• \"Summarize my YouTube video title, description & tags\"", 12, false);
        }

        SimpleDateFormat tsFmt = new SimpleDateFormat("hh:mm a", Locale.US);
        int codeBg = ui.darkTheme ? 0xFF0F172A : 0xFFE2E8F0;
        String lastUserPrompt = "";
        for (AiChatEngine.ChatMessage m : active.messages) {
            boolean isUser = "user".equals(m.role);
            if (isUser) lastUserPrompt = m.content;
            final String retryPrompt = lastUserPrompt;

            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.HORIZONTAL);
            wrap.setGravity(isUser ? Gravity.END : Gravity.START);
            LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(-1, -2);
            wLp.bottomMargin = ui.dp(12);
            root.addView(wrap, wLp);

            LinearLayout bubbleBox = new LinearLayout(this);
            bubbleBox.setOrientation(LinearLayout.VERTICAL);
            bubbleBox.setPadding(ui.dp(15), ui.dp(12), ui.dp(15), ui.dp(12));
            bubbleBox.setBackground(isUser ? ui.pillGrad(20) : ui.cardBg(20));
            bubbleBox.setElevation(ui.dp(2));

            TextView senderTag = new TextView(this);
            String badge = isUser ? "You" : (m.failed ? "⚠ SUSHANT AI (Error)" : "✦ SUSHANT AI • " + AiChatEngine.PROVIDERS[AiChatEngine.safeProviderIndex(active.providerIndex)]);
            senderTag.setText(badge + "  •  " + tsFmt.format(new Date(m.timestampMs)));
            senderTag.setTextColor(isUser ? 0xffE0F2FE : (m.failed ? 0xffF87171 : 0xff38BDF8));
            senderTag.setTextSize(10);
            senderTag.setTypeface(Typeface.DEFAULT_BOLD);
            bubbleBox.addView(senderTag);

            TextView bodyTv = new TextView(this);
            bodyTv.setText(isUser ? m.content : com.acf.standalone.ai.MarkdownFormatter.format(m.content, 0xff38BDF8, codeBg));
            bodyTv.setTextColor(isUser ? Color.WHITE : ui.cMain());
            bodyTv.setTextSize(14);
            bodyTv.setLineSpacing(ui.dp(2), 1.15f);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-2, -2);
            bLp.topMargin = ui.dp(5);
            bubbleBox.addView(bodyTv, bLp);

            if (!isUser) {
                TextView actionRow = new TextView(this);
                actionRow.setText(m.failed && !retryPrompt.isEmpty() ? "📋 Copy   •   ↻ Retry" : "📋 Copy");
                actionRow.setTextColor(0xff94A3B8);
                actionRow.setTextSize(10);
                LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(-2, -2);
                aLp.topMargin = ui.dp(6);
                actionRow.setOnClickListener(v -> {
                    if (m.failed && !retryPrompt.isEmpty()) {
                        new AlertDialog.Builder(this)
                                .setItems(new String[]{"📋 Copy message", "↻ Retry last prompt"}, (dx, wx) -> {
                                    if (wx == 0) {
                                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                                        if (cm != null) {
                                            cm.setPrimaryClip(ClipData.newPlainText("SUSHANT_AI_MSG", m.content));
                                            setStatus("Copied to clipboard");
                                        }
                                    } else {
                                        quickPromptPrefill = retryPrompt;
                                        renderAiChatScreen();
                                    }
                                }).show();
                    } else {
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("SUSHANT_AI_MSG", m.content));
                            setStatus("Copied to clipboard");
                        }
                    }
                });
                bubbleBox.addView(actionRow, aLp);
            }

            bubbleBox.setOnLongClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("SUSHANT_AI_MSG", m.content));
                    setStatus("Copied to clipboard");
                }
                return true;
            });

            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(-2, -2);
            wrap.addView(bubbleBox, boxLp);
        }

        LinearLayout compCard = ui.card(root, null, null);
        EditText promptIn = ui.input(compCard, "Message SUSHANT AI (Hindi or English)...", false, interactiveViews);
        promptIn.setMinLines(2);
        if (!quickPromptPrefill.isEmpty()) {
            promptIn.setText(quickPromptPrefill);
            promptIn.setSelection(quickPromptPrefill.length());
            quickPromptPrefill = "";
        }

        TextView streamPreview = ui.text(compCard, "", 13, false);
        streamPreview.setVisibility(View.GONE);

        ui.button(compCard, "Send to SUSHANT AI", true, interactiveViews, () -> {
            String txt = promptIn.getText().toString();
            if (txt.trim().isEmpty()) return;
            active.persona = AiChatEngine.PERSONAS[personaSpin.getSelectedItemPosition()];
            int pIdx = provSpin.getSelectedItemPosition();
            String mod = modelIn.getText().toString();
            promptIn.setText("");
            streamPreview.setVisibility(View.VISIBLE);
            streamPreview.setText("SUSHANT AI is thinking...");

            AppExecutors.io(() -> chatEngine.sendPrompt(txt, pIdx, mod, new AiChatEngine.StreamListener() {
                @Override
                public void onChunk(String accumulatedText) {
                    AppExecutors.main(() -> streamPreview.setText(com.acf.standalone.ai.MarkdownFormatter.format(accumulatedText, 0xff38BDF8, codeBg)));
                }

                @Override
                public void onComplete(String finalText, boolean fromCache) {
                    AppExecutors.main(() -> {
                        setStatus(fromCache ? "Loaded from encrypted SHA-256 cache" : "Response complete");
                        renderAiChatScreen();
                    });
                }

                @Override
                public void onError(String errorMessage) {
                    AppExecutors.main(() -> {
                        setStatus(errorMessage);
                        renderAiChatScreen();
                    });
                }
            }));
        });

        ui.button(compCard, "✨ Enhance Prompt  |  🗑 Delete Thread", false, interactiveViews, () -> {
            new AlertDialog.Builder(this)
                .setTitle("SUSHANT AI Utilities")
                .setItems(new String[]{"✨ Enhance Prompt in Input Box", "🗑 Delete Current Conversation"}, (d, w) -> {
                    if (w == 0) {
                        String cur = promptIn.getText().toString().trim();
                        if (!cur.isEmpty()) {
                            promptIn.setText("Act as an expert creator & engineer. Give a detailed, structured, step-by-step response for: " + cur);
                        }
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle("Delete Conversation?")
                                .setMessage("Delete \"" + active.title + "\" permanently?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Delete", (d2, w2) -> {
                                    chatEngine.deleteThread(chatEngine.getActiveThread().id);
                                    renderAiChatScreen();
                                    setStatus("Conversation deleted");
                                }).show();
                    }
                }).show();
        });

        ui.button(compCard, "■ Stop Generation", false, interactiveViews, () -> {
            chatEngine.cancelActiveRequest();
            streamPreview.setVisibility(View.GONE);
            setStatus("Generation stopped");
        });
    }

    // ================= SCREEN 12: VOICE STUDIO =================
    private void renderVoiceStudioScreen() {
        buildShell(true, true, voiceEngine.isReady() ? "Neural TTS Ready" : "Starting TTS...");
        LinearLayout card = ui.card(root, "ADVANCED VOICE STUDIO", "Hindi/English TTS, Chunking & WAV Export");

        Spinner langSpin = ui.spinner(card, new String[]{"Hindi (India) • hi-IN", "English (India) • en-IN", "English (US) • en-US"});
        ui.text(card, "Pitch & Speech Rate", 12, true);
        SeekBar pitchBar = new SeekBar(this);
        pitchBar.setMax(150);
        pitchBar.setProgress(100);
        card.addView(pitchBar);

        SeekBar rateBar = new SeekBar(this);
        rateBar.setMax(150);
        rateBar.setProgress(100);
        card.addView(rateBar);

        EditText scriptIn = ui.input(card, "Enter Hindi, Hinglish, or English script...", false, interactiveViews);
        scriptIn.setMinLines(4);
        TextView voiceStatus = ui.text(card, "Ready", 12, true);

        ui.button(card, "▶ Speak Script (Auto-Chunked)", true, interactiveViews, () -> {
            voiceEngine.setLanguageIndex(langSpin.getSelectedItemPosition());
            voiceEngine.setPitchAndRate(Math.max(0.5f, pitchBar.getProgress() / 100f), Math.max(0.5f, rateBar.getProgress() / 100f));
            voiceEngine.speakChunked(scriptIn.getText().toString(), new VoiceStudioEngine.VoiceCallback() {
                @Override public void onStatus(String status) { voiceStatus.setText(status); }
                @Override public void onWavReady(File wavFile) {}
                @Override public void onError(String error) { voiceStatus.setText("Error: " + error); }
            });
        });

        ui.button(card, "💾 Export WAV & Attach to Video Editor", false, interactiveViews, () -> {
            voiceEngine.setLanguageIndex(langSpin.getSelectedItemPosition());
            voiceEngine.setPitchAndRate(Math.max(0.5f, pitchBar.getProgress() / 100f), Math.max(0.5f, rateBar.getProgress() / 100f));
            voiceEngine.synthesizeToValidatedWav(scriptIn.getText().toString(), new VoiceStudioEngine.VoiceCallback() {
                @Override public void onStatus(String status) { voiceStatus.setText(status); }
                @Override public void onWavReady(File wavFile) {
                    selectedExternalAudio = wavFile;
                    try {
                        mediaLib.exportToPublicDownloads(wavFile, wavFile.getName(), "audio/wav");
                        voiceStatus.setText("Saved Download/" + wavFile.getName() + " & attached to Video Editor");
                        renderVoiceStudioScreen();
                    } catch (Exception e) {
                        voiceStatus.setText("Saved locally: " + wavFile.getName());
                    }
                }
                @Override public void onError(String error) { voiceStatus.setText("Error: " + error); }
            });
        });

        ui.button(card, "■ Stop Playback", false, interactiveViews, () -> {
            voiceEngine.stopAll();
            voiceStatus.setText("Stopped");
        });

        LinearLayout libCard = ui.card(root, "SAVED VOICE FILES", "Tap to Play & Attach");
        File[] files = voiceEngine.listUserVoiceFiles();
        for (File f : files) {
            ui.settingRow(libCard, "🎵", f.getName(), (f.length() / 1024) + " KB • Play & Attach", 0xff0EA5E9, () -> {
                selectedExternalAudio = f;
                voiceEngine.playLocalAudio(f, new VoiceStudioEngine.VoiceCallback() {
                    @Override public void onStatus(String s) { setStatus(s); }
                    @Override public void onWavReady(File w) {}
                    @Override public void onError(String e) { setStatus(e); }
                });
            });
        }
    }

    // ================= SCREEN 13: CLOUD GENERATION =================
    private void renderCloudGenScreen() {
        buildShell(true, true, "Cloud AI Studio (fal.ai)");
        LinearLayout card = ui.card(root, "CLOUD IMAGE & VIDEO GENERATION", "Queue-Safe Job Recovery");

        EditText keyIn = ui.input(card, "Save fal.ai API Key (AES-GCM encrypted)", true, interactiveViews);
        ui.button(card, "Save fal.ai Key", false, interactiveViews, () -> {
            String k = keyIn.getText().toString().trim();
            if (k.isEmpty()) return;
            runTask(() -> {
                keyVault.saveSecret(session.getUid(), "fal_api_key", k);
                AppExecutors.main(() -> keyIn.setText(""));
                setStatus("fal.ai key encrypted");
            });
        });

        Spinner typeSpin = ui.spinner(card, new String[]{"Text-to-Video (Wan 2.7)", "Text-to-Image (Flux Schnell)"});
        EditText promptIn = ui.input(card, "Describe your scene...", false, interactiveViews);
        promptIn.setMinLines(3);
        Spinner ratioSpin = ui.spinner(card, new String[]{"9:16", "16:9", "1:1"});
        Spinner resSpin = ui.spinner(card, new String[]{"720p", "1080p"});

        String savedJob = cloudGen.getSavedJobRaw();
        ui.text(card, savedJob.isEmpty() ? "No active cloud job" : "Active job tracked in local queue", 12, true);

        ui.button(card, "Submit Cloud Generation Job", true, interactiveViews, () -> {
            boolean isImg = typeSpin.getSelectedItemPosition() == 1;
            String p = promptIn.getText().toString();
            String ar = ratioSpin.getSelectedItem().toString();
            String rr = resSpin.getSelectedItem().toString();
            new AlertDialog.Builder(this)
                    .setTitle("Confirm Provider API Charges")
                    .setMessage("This will submit a paid generation request to your fal.ai account.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Submit", (d, w) -> runTask(() -> {
                        cloudGen.submitJob(isImg, p, ar, rr, 5);
                        AppExecutors.main(this::renderCloudGenScreen);
                        setStatus("Job submitted!");
                    })).show();
        });

        ui.button(card, "Check Job Status / Fetch Result", false, interactiveViews, () -> runTask(() -> {
            String st = cloudGen.pollJobStatus();
            AppExecutors.main(this::renderCloudGenScreen);
            setStatus("Status: " + st);
        }));

        String resUrl = cloudGen.getSavedResultUrl();
        if (!resUrl.isEmpty()) {
            ui.button(card, "⬇ Download Result via DownloadManager", true, interactiveViews, () -> {
                DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                if (dm != null) {
                    DownloadManager.Request r = new DownloadManager.Request(Uri.parse(resUrl));
                    r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "NEXORA_Cloud_" + System.currentTimeMillis() + "." + cloudGen.getDetectedExtension());
                    dm.enqueue(r);
                    setStatus("Download started in notification bar");
                }
            });
        }

        ui.text(card, "Note: Clearing local job record removes local tracking only (fal queue cancellation depends on provider state).", 11, false);
        ui.button(card, "🔄 Retry Last Cloud Job", false, interactiveViews, () -> runTask(() -> {
            cloudGen.retryLastJob();
            AppExecutors.main(this::renderCloudGenScreen);
            setStatus("Retried last cloud job!");
        }));

        ui.button(card, "Clear Local Job Record", false, interactiveViews, () -> {
            cloudGen.clearSavedJob();
            renderCloudGenScreen();
        });
    }

    // ================= SCREEN 14: CREATOR STUDIO TOOLKIT =================
    private void renderCreatorToolkitScreen() {
        buildShell(true, true, "Creator Studio Toolkit");

        LinearLayout infoBanner = ui.card(root, "LOCAL DRAFT MODE", "No auto-posting to YouTube/Instagram. All content packs, ideas & calendars are saved locally and copy-ready.");
        ui.button(infoBanner, "🎬 Open Video Editor (NEXORA Studio)", true, interactiveViews, this::launchNexoraV9Studio);

        LinearLayout card = ui.card(root, "SCRIPT, HOOKS, SEO & CHECKLIST GENERATOR", "Copy-Ready Publishing Material");
        EditText topicIn = ui.input(card, "Enter Topic (e.g. Video Editing Tips)", false, interactiveViews);
        Spinner platSpin = ui.spinner(card, new String[]{"YouTube Shorts & Reels", "YouTube Long Video", "Instagram Carousel"});
        Spinner toneSpin = ui.spinner(card, new String[]{"Educational", "High-Energy", "Storytelling"});
        Spinner langSpin = ui.spinner(card, new String[]{"Hindi / Hinglish", "English"});

        TextView outText = ui.text(card, "Generated hooks, script, SEO title, description, thumbnail text & checklist will appear here.", 12, false);

        ui.button(card, "⚡ Generate & Copy Content Pack", true, interactiveViews, () -> {
            String pack = CreatorToolkit.generateCreatorPack(
                    topicIn.getText().toString(),
                    platSpin.getSelectedItem().toString(),
                    toneSpin.getSelectedItem().toString(),
                    langSpin.getSelectedItem().toString()
            );
            outText.setText(pack);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("NEXORA_PACK", pack));
            setStatus("Content pack generated & copied");
        });

        // Ideas & Notes Bank
        LinearLayout ideaCard = ui.card(root, "CONTENT IDEAS & NOTES", "Local idea bank for upcoming videos");
        EditText ideaTitleIn = ui.input(ideaCard, "Idea title...", false, interactiveViews);
        EditText ideaNoteIn = ui.input(ideaCard, "Quick notes / hook line (optional)", false, interactiveViews);
        ui.button(ideaCard, "+ Save Idea", false, interactiveViews, () -> {
            try {
                CreatorToolkit.addIdea(session, ideaTitleIn.getText().toString(), ideaNoteIn.getText().toString());
                renderCreatorToolkitScreen();
                setStatus("Idea saved locally");
            } catch (Exception ex) {
                setStatus(ex.getMessage());
            }
        });
        for (CreatorToolkit.IdeaNote idea : CreatorToolkit.listIdeas(session)) {
            ui.settingRow(ideaCard, "💡", idea.title, (idea.notes.isEmpty() ? "Tap to delete" : idea.notes + " • Tap to delete"), 0xffF59E0B, () -> {
                CreatorToolkit.deleteIdea(session, idea.id);
                renderCreatorToolkitScreen();
            });
        }

        // Brand Kit Editor
        CreatorToolkit.BrandKit bk = CreatorToolkit.loadBrandKit(session);
        LinearLayout bkCard = ui.card(root, "BRAND KIT", "Saved locally for consistent creator identity");
        EditText bkName = ui.input(bkCard, "Brand name", false, interactiveViews);
        bkName.setText(bk.brandName);
        EditText bkWatermark = ui.input(bkCard, "Watermark handle (e.g. @nexora)", false, interactiveViews);
        bkWatermark.setText(bk.watermarkText);
        ui.button(bkCard, "Save Brand Kit", false, interactiveViews, () -> {
            bk.brandName = bkName.getText().toString().trim().isEmpty() ? "NEXORA Creator" : bkName.getText().toString().trim();
            bk.watermarkText = bkWatermark.getText().toString().trim();
            CreatorToolkit.saveBrandKit(session, bk);
            setStatus("Brand Kit saved locally");
        });

        // Content Calendar (Honest statuses only)
        LinearLayout calCard = ui.card(root, "CONTENT CALENDAR (LOCAL REMINDERS)", "Tap status row to cycle: Draft → Ready → Reminder Set");
        EditText dateIn = ui.input(calCard, "Planned Date/Time (e.g. Tomorrow 7 PM)", false, interactiveViews);
        ui.button(calCard, "📅 Add Draft to Calendar", false, interactiveViews, () -> {
            try {
                CreatorToolkit.schedulePost(session, dateIn.getText().toString(), platSpin.getSelectedItem().toString(), topicIn.getText().toString());
                dateIn.setText("");
                renderCreatorToolkitScreen();
                setStatus("Added as Draft");
            } catch (Exception ex) {
                setStatus(ex.getMessage());
            }
        });
        for (CreatorToolkit.ScheduledPost sp : CreatorToolkit.listScheduledPosts(session)) {
            int badgeCol = CreatorToolkit.STATUS_READY.equals(sp.status) ? 0xff10B981 : (CreatorToolkit.STATUS_REMINDER.equals(sp.status) ? 0xff38BDF8 : 0xffF59E0B);
            ui.settingRow(calCard, "📅", sp.topic + " [" + sp.status + "]", sp.platform + " • " + sp.dateLabel + " (Tap to Manage)", badgeCol, () -> {
                new AlertDialog.Builder(this)
                        .setTitle(sp.topic)
                        .setItems(new String[]{"↻ Cycle Status (" + CreatorToolkit.nextHonestStatus(sp.status) + ")", "🗑 Remove from Calendar"}, (dx, wx) -> {
                            if (wx == 0) CreatorToolkit.cyclePostStatus(session, sp.id);
                            else CreatorToolkit.deleteScheduledPost(session, sp.id);
                            renderCreatorToolkitScreen();
                        }).show();
            });
        }

        // Export Preset Templates
        LinearLayout tplCard = ui.card(root, "EXPORT FORMAT PRESETS", "Recommended social dimensions");
        for (CreatorToolkit.ExportTemplate tpl : CreatorToolkit.getPresetTemplates()) {
            ui.settingRow(tplCard, "📐", tpl.name, tpl.width + "×" + tpl.height + " • " + tpl.fps + "fps • " + tpl.aspectRatio, 0xff8B5CF6, this::launchNexoraV9Studio);
        }
    }

    // ================= SCREEN 15: SERVER-VERIFIED ADMIN DASHBOARD =================
    private void renderAdminDashboardScreen() {
        buildShell(true, true, "Admin Customer Management");
        LinearLayout filterCard = ui.card(root, "ADMIN CONTROLS", "Search, Filter & Paginate Customers");

        EditText searchIn = ui.input(filterCard, "Search by name, @username, or email", false, interactiveViews);
        searchIn.setText(adminSearchQuery);
        Spinner statusFilterSpin = ui.spinner(filterCard, new String[]{"all", "pending", "active", "suspended"});

        ui.button(filterCard, "🔍 Search & Refresh", true, interactiveViews, () -> {
            adminSearchQuery = searchIn.getText().toString().trim();
            adminStatusFilter = statusFilterSpin.getSelectedItem().toString();
            adminPageOffset = 0;
            renderAdminDashboardScreen();
        });

        ui.button(filterCard, "📜 View Recent Admin Audit Logs", false, interactiveViews, () -> runTask(() -> {
            JSONArray logs = adminRepo.fetchRecentAuditLogs();
            AppExecutors.main(() -> new AlertDialog.Builder(this)
                    .setTitle("Admin Audit Logs (" + logs.length() + ")")
                    .setMessage(logs.toString())
                    .setPositiveButton("Close", null)
                    .show());
        }));

        TextView countLabel = ui.text(root, "Loading customers from server...", 12, true);

        AppExecutors.io(() -> {
            try {
                AdminRepository.PagedCustomers page = adminRepo.fetchCustomers(adminSearchQuery, adminStatusFilter, ADMIN_PAGE_SIZE, adminPageOffset);
                AppExecutors.main(() -> {
                    if (screen != 15) return;
                    countLabel.setText("Showing " + page.items.size() + " of " + page.totalCount + " customers (Offset " + adminPageOffset + ")");

                    for (AdminRepository.CustomerRecord c : page.items) {
                        LinearLayout uCard = ui.card(root,
                                c.status.toUpperCase(Locale.US) + " • " + c.plan.toUpperCase(Locale.US) + " • Credits: " + c.credits,
                                c.displayName + (c.username.isEmpty() ? "" : (" (@" + c.username + ")")));
                        ui.text(uCard, "Email: " + c.email + "\nDevices: " + c.deviceCount + "/" + c.maxDevices + "\nID: " + c.id, 12, false);

                        if (c.id.equals(session.getUid())) {
                            ui.text(uCard, "✓ Active Admin Account", 12, true);
                            continue;
                        }

                        boolean isActive = "active".equalsIgnoreCase(c.status);
                        ui.button(uCard, "⚙️ Manage Plan, Credits & Access", !isActive, interactiveViews, () -> {
                            LinearLayout dlgBox = new LinearLayout(this);
                            dlgBox.setOrientation(LinearLayout.VERTICAL);
                            dlgBox.setPadding(ui.dp(18), ui.dp(10), ui.dp(18), ui.dp(6));
                            Spinner stSpin = ui.spinner(dlgBox, new String[]{"active", "pending", "suspended"});
                            stSpin.setSelection("suspended".equalsIgnoreCase(c.status) ? 2 : ("pending".equalsIgnoreCase(c.status) ? 1 : 0));
                            Spinner plSpin = ui.spinner(dlgBox, new String[]{"free", "pro", "lifetime"});
                            plSpin.setSelection("lifetime".equalsIgnoreCase(c.plan) ? 2 : ("pro".equalsIgnoreCase(c.plan) ? 1 : 0));
                            EditText credEt = ui.input(dlgBox, "Credits Balance", false, null);
                            credEt.setText(String.valueOf(c.credits > 0 ? c.credits : 500));
                            EditText devEt = ui.input(dlgBox, "Max Devices", false, null);
                            devEt.setText(String.valueOf(Math.max(1, c.maxDevices)));
                            EditText noteEt = ui.input(dlgBox, "Admin Note", false, null);
                            noteEt.setText(c.adminNote);
                            CheckBox cloudCb = new CheckBox(this);
                            cloudCb.setText("Allow Cloud GPU Generation");
                            cloudCb.setChecked(!"free".equalsIgnoreCase(c.plan));
                            dlgBox.addView(cloudCb);

                            new AlertDialog.Builder(this)
                                .setTitle("Manage @" + (c.username.isEmpty() ? c.displayName : c.username))
                                .setView(dlgBox)
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Save Changes", (d, w) -> {
                                    String nextSt = stSpin.getSelectedItem().toString();
                                    String nextPl = plSpin.getSelectedItem().toString();
                                    int nextCr = 0;
                                    int nextDv = 1;
                                    try { nextCr = Integer.parseInt(credEt.getText().toString().trim()); } catch (Exception ignored) {}
                                    try { nextDv = Math.max(1, Integer.parseInt(devEt.getText().toString().trim())); } catch (Exception ignored) {}
                                    String nextNote = noteEt.getText().toString().trim();
                                    boolean allowCloud = cloudCb.isChecked();
                                    final int finalCredits = nextCr;
                                    final int finalDevices = nextDv;
                                    runTask(() -> {
                                        adminRepo.updateCustomer(c.id, nextSt, nextPl, finalDevices, null, finalCredits, allowCloud, nextNote);
                                        AppExecutors.main(this::renderAdminDashboardScreen);
                                    });
                                }).show();
                        });

                        ui.button(uCard, "🗑 Remove Customer Permanently", false, interactiveViews, () -> {
                            EditText confirmEt = new EditText(this);
                            confirmEt.setHint("Type DELETE to confirm");
                            new AlertDialog.Builder(this)
                                    .setTitle("Permanent Deletion Confirmation")
                                    .setMessage("Type DELETE to permanently remove " + c.displayName + " (" + c.email + ").")
                                    .setView(confirmEt)
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Confirm Delete", (d, w) -> {
                                        if (!"DELETE".equals(confirmEt.getText().toString().trim())) {
                                            setStatus("Deletion cancelled: type DELETE to confirm.");
                                            return;
                                        }
                                        runTask(() -> {
                                            adminRepo.deleteCustomerPermanently(c.id);
                                            AppExecutors.main(this::renderAdminDashboardScreen);
                                        });
                                    }).show();
                        });
                    }

                    if (adminPageOffset > 0) {
                        ui.button(root, "← Previous Page", false, interactiveViews, () -> {
                            adminPageOffset = Math.max(0, adminPageOffset - ADMIN_PAGE_SIZE);
                            renderAdminDashboardScreen();
                        });
                    }
                    if (adminPageOffset + ADMIN_PAGE_SIZE < page.totalCount) {
                        ui.button(root, "Next Page →", false, interactiveViews, () -> {
                            adminPageOffset += ADMIN_PAGE_SIZE;
                            renderAdminDashboardScreen();
                        });
                    }
                });
            } catch (Exception e) {
                setStatus("Admin query failed: " + e.getMessage());
            }
        });
    }

    // ================= TAB 3: MEDIA LIBRARY =================
    private void renderMediaLibraryScreen() {
        buildShell(true, true, "Per-User Media Library");
        long usedMb = mediaLib.calculateUserStorageUsedBytes() / (1024L * 1024L);
        LinearLayout top = ui.card(root, "ISOLATED STORAGE DASHBOARD", "Used: " + usedMb + " MB • " + mediaLib.getFormattedFreeSpace());

        Spinner catSpin = ui.spinner(top, new String[]{"all", "video", "photo", "voice"});
        EditText qIn = ui.input(top, "Search files...", false, interactiveViews);
        qIn.setText(libSearch);

        ui.button(top, "Filter & Refresh Library", true, interactiveViews, () -> {
            libCategory = catSpin.getSelectedItem().toString();
            libSearch = qIn.getText().toString();
            renderMediaLibraryScreen();
        });

        ui.button(top, "🧹 Scan Duplicates & Clean Temp", false, interactiveViews, () -> runTask(() -> {
            int t = mediaLib.cleanUserTempImports();
            List<File> dups = mediaLib.findVerifiedDuplicateExports();
            AppExecutors.main(() -> {
                if (dups.isEmpty()) {
                    renderMediaLibraryScreen();
                    setStatus("Cleaned " + t + " temp files • 0 SHA-256 duplicates found");
                } else {
                    new AlertDialog.Builder(this)
                        .setTitle("Confirm Duplicate Deletion (" + dups.size() + " exact SHA-256 matches)")
                        .setMessage("Cleaned " + t + " temp files. Delete " + dups.size() + " verified identical duplicate exports?")
                        .setNegativeButton("Keep All", (d, w) -> renderMediaLibraryScreen())
                        .setPositiveButton("Delete Duplicates", (d, w) -> {
                            int del = 0;
                            for (File f : dups) { if (f.delete()) del++; }
                            renderMediaLibraryScreen();
                            setStatus("Deleted " + del + " verified duplicate files");
                        }).show();
                }
            });
        }));

        List<com.acf.standalone.v9.ui.NexoraDraftInfo> v9Drafts = com.acf.standalone.v9.ui.NexoraProjectDraftManager.INSTANCE.listDrafts(this);
        if (!v9Drafts.isEmpty()) {
            LinearLayout v9Card = ui.card(root, "V9 STUDIO DRAFTS (" + v9Drafts.size() + ")", "Unified view with NEXORA Studio Projects tab");
            ui.button(v9Card, "Open Studio Projects Tab (" + v9Drafts.size() + ") ›", true, interactiveViews, () -> launchNexoraV9StudioTab("PROJECTS"));
        }

        List<MediaLibraryManager.MediaItem> items = mediaLib.listUserMedia(libCategory, libSearch, libSort);
        ui.text(root, "Legacy Library Files (" + items.size() + ")", 13, true);
        for (MediaLibraryManager.MediaItem item : items) {
            ui.settingRow(root,
                    "video".equals(item.category) ? "🎬" : ("photo".equals(item.category) ? "🖼" : "🎵"),
                    item.file.getName(),
                    item.category.toUpperCase(Locale.US) + " • " + (item.sizeBytes / 1024) + " KB • Tap to Delete",
                    0xff6C47FF,
                    () -> new AlertDialog.Builder(this)
                            .setTitle("Delete File?")
                            .setMessage("Delete " + item.file.getName() + "?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Move to Trash", (d, w) -> {
                                if (mediaLib.moveToTrash(item.file)) {
                                    renderMediaLibraryScreen();
                                    setStatus("Moved to Trash Bin");
                                }
                            }).show());
        }

        List<File> trashItems = mediaLib.listTrashFiles();
        if (!trashItems.isEmpty()) {
            LinearLayout trashCard = ui.card(root, "TRASH BIN (" + trashItems.size() + ")", "Tap a file to Restore or Permanently Delete");
            for (File tf : trashItems) {
                ui.settingRow(trashCard, "🗑", tf.getName(), (tf.length() / 1024) + " KB • Tap to Restore", 0xffEF4444, () -> {
                    new AlertDialog.Builder(this)
                        .setTitle("Trash Item: " + tf.getName())
                        .setNegativeButton("Delete Forever", (d, w) -> { if (tf.delete()) renderMediaLibraryScreen(); })
                        .setPositiveButton("Restore File", (d, w) -> { if (mediaLib.restoreFromTrash(tf)) renderMediaLibraryScreen(); })
                        .show();
                });
            }
        }
    }

    // ================= SCREEN 16: BILLING & SUPPORT =================
    private void renderBillingScreen() {
        buildShell(true, true, "Billing, Credits & Support");
        LinearLayout card = ui.card(root, "SUBSCRIPTION & QUOTA", "Account Plan Details");
        ui.text(card, billing.getPlanSummaryText() + "\nPayment Gateway: Direct online checkout is not configured yet; submit a ticket below for verified plan/credit updates.", 12, false);

        EditText subjIn = ui.input(card, "Support / Plan Upgrade Subject", false, interactiveViews);
        EditText msgIn = ui.input(card, "Describe your request...", false, interactiveViews);
        msgIn.setMinLines(3);

        ui.button(card, "Submit Support / Upgrade Ticket", true, interactiveViews, () -> runTask(() -> {
            billing.submitSupportOrUpgradeTicket(subjIn.getText().toString(), msgIn.getText().toString());
            AppExecutors.main(() -> {
                subjIn.setText("");
                msgIn.setText("");
            });
            setStatus("Support ticket submitted to Admin!");
        }));

        ui.button(card, "🧾 View Verified Payment History", false, interactiveViews, () -> runTask(() -> {
            JSONArray pays = billing.fetchPaymentHistory();
            AppExecutors.main(() -> new AlertDialog.Builder(this)
                .setTitle("Payment Records (" + pays.length() + ")")
                .setMessage(pays.length() == 0 ? "No payment records found for this account." : pays.toString())
                .setPositiveButton("OK", null)
                .show());
        }));
    }

    // ================= TAB 4: PROFILE, VAULT, SECURITY & SELF-TESTS =================
    private void renderProfileScreen() {
        buildShell(true, true, "Profile, Security & Tests");

        LinearLayout pCard = ui.card(root, "ACCOUNT PROFILE", session.getFriendlyName() + " (@" + session.getUsername() + ")");
        ui.text(pCard, "Email: " + session.getEmail() + "\nUser ID: " + session.getUid() + "\n" + CREATOR_CREDIT, 12, false);

        EditText nameIn = ui.input(pCard, "Update Display Name", false, interactiveViews);
        nameIn.setText(session.getFriendlyName());
        EditText passIn = ui.input(pCard, "New Password (optional)", true, interactiveViews);

        ui.button(pCard, "Save Profile / Password", true, interactiveViews, () -> runTask(() -> {
            authRepo.updateProfileAndPassword(nameIn.getText().toString(), passIn.getText().toString());
            AppExecutors.main(() -> {
                passIn.setText("");
                renderProfileScreen();
            });
            setStatus("Profile updated");
        }));

        // Security & App Settings
        LinearLayout secCard = ui.card(root, "SECURITY & PREFERENCES", "Device Lock, Theme & Diagnostics");
        ui.settingRow(secCard, "🔒", "Security App Lock",
                appLock.isEnabled() ? "Enabled (Checks on every resume)" : "Disabled (Tap to enable)",
                0xff10B981, () -> {
                    String res = appLock.setEnabled(this, !appLock.isEnabled());
                    renderProfileScreen();
                    setStatus(res);
                });

        ui.settingRow(secCard, ui.darkTheme ? "☀" : "🌙", "Appearance Theme",
                ui.darkTheme ? "Obsidian Dark (Tap for Light)" : "Studio Light (Tap for Dark)",
                0xff0EA5E9, () -> {
                    ui.darkTheme = !ui.darkTheme;
                    globalPrefs.edit().putBoolean("dark_theme", ui.darkTheme).apply();
                    com.acf.standalone.v9.engine.NexoraV9AppSettings.INSTANCE.syncLegacyDarkTheme(this, ui.darkTheme);
                    renderProfileScreen();
                });

        ui.settingRow(secCard, "⬆", "App Updates & Studio Settings (Canonical)",
                "v" + getInstalledVersionName() + " (" + getInstalledVersionCode() + ") • Theme, Export, Cache & Updates",
                0xff22D3EE, () -> launchNexoraV9StudioTab("ME"));

        ui.settingRow(secCard, "🧪", "Run Automated Verification Tests",
                "Isolated sandbox tests (never modifies production KeyVault or user data)",
                0xff8B5CF6, () -> new AlertDialog.Builder(this)
                        .setTitle("Run Isolated Verification Suite?")
                        .setMessage("All KeyVault & storage tests run in an isolated test sandbox. Your production API keys and data will not be modified.")
                        .setPositiveButton("Run Tests", (d, w) -> {
                            String res = NexoraSelfTestRunner.runAllVerificationTests(this, keyVault, session, chatEngine, voiceEngine);
                            new AlertDialog.Builder(this)
                                    .setTitle("NEXORA Automated Test Results")
                                    .setMessage(res)
                                    .setPositiveButton("OK", null)
                                    .show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());

        // Personal Encrypted API Key Vault
        LinearLayout vaultCard = ui.card(root, "AES-256-GCM API KEY VAULT", "Personal Keys Isolated to Your UID");
        Spinner provSpin = ui.spinner(vaultCard, AiChatEngine.PROVIDERS);
        EditText keyIn = ui.input(vaultCard, "Paste Provider API Key", true, interactiveViews);

        ui.button(vaultCard, "Save Encrypted API Key", true, interactiveViews, () -> {
            int idx = provSpin.getSelectedItemPosition();
            String k = keyIn.getText().toString().trim();
            if (k.isEmpty()) return;
            runTask(() -> {
                keyVault.saveSecret(session.getUid(), "provider_" + idx, k);
                AppExecutors.main(() -> keyIn.setText(""));
                setStatus(AiChatEngine.PROVIDERS[idx] + " key saved in AndroidKeyStore");
            });
        });

        ui.button(vaultCard, "Remove Selected Key", false, interactiveViews, () -> {
            keyVault.removeSecret(session.getUid(), "provider_" + provSpin.getSelectedItemPosition());
            setStatus("Key removed");
        });

        ui.button(root, "🗑 Erase Local Account Data & Keys", false, interactiveViews, () -> {
            new AlertDialog.Builder(this)
                .setTitle("Erase All Local Data for This Account?")
                .setMessage("This will permanently delete your local chats, encrypted API keys, and exported files for " + session.getFriendlyName() + ".")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Erase Everything", (d, w) -> runTask(() -> {
                    session.eraseCurrentAccountLocalData();
                    AppExecutors.main(() -> {
                        authTab = 0;
                        renderAuthScreen("Account local data erased");
                    });
                })).show();
        });

        ui.button(root, "Sign Out (Wipe Session & Memory)", false, interactiveViews, () -> runTask(() -> {
            session.signOut();
            AppExecutors.main(() -> {
                authTab = 0;
                renderAuthScreen("Signed out cleanly");
            });
        }));
    }

    @Override
    protected void onActivityResult(int reqCode, int resCode, Intent data) {
        super.onActivityResult(reqCode, resCode, data);
        if (appLock != null && appLock.handleActivityResult(reqCode, resCode)) {
            if (appLock.shouldBlockAccess(this)) {
                finish();
            } else {
                if (session.isLoggedIn()) renderScreen();
                else startAppFlow();
            }
            return;
        }
        if (reqCode == REQ_V9_STUDIO) {
            if (globalPrefs != null && ui != null) {
                ui.darkTheme = globalPrefs.getBoolean("dark_theme", true);
            }
            if (resCode == RESULT_OK && data != null && data.hasExtra("open_main_screen")) {
                screen = data.getIntExtra("open_main_screen", 0);
            }
            renderScreen();
            return;
        }
        if (resCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (reqCode == REQ_PICK_VIDEO || reqCode == REQ_CAPTURE_VIDEO) {
            runTask(() -> {
                File f = mediaLib.copyStreamToUserImports(uri, "clip", "mp4");
                VideoTimelineController.TimelineClip clip = timelineCtrl.addClip(f);
                activePreviewVideo = clip.sourceFile;
                AppExecutors.main(() -> {
                    launchNexoraV9Studio();
                    renderVideoEditorScreen();
                    setStatus("Added clip: " + clip.sourceFile.getName());
                });
            });
        } else if (reqCode == REQ_PICK_AUDIO) {
            runTask(() -> {
                File f = mediaLib.copyStreamToUserImports(uri, "audio", "m4a");
                selectedExternalAudio = f;
                RealEditorStateBinder.SHARED_VIDEO_CFG.externalAudioFile = f;
                if (RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode == 0) {
                    RealEditorStateBinder.SHARED_VIDEO_CFG.audioMode = 2;
                }
                AppExecutors.main(() -> {
                    launchNexoraV9Studio();
                    renderVideoEditorScreen();
                    setStatus("Attached audio: " + f.getName());
                });
            });
        } else if (reqCode == REQ_PICK_PHOTO) {
            runTask(() -> {
                photoEngine.loadSampledFromUri(uri);
                showingOriginalBefore = false;
                AppExecutors.main(() -> {
                    screen = 11;
                    renderPhotoEditorScreen();
                    setStatus("Photo loaded into Studio");
                });
            });
        }
    }

    private void applyCanvasTransform(float zoom, float panX, float panY, float rotDeg, float alpha) {
        if (videoTextureView == null) return;
        videoTextureView.setPivotX(videoTextureView.getWidth() * 0.5f);
        videoTextureView.setPivotY(videoTextureView.getHeight() * 0.5f);
        videoTextureView.setScaleX(baseVideoScaleX * zoom * liveFlipX);
        videoTextureView.setScaleY(baseVideoScaleY * zoom * liveFlipY);
        videoTextureView.setTranslationX(panX);
        videoTextureView.setTranslationY(panY);
        videoTextureView.setRotation(rotDeg);
        float outAlpha = com.acf.standalone.media.ProNleProjectModel.INSTANCE.mainTrackHidden ? 0f : Math.max(0.05f, Math.min(1.0f, alpha));
        videoTextureView.setAlpha(outAlpha);
    }


    // ---- NEXORA corrected timeline helper hooks ----
    private com.acf.standalone.media.ProNleTimelineUi.PlayheadProvider nexoraPlayheadProvider() {
        return new com.acf.standalone.media.ProNleTimelineUi.PlayheadProvider() {
            @Override public long getPlayheadMs() {
                return timelineCtrl != null ? timelineCtrl.getPlayheadMs() : 0L;
            }
            @Override public long getDurationMs() {
                return timelineCtrl != null ? Math.max(1L, timelineCtrl.getTotalDurationMs()) : 1L;
            }
            @Override public void seekTo(long ms) {
                long clamped = Math.max(0L, ms);
                com.acf.standalone.media.ProNleEffectState.markUserSeek(clamped);
                if (timelineCtrl != null) timelineCtrl.seekPlayheadMs(clamped);
            }
        };
    }

    public void nexoraAttachTimelineUi(android.view.ViewGroup parent) {
        if (parent == null) return;
        final android.content.Context ctx = this;
        final android.widget.LinearLayout toolbarHolder = new android.widget.LinearLayout(ctx);
        toolbarHolder.setOrientation(android.widget.LinearLayout.VERTICAL);
        toolbarHolder.setVisibility(android.view.View.GONE);

        com.acf.standalone.media.ProNleTimelineUi.EffectBarListener l =
            new com.acf.standalone.media.ProNleTimelineUi.EffectBarListener() {
                @Override public void onEffectToolbarRequested(boolean visible) {
                    toolbarHolder.setVisibility(visible ? android.view.View.VISIBLE : android.view.View.GONE);
                }
                @Override public void onEffectAdjustRequested() {
                    toolbarHolder.removeAllViews();
                    toolbarHolder.addView(com.acf.standalone.media.ProNleTimelineUi.buildAdjustPanel(ctx));
                    toolbarHolder.setVisibility(android.view.View.VISIBLE);
                    applyCanvasTransform(liveCanvasZoom, liveCanvasPanX, liveCanvasPanY, liveCanvasRot, 1f);
                }
                @Override public void onEffectReplaceRequested() {
                    int idx = timelineCtrl != null ? timelineCtrl.getSelectedIndex() : -1;
                    if (idx >= 0) {
                        com.acf.standalone.media.ProNleEffectState.setActiveEffect("Diamond Zoom");
                        ProNleEffectState.activeEffect = "Diamond Zoom";
                        renderVideoEditorScreen();
                    }
                }
                @Override public void onEffectDuplicateRequested() {
                    int idx = timelineCtrl != null ? timelineCtrl.getSelectedIndex() : -1;
                    if (idx >= 0 && timelineCtrl.duplicateClip(idx)) {
                        renderVideoEditorScreen();
                    }
                }
                @Override public void onEffectDeleteRequested() {
                    com.acf.standalone.media.ProNleEffectState.clearEffect();
                    ProNleEffectState.activeEffect = "None";
                    toolbarHolder.setVisibility(android.view.View.GONE);
                    renderVideoEditorScreen();
                }
                @Override public void onEffectLayerRequested() {
                    renderVideoEditorScreen();
                }
            };

        parent.addView(com.acf.standalone.media.ProNleTimelineUi.buildEffectBar(ctx, l));
        toolbarHolder.addView(com.acf.standalone.media.ProNleTimelineUi.buildEffectToolbar(ctx, l));
        parent.addView(toolbarHolder);
        parent.addView(com.acf.standalone.media.ProNleTimelineUi.buildBeatsPanel(
                ctx, nexoraPlayheadProvider()));
    }

    public void nexoraShowTransitionSheet(final int clipIdx) {
        new com.acf.standalone.media.ProNleTransitionSheet(this,
            new com.acf.standalone.media.ProNleTransitionSheet.Listener() {
                @Override public void onTransition(String id, boolean applyToAll) {
                    if (timelineCtrl == null) return;
                    try {
                        VideoTimelineController.TransitionType tt = safeTransition(id);
                        if (applyToAll) {
                            for (int i = 0; i < timelineCtrl.getClips().size(); i++) {
                                timelineCtrl.setClipTransitionOut(i, tt);
                            }
                        } else if (clipIdx >= 0 && clipIdx < timelineCtrl.getClips().size()) {
                            timelineCtrl.setClipTransitionOut(clipIdx, tt);
                        }
                        renderVideoEditorScreen();
                    } catch (Exception ignored) {}
                }
            }).show();
    }

    private VideoTimelineController.TransitionType safeTransition(String name) {
        if (name == null) return VideoTimelineController.TransitionType.NONE;
        String n = name.trim().toUpperCase(java.util.Locale.US).replace(' ', '_');
        try { return VideoTimelineController.TransitionType.valueOf(n); }
        catch (Exception e) {
            com.acf.standalone.core.SafeLog.error("MainActivity", "unknown transition " + name, e);
            return VideoTimelineController.TransitionType.NONE;
        }
    }


    private void attachV9StudioQuickLaunch(android.view.ViewGroup root) {
        if (root == null) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            if ("V9_STUDIO_FAB".equals(root.getChildAt(i).getTag())) return;
        }
        android.widget.Button btn = new android.widget.Button(this);
        btn.setTag("V9_STUDIO_FAB");
        btn.setText("V9 Studio");
        btn.setAllCaps(false);
        btn.setTextColor(android.graphics.Color.WHITE);
        btn.setTextSize(12f);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.argb(180, 14, 165, 233));
        bg.setCornerRadius(48f);
        bg.setStroke(2, android.graphics.Color.argb(180, 255, 255, 255));
        btn.setBackground(bg);
        btn.setPadding(36, 18, 36, 18);
        btn.setOnClickListener(v -> {
            try {
                startActivity(new android.content.Intent(this, com.acf.standalone.v9.ui.NexoraV9StudioActivity.class));
            } catch (Throwable t) {
                android.widget.Toast.makeText(this, "V9 Studio error: " + t.getMessage(), android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM | android.view.Gravity.END
        );
        lp.setMargins(0, 0, 32, 180);
        root.addView(btn, lp);
    }


    private void triggerGlobalUpdateCheckOnce() {
        if (mainUpdateCheckStarted) return;
        mainUpdateCheckStarted = true;
        AppExecutors.io(() -> {
            try {
                com.acf.standalone.v9.engine.UpdateCheckResult res =
                        com.acf.standalone.v9.engine.NexoraUpdateManager.INSTANCE.checkForUpdate(this, false,
                                "https://raw.githubusercontent.com/Sushant122s/NEXORA-Releases/main/latest.json");
                if (res instanceof com.acf.standalone.v9.engine.UpdateCheckResult.Available) {
                    cachedAvailableUpdate = ((com.acf.standalone.v9.engine.UpdateCheckResult.Available) res).getInfo();
                    AppExecutors.main(() -> {
                        if (screen == 0 && !isFinishing()) renderScreen();
                    });
                }
            } catch (Throwable ignored) {}
        });
    }

    private void launchNexoraV9Studio() {
        launchNexoraV9StudioTab("HOME");
    }

    private void launchNexoraV9StudioTab(String tabName) {
        try {
            android.content.Intent i = new android.content.Intent(this, com.acf.standalone.v9.ui.NexoraV9StudioActivity.class);
            if (tabName != null) {
                i.putExtra(com.acf.standalone.v9.ui.NexoraV9StudioActivity.EXTRA_OPEN_TAB, tabName);
            }
            startActivityForResult(i, REQ_V9_STUDIO);
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, "V9 Studio launch error: " + t.getMessage(), android.widget.Toast.LENGTH_SHORT).show();
        }
    }

}
