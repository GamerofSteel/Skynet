package net.skynet.window;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Alle Windows-Aufrufe für das angedockte Fenster (nur JNA, kein Minecraft, nur auf Windows laden). Rechtecke sind {x, y, w, h} in Pixeln. */
final class Win {
   private static final User32 U = User32.INSTANCE;
   private static final HWND TOPMOST = new HWND(new Pointer(-1L));
   private static final HWND NOTOPMOST = new HWND(new Pointer(-2L));
   private static final int NOSIZE = 0x1;
   private static final int NOMOVE = 0x2;
   private static final int NOZORDER = 0x4;
   private static final int NOACTIVATE = 0x10;
   private static final int NOSENDCHANGING = 0x400;
   /** Nicht auf das fremde Programm warten: ein hängender Browser darf das Spiel nicht einfrieren. */
   private static final int ASYNC = 0x4000;
   private static final int GWL_STYLE = -16;
   private static final int GWL_EXSTYLE = -20;
   private static final int WS_CAPTION = 0x00C00000;
   private static final int WS_MINIMIZE = 0x20000000;
   private static final int WS_MAXIMIZE = 0x01000000;
   private static final int EX_TOPMOST = 0x8;
   private static final int EX_TOOLWINDOW = 0x80;
   private static final Set<String> SHELL = Set.of("Progman", "WorkerW", "Shell_TrayWnd", "Shell_SecondaryTrayWnd");

   interface User extends StdCallLibrary {
      User I = Native.load("user32", User.class, W32APIOptions.DEFAULT_OPTIONS);

      boolean ShowWindowAsync(HWND h, int cmd);
   }

   interface Dwm extends StdCallLibrary {
      Dwm I = Native.load("dwmapi", Dwm.class);

      int DwmGetWindowAttribute(HWND h, int attr, RECT out, int size);

      int DwmGetWindowAttribute(HWND h, int attr, IntByReference out, int size);
   }

   record Entry(HWND hwnd, String title) {
   }

   private Win() {
   }

   static HWND hwnd(long handle) {
      return new HWND(new Pointer(handle));
   }

   static boolean exists(HWND h) {
      return h != null && U.IsWindow(h);
   }

   /** Vorderes Fenster; bei einem Dialog oder Popup das Hauptfenster dazu. */
   static HWND foreground() {
      HWND h = U.GetForegroundWindow();
      if (h == null) {
         return null;
      }
      HWND r = U.GetAncestor(h, 3);
      return r == null ? h : r;
   }

   /** Fenster, das der User gerade mit der Maus zieht oder in der Größe ändert, sonst null. */
   static HWND moving() {
      WinUser.GUITHREADINFO i = new WinUser.GUITHREADINFO();
      return U.GetGUIThreadInfo(0, i) ? i.hwndMoveSize : null;
   }

   static int[] cursor() {
      POINT p = new POINT();
      return U.GetCursorPos(p) ? new int[]{p.x, p.y} : null;
   }

   static boolean minimized(HWND h) {
      return (U.GetWindowLong(h, GWL_STYLE) & WS_MINIMIZE) != 0;
   }

   static boolean maximized(HWND h) {
      return (U.GetWindowLong(h, GWL_STYLE) & WS_MAXIMIZE) != 0;
   }

   static boolean topmost(HWND h) {
      return (U.GetWindowLong(h, GWL_EXSTYLE) & EX_TOPMOST) != 0;
   }

   /** Äußeres Rechteck inklusive unsichtbarem Rand. */
   static int[] outer(HWND h) {
      RECT r = new RECT();
      return U.GetWindowRect(h, r) ? rect(r) : null;
   }

   /** Sichtbares Rechteck (ohne den unsichtbaren Rand von Windows 10/11). */
   static int[] frame(HWND h) {
      RECT r = new RECT();
      return Dwm.I.DwmGetWindowAttribute(h, 9, r, r.size()) == 0 ? rect(r) : outer(h);
   }

   private static int[] rect(RECT r) {
      return new int[]{r.left, r.top, r.right - r.left, r.bottom - r.top};
   }

   /** Sichtbares Rechteck setzen und über alle Fenster legen, ohne den Fokus zu nehmen. */
   static void place(HWND h, int[] want) {
      int[] o = outer(h);
      int[] f = frame(h);
      if (o != null && f != null) {
         U.SetWindowPos(h, TOPMOST, want[0] - (f[0] - o[0]), want[1] - (f[1] - o[1]), want[2] + o[2] - f[2], want[3] + o[3] - f[3], NOACTIVATE | ASYNC);
      }
   }

   /** Ohne Titelleiste: so sieht ein Browser aus, der auf Vollbild geschaltet hat. */
   static boolean bare(HWND h) {
      return (U.GetWindowLong(h, GWL_STYLE) & WS_CAPTION) != WS_CAPTION;
   }

   static boolean fillsMonitor(HWND h) {
      WinUser.MONITORINFO i = new WinUser.MONITORINFO();
      int[] f = outer(h);
      return f != null && U.GetMonitorInfo(U.MonitorFromWindow(h, 2), i).booleanValue() && Zone.near(f, rect(i.rcMonitor));
   }

   /** Wie place, aber ohne das Programm zu fragen: im Vollbild lehnen Browser sonst jede andere Größe ab. */
   static void force(HWND h, int[] r) {
      U.SetWindowPos(h, TOPMOST, r[0], r[1], r[2], r[3], NOACTIVATE | ASYNC | NOSENDCHANGING);
   }

   static void setOuter(HWND h, int[] r) {
      U.SetWindowPos(h, null, r[0], r[1], r[2], r[3], NOACTIVATE | NOZORDER | ASYNC);
   }

   static void raise(HWND h) {
      U.SetWindowPos(h, TOPMOST, 0, 0, 0, 0, NOMOVE | NOSIZE | NOACTIVATE | ASYNC);
   }

   /** Nicht mehr im Vordergrund halten; below = danach direkt hinter dieses Fenster legen. */
   static void lower(HWND h, HWND below) {
      U.SetWindowPos(h, NOTOPMOST, 0, 0, 0, 0, NOMOVE | NOSIZE | NOACTIVATE | ASYNC);
      if (below != null && !below.equals(h)) {
         U.SetWindowPos(h, below, 0, 0, 0, 0, NOMOVE | NOSIZE | NOACTIVATE | ASYNC);
      }
   }

   /** Aus maximiert/minimiert zurückholen, ohne den Fokus zu nehmen. */
   static void normal(HWND h) {
      User.I.ShowWindowAsync(h, 4);
   }

   static void maximize(HWND h) {
      User.I.ShowWindowAsync(h, 3);
   }

   static String title(HWND h) {
      char[] b = new char[256];
      int n = U.GetWindowText(h, b, b.length);
      return new String(b, 0, Math.max(0, n));
   }

   private static String cls(HWND h) {
      char[] b = new char[128];
      int n = U.GetClassName(h, b, b.length);
      return new String(b, 0, Math.max(0, n));
   }

   /** Andockbares Programmfenster: sichtbar, mit Titel, nicht Minecraft selbst, nicht Desktop/Taskleiste. */
   static boolean usable(HWND h) {
      if (h == null || !U.IsWindowVisible(h) || title(h).isBlank() || SHELL.contains(cls(h))) {
         return false;
      }
      IntByReference pid = new IntByReference();
      U.GetWindowThreadProcessId(h, pid);
      if (pid.getValue() == (int)ProcessHandle.current().pid()) {
         return false;
      }
      // 14 = cloaked: von Windows versteckte App-Fenster
      IntByReference cloaked = new IntByReference();
      return Dwm.I.DwmGetWindowAttribute(h, 14, cloaked, 4) != 0 || cloaked.getValue() == 0;
   }

   static List<Entry> list() {
      List<Entry> l = new ArrayList<>();
      U.EnumWindows((h, p) -> {
         // Exceptions dürfen nicht in den nativen Aufruf zurück
         try {
            if (usable(h) && (U.GetWindowLong(h, GWL_EXSTYLE) & EX_TOOLWINDOW) == 0) {
               l.add(new Entry(h, title(h)));
            }
         } catch (Throwable ignored) {
         }
         return true;
      }, null);
      return l;
   }
}
