package org.lwjgl.glfw;

import static com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_DISABLED;
import static com.movtery.zalithlauncher.bridge.ZLBridgeStatesKt.CURSOR_ENABLED;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Choreographer;

import androidx.annotation.Keep;

import com.movtery.inputmap.keycodes.LwjglGlfwKeycode;
import com.movtery.zalithlauncher.bridge.CursorShape;
import com.movtery.zalithlauncher.bridge.LoggerBridge;
import com.movtery.zalithlauncher.bridge.NativeLibraryLoader;
import com.movtery.zalithlauncher.bridge.ZLBridgeStates;

import android.view.KeyEvent;
import android.view.MotionEvent;
import com.israadev.nuxlauncher.core.game.input.EfficientAndroidLWJGLKeycode;
import com.israadev.nuxlauncher.core.game.input.ModifierKeys;
import com.movtery.zalithlauncher.game.sdl.SdlBridge;
import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLSurface;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.function.Consumer;

import dalvik.annotation.optimization.CriticalNative;

@Keep
public class CallbackBridge {
    private static final int GLFW_IBEAM_CURSOR = 0x36002;
    private static final int GLFW_HAND_CURSOR = 0x36004;
    private static final int GLFW_CROSSHAIR_CURSOR = 0x36003;
    private static final int GLFW_RESIZE_NS_CURSOR = 0x36006;
    private static final int GLFW_RESIZE_EW_CURSOR = 0x36005;
    private static final int GLFW_RESIZE_ALL_CURSOR = 0x36009;
    private static final int GLFW_NOT_ALLOWED_CURSOR = 0x3600A;
    private static final int GLFW_ARROW_CURSOR = 0x36001;

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static volatile boolean isGrabbing = false;
    private static final Consumer<Boolean> grabListener = isGrabbing ->
            ZLBridgeStates.changeCursorMode(isGrabbing ? CURSOR_DISABLED : CURSOR_ENABLED);

    private static int cursorShape = GLFW_ARROW_CURSOR;
    private static final Consumer<CursorShape> cursorShapeListener = ZLBridgeStates::changeCursorShape;

    public static final int CLIPBOARD_COPY = 2000;
    public static final int CLIPBOARD_PASTE = 2001;
    public static final int CLIPBOARD_OPEN = 2002;

    public static final int NOTIF_TYPE_SDL = 0;
    public static final int ACTION_INIT_LAUNCHER_INTEGRATION = 0;
    public static final int ACTION_SEND_TEXTBOX_RECT = 1;

    public static final int SDL = NOTIF_TYPE_SDL;
    public static final int INIT = ACTION_INIT_LAUNCHER_INTEGRATION;

    public static boolean sGamepadDirectInput = false;

    public static float mouseX = 0f;
    public static float mouseY = 0f;
    public static float deltaX = 0f;
    public static float deltaY = 0f;
    public static int windowWidth = 1280;
    public static int windowHeight = 720;

    public static final ByteBuffer sGamepadButtonBuffer;
    public static final FloatBuffer sGamepadAxisBuffer;

    private static GraphicOutputListener sGraphicOutputListener;

    public static void setGraphicOutputListener(GraphicOutputListener listener) {
        sGraphicOutputListener = listener;
    }

    public static Context sContext = null;

    private static void postFrameCallbackDelayed(Choreographer.FrameCallback callback, long delayMillis) {
        MAIN_HANDLER.post(() -> Choreographer.getInstance().postFrameCallbackDelayed(callback, delayMillis));
    }

    @Keep
    public static boolean notifyLauncher(int type, int... action) {
        if (action == null || action.length == 0) {
            LoggerBridge.append("AmberLauncher: SDL notification has no action");
            return false;
        }
        switch (type) {
            case NOTIF_TYPE_SDL:
                if (action[0] == ACTION_INIT_LAUNCHER_INTEGRATION) {
                    if (!SdlBridge.markSdlInitialized()) {
                        return true;
                    }
                    try {
                        LoggerBridge.append("AmberLauncher: loading SDL3");
                        System.loadLibrary("SDL3");
                        LoggerBridge.append("AmberLauncher: loading SDL2");
                        System.loadLibrary("SDL2");
                        LoggerBridge.append("AmberLauncher: setting up SDL JNI");
                        SdlBridge.setupJNI();
                        LoggerBridge.append("AmberLauncher: binding SDL surface");
                        SdlBridge.setSdlEnabled(true);
                        // SDL harus tahu orientasi bawaan layar + rotasi saat ini sebelum jendela dibuat
                        SDLActivity.sendInitialOrientation();
                        SDLSurface surface = SDLActivity.getSDLSurface();
                        if (surface != null) {
                            surface.surfaceChanged();
                            if (windowWidth > 0 && windowHeight > 0) {
                                surface.nativeResize(windowWidth, windowHeight);
                            }
                        }
                        LoggerBridge.append("AmberLauncher: SDL support enabled!");
                        return true;
                    } catch (Throwable e) {
                        SdlBridge.setSdlEnabled(false);
                        SdlBridge.clearSdlInitialized();
                        StringWriter trace = new StringWriter();
                        e.printStackTrace(new PrintWriter(trace));
                        LoggerBridge.append("AmberLauncher: SDL launcher integration is unavailable:\n" + trace);
                    }
                }
                break;
        }
        return false;
    }

    @Keep
    public static void nativeNotifyLauncher(int type, int... action) {
        notifyLauncher(type, action);
    }

    public static void clearSdlBridgeState() {
        sGamepadDirectInput = false;
    }

    @Keep
    public static String accessAndroidClipboard(int type, String copyContent) {
        if (sContext == null) return "";
        try {
            ClipboardManager clipboard = (ClipboardManager) sContext.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) return "";
            switch (type) {
                case CLIPBOARD_COPY:
                    ClipData clip = ClipData.newPlainText("AMBER_CLIP", copyContent);
                    clipboard.setPrimaryClip(clip);
                    return copyContent;
                case CLIPBOARD_PASTE:
                    if (clipboard.hasPrimaryClip() && clipboard.getPrimaryClipDescription() != null && clipboard.getPrimaryClipDescription().hasMimeType(android.content.ClipDescription.MIMETYPE_TEXT_PLAIN)) {
                        CharSequence text = clipboard.getPrimaryClip().getItemAt(0).getText();
                        return text != null ? text.toString() : "";
                    }
                    return "";
            }
        } catch (Throwable e) {
            Log.e("CallbackBridge", "accessAndroidClipboard error: " + e.getMessage());
        }
        return "";
    }

    @Keep
    public static void onGrabStateChanged(final boolean grabbing) {
        Log.i("AMBER_INPUT", "Grab callback received: " + grabbing);
        isGrabbing = grabbing;
        deltaX = 0f;
        deltaY = 0f;
        postFrameCallbackDelayed((time) -> {
            if (isGrabbing != grabbing) return;
            Log.i("AMBER_INPUT", "Grab changed : " + grabbing);
            synchronized (grabListener) {
                grabListener.accept(isGrabbing);
            }
        }, 16);
    }

    @Keep
    public static void onCursorShapeChanged(final int shape) {
        cursorShape = shape;
        postFrameCallbackDelayed((time) -> {
            if (cursorShape != shape) return;
            synchronized (cursorShapeListener) {
                CursorShape shape1;
                switch (cursorShape) {
                    case GLFW_IBEAM_CURSOR:
                        shape1 = CursorShape.IBeam;
                        break;
                    case GLFW_HAND_CURSOR:
                        shape1 = CursorShape.Hand;
                        break;
                    case GLFW_CROSSHAIR_CURSOR:
                        shape1 = CursorShape.CrossHair;
                        break;
                    case GLFW_RESIZE_NS_CURSOR:
                        shape1 = CursorShape.ResizeNS;
                        break;
                    case GLFW_RESIZE_EW_CURSOR:
                        shape1 = CursorShape.ResizeEW;
                        break;
                    case GLFW_RESIZE_ALL_CURSOR:
                        shape1 = CursorShape.ResizeAll;
                        break;
                    case GLFW_NOT_ALLOWED_CURSOR:
                        shape1 = CursorShape.NotAllowed;
                        break;
                    default:
                        shape1 = CursorShape.Arrow;
                }
                cursorShapeListener.accept(shape1);
            }
        }, 16);
    }

    @Keep
    public static void onGraphicOutput() {
        if (sGraphicOutputListener != null) {
            sGraphicOutputListener.onGraphicOutput();
        }
    }

    @Keep
    public static void onDirectInputEnable() {
        Log.i("AMBER_INPUT", "Direct input enabled");
        // Mod controller yang membaca GLFW langsung sudah aktif: controller diteruskan apa adanya.
        sGamepadDirectInput = true;
    }

    /**
     * Penerima input untuk mesin yang tidak memakai pustaka GLFW milik launcher: mesin Rust Starling (proses :rust),
     * yang kontrol Amber-nya memakai kelas ini apa adanya. Null di proses game Java, jadi semua jalur lama berjalan
     * seperti biasa. Menyala lewat com.israadev.nuxlauncher.starling.StarlingOverlay.
     */
    public interface InputSink {
        void key(int keycode, boolean isDown);

        void mouseButton(int button, boolean isDown);

        void cursorDelta(float dx, float dy);

        void scroll(double xoffset, double yoffset);
    }

    public static volatile InputSink sink;

    public static void sendCursorPos(float x, float y) {
        mouseX = x;
        mouseY = y;
        if (sink != null) return; // mesin Starling memakai sentuhan aslinya di menu, bukan posisi kursor dari sini
        nativeSendCursorPos(mouseX, mouseY);
        if (!SdlBridge.getSdlEnabled()) return;
        SDLActivity.onNativeMouse(0, MotionEvent.ACTION_MOVE, x, y, false);
    }

    public static void sendCursorDelta(float dx, float dy) {
        InputSink s = sink;
        if (s != null) {
            s.cursorDelta(dx, dy);
            return;
        }
        deltaX = dx;
        deltaY = dy;
        mouseX += dx;
        mouseY += dy;
        nativeSendCursorPos(mouseX, mouseY);
        if (!SdlBridge.getSdlEnabled()) return;
        SDLActivity.onNativeMouse(0, MotionEvent.ACTION_MOVE, dx, dy, true);
    }

    public static void sendUpdateWindowSize(int w, int h) {
        final boolean sizeChanged = (w != windowWidth || h != windowHeight);
        windowWidth = w;
        windowHeight = h;
        try {
            nativeSendScreenSize(w, h);
        } catch (Throwable ignored) {}

        // Minecraft 26.x (SDL3) mengambil ukuran jendela dari SDL, bukan dari nativeSendScreenSize.
        // Tanpa ini, mengganti resolusi di dalam game (atau surface berubah ukuran) hanya mengubah
        // buffer SurfaceView, sedangkan jendela SDL tetap berukuran lama sehingga gambar dan
        // posisi sentuhan tidak lagi cocok. Hanya dikirim bila ukuran benar-benar berubah.
        if (sizeChanged && w > 0 && h > 0 && SdlBridge.getSdlEnabled()) {
            SDLSurface surface = SDLActivity.getSDLSurface();
            if (surface != null) {
                try {
                    surface.nativeResize(w, h);
                } catch (Throwable t) {
                    LoggerBridge.append("AmberLauncher: gagal meneruskan ukuran jendela ke SDL: " + t);
                }
            }
        }
    }

    public static volatile boolean holdingAlt = false;
    public static volatile boolean holdingCapslock = false;
    public static volatile boolean holdingCtrl = false;
    public static volatile boolean holdingNumlock = false;
    public static volatile boolean holdingShift = false;

    /** Shift/Ctrl/Alt yang ditahan lewat sendKeycode (keyboard fisik dan tombol layar virtual). */
    private static final ModifierKeys sHeldModifiers = new ModifierKeys();

    public static int getCurrentMods() {
        int v = sHeldModifiers.heldMods();
        if (holdingAlt) v |= LwjglGlfwKeycode.GLFW_MOD_ALT;
        if (holdingCapslock) v |= LwjglGlfwKeycode.GLFW_MOD_CAPS_LOCK;
        if (holdingCtrl) v |= LwjglGlfwKeycode.GLFW_MOD_CONTROL;
        if (holdingNumlock) v |= LwjglGlfwKeycode.GLFW_MOD_NUM_LOCK;
        if (holdingShift) v |= LwjglGlfwKeycode.GLFW_MOD_SHIFT;
        return v;
    }

    private static int sMouseButtonState = 0;

    public static void sendMouseButton(int button, boolean status) {
        sendMouseKeycode(button, getCurrentMods(), status);
    }

    public static void putMouseEvent(int button, boolean isDown) {
        sendMouseKeycode(button, getCurrentMods(), isDown);
    }

    // Diagnosis klik: jumlah tekan/lepas per tombol mouse yang benar-benar dikirim ke game, dari semua jalur
    // (tombol layar, mouse fisik, gamepad, makro). Indeks: 0=kiri, 1=kanan, 2=tengah, 3=lainnya.
    // Dibaca MouseDiag.clicks() untuk laporan sesi: bila angka tekan kiri naik tapi serangan tidak masuk,
    // klik sudah sampai ke game dan penyebabnya ada di game, server, atau mod.
    public static final java.util.concurrent.atomic.AtomicIntegerArray sentButtonDown =
            new java.util.concurrent.atomic.AtomicIntegerArray(4);
    public static final java.util.concurrent.atomic.AtomicIntegerArray sentButtonUp =
            new java.util.concurrent.atomic.AtomicIntegerArray(4);
    // Lama tahan tombol kiri (ms): terlama, dan jumlah tahanan di atas 500 ms (misalnya menghancurkan blok).
    public static volatile long sentLeftHoldMaxMs = 0L;
    public static volatile int sentLeftHoldLong = 0;
    private static volatile long sLeftDownAtNs = 0L;

    private static void countMouseButton(int button, boolean isDown) {
        int idx;
        if (button == LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT) idx = 0;
        else if (button == LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT) idx = 1;
        else if (button == LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE) idx = 2;
        else idx = 3;
        if (isDown) {
            sentButtonDown.incrementAndGet(idx);
            if (idx == 0) sLeftDownAtNs = System.nanoTime();
        } else {
            sentButtonUp.incrementAndGet(idx);
            if (idx == 0) {
                long t0 = sLeftDownAtNs;
                if (t0 != 0L) {
                    sLeftDownAtNs = 0L;
                    long ms = (System.nanoTime() - t0) / 1_000_000L;
                    if (ms > sentLeftHoldMaxMs) sentLeftHoldMaxMs = ms;
                    if (ms >= 500L) sentLeftHoldLong++;
                }
            }
        }
    }

    public static void sendMouseKeycode(int button, int modifiers, boolean isDown) {
        countMouseButton(button, isDown);
        InputSink s = sink;
        if (s != null) {
            s.mouseButton(button, isDown);
            return;
        }
        nativeSendMouseButton(button, isDown ? 1 : 0, modifiers);
        if (!SdlBridge.getSdlEnabled()) return;
        int aKey = -1;
        switch (button) {
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT:
                aKey = MotionEvent.BUTTON_PRIMARY;
                break;
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT:
                aKey = MotionEvent.BUTTON_SECONDARY;
                break;
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE:
                aKey = MotionEvent.BUTTON_TERTIARY;
                break;
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_5:
                aKey = MotionEvent.BUTTON_BACK;
                break;
            case LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_4:
                aKey = MotionEvent.BUTTON_FORWARD;
                break;
        }
        if (aKey != -1) {
            if (isDown) {
                sMouseButtonState |= aKey;
            } else {
                sMouseButtonState &= ~aKey;
            }
            SDLActivity.onNativeMouse(sMouseButtonState, isDown ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_UP, mouseX, mouseY, false);
        }
    }

    public static void sendMouseKeycode(int keycode) {
        sendMouseKeycode(keycode, getCurrentMods(), true);
        sendMouseKeycode(keycode, getCurrentMods(), false);
    }

    public static void putMouseEvent(int button) {
        putMouseEvent(button, true);
        postFrameCallbackDelayed(l -> putMouseEvent(button, false), 33);
    }

    public static void putMouseEventWithCoords(int button, float x, float y) {
        sendCursorPos(x, y);
        putMouseEvent(button);
    }

    public static void sendKeycode(int keycode, char keychar, int scancode, int modifiers, boolean isDown) {
        // Catat Shift/Ctrl/Alt supaya klik mouse dan tombol berikutnya membawa "mods" yang benar
        // (Minecraft baru membaca Shift + klik di inventory dari sini).
        modifiers = sHeldModifiers.onKey(keycode, isDown, modifiers);
        InputSink s = sink;
        if (s != null) {
            if (keycode > LwjglGlfwKeycode.GLFW_KEY_UNKNOWN && keycode <= LwjglGlfwKeycode.GLFW_KEY_LAST) {
                s.key(keycode, isDown);
            }
            return; // teks lewat papan ketik mesin sendiri, bukan karakter dari sini
        }
        if (keycode > LwjglGlfwKeycode.GLFW_KEY_UNKNOWN && keycode <= LwjglGlfwKeycode.GLFW_KEY_LAST) {
            nativeSendKey(keycode, scancode, isDown ? 1 : 0, modifiers);
        }
        if (isDown && !Character.isISOControl(keychar)) {
            nativeSendCharMods(keychar, modifiers);
            nativeSendChar(keychar);
        }
        if (!SdlBridge.getSdlEnabled()) return;
        int androidKeycode = EfficientAndroidLWJGLKeycode.getSdlAndroidKeycode(keycode);
        if (androidKeycode == KeyEvent.KEYCODE_UNKNOWN) return;
        try {
            if (isDown) {
                SDLActivity.onNativeKeyDown(androidKeycode);
                if (isTextEventChar(keychar, modifiers) && SDLActivity.isSDLTextInputActive()) {
                    SDLActivity.onNativeTextInput(String.valueOf(keychar));
                }
            } else {
                SDLActivity.onNativeKeyUp(androidKeycode);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isTextEventChar(char keychar, int modifiers) {
        if (Character.isISOControl(keychar)) return false;
        return (modifiers & LwjglGlfwKeycode.GLFW_MOD_CONTROL) == 0;
    }

    public static void sendKeyPress(int keyCode, int modifiers, boolean status) {
        sendKeyPress(keyCode, 0, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, int scancode, int modifiers, boolean status) {
        sendKeyPress(keyCode, '\u0000', scancode, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, char keyChar, int scancode, int modifiers, boolean status) {
        sendKeycode(keyCode, keyChar, scancode, modifiers, status);
    }

    public static void sendKeyPress(int keyCode, boolean isDown) {
        sendKeycode(keyCode, '\u0000', 0, getCurrentMods(), isDown);
    }

    public static void sendKeyPress(int keyCode) {
        sendKeyPress(keyCode, getCurrentMods(), true);
        MAIN_HANDLER.postDelayed(() -> sendKeyPress(keyCode, getCurrentMods(), false), 33);
    }

    public static void sendChar(char keychar, int modifiers) {
        if (sink != null) return;
        nativeSendCharMods(keychar, modifiers);
        nativeSendChar(keychar);
        if (!SdlBridge.getSdlEnabled()) return;
        try {
            int code = EfficientAndroidLWJGLKeycode.getAndroidKeycode(keychar);
            SDLActivity.onNativeKeyDown(code);
            SDLActivity.onNativeKeyUp(code);
        } catch (Throwable ignored) {}
    }

    public static void sendChar(char keychar) {
        sendChar(keychar, 0);
    }

    public static void sendScroll(double xoffset, double yoffset) {
        InputSink s = sink;
        if (s != null) {
            s.scroll(xoffset, yoffset);
            return;
        }
        nativeSendScroll(xoffset, yoffset);
        if (!SdlBridge.getSdlEnabled()) return;
        SDLActivity.onNativeMouse(0, MotionEvent.ACTION_SCROLL, (float) xoffset, (float) yoffset, false);
    }

    public static void resetInputState() {
        if (sink != null) {
            deltaX = 0f;
            deltaY = 0f;
            return;
        }
        nativeResetInputState();
        if (SdlBridge.getSdlEnabled() && sMouseButtonState != 0) {
            SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, mouseX, mouseY, false);
        }
        deltaX = 0f;
        deltaY = 0f;
        sMouseButtonState = 0;
        holdingAlt = false;
        holdingCapslock = false;
        holdingCtrl = false;
        holdingNumlock = false;
        holdingShift = false;
        sHeldModifiers.clear();
    }

    // Native functions registered by libpojavexec.so
    @Keep @CriticalNative public static native void nativeSetUseInputStackQueue(boolean useInputStackQueue);
    @Keep @CriticalNative private static native boolean nativeSendChar(char codepoint);
    @Keep @CriticalNative private static native boolean nativeSendCharMods(char codepoint, int mods);
    @Keep @CriticalNative private static native void nativeSendKey(int key, int scancode, int action, int mods);
    @Keep @CriticalNative private static native void nativeSendCursorPos(float x, float y);
    @Keep @CriticalNative private static native void nativeSendMouseButton(int button, int action, int mods);
    @Keep @CriticalNative private static native void nativeResetInputState();
    @Keep @CriticalNative private static native void nativeSendScroll(double xoffset, double yoffset);
    @Keep @CriticalNative public static native void nativeSendScreenSize(int width, int height);
    @Keep public static native void nativeSetWindowAttrib(int attrib, int value);
    @Keep public static native void nativeSetGrabbing(boolean grab);
    @Keep public static native int getCurrentFps();

    private static native ByteBuffer nativeCreateGamepadButtonBuffer();
    private static native ByteBuffer nativeCreateGamepadAxisBuffer();

    static {
        if (isStarlingProcess()) {
            // Proses :rust memakai kelas ini hanya untuk kontrol Amber dan tidak memuat pustaka game Java (libpojavexec).
            sGamepadButtonBuffer = null;
            sGamepadAxisBuffer = null;
        } else {
            NativeLibraryLoader.loadPojavLib();
            sGamepadButtonBuffer = nativeCreateGamepadButtonBuffer();
            sGamepadAxisBuffer = nativeCreateGamepadAxisBuffer() != null 
                ? nativeCreateGamepadAxisBuffer().order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                : null;
        }
    }

    private static boolean isStarlingProcess() {
        try {
            if (android.os.Build.VERSION.SDK_INT < 28) return false;
            String name = android.app.Application.getProcessName();
            return name != null && name.endsWith(":rust");
        } catch (Throwable ignored) {
            return false;
        }
    }
}
