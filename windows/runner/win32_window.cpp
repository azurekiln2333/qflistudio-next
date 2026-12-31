#include "win32_window.h"

#include <dwmapi.h>
#include <flutter_windows.h>
#include <windowsx.h>

#include "resource.h"

namespace {

/// Window attribute that enables dark mode window decorations.
///
/// Redefined in case the developer's machine has a Windows SDK older than
/// version 10.0.22000.0.
/// See: https://docs.microsoft.com/windows/win32/api/dwmapi/ne-dwmapi-dwmwindowattribute
#ifndef DWMWA_USE_IMMERSIVE_DARK_MODE
#define DWMWA_USE_IMMERSIVE_DARK_MODE 20
#endif

constexpr const wchar_t kWindowClassName[] = L"FLUTTER_RUNNER_WIN32_WINDOW";

/// Registry key for app theme preference.
///
/// A value of 0 indicates apps should use dark mode. A non-zero or missing
/// value indicates apps should use light mode.
constexpr const wchar_t kGetPreferredBrightnessRegKey[] =
  L"Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";
constexpr const wchar_t kGetPreferredBrightnessRegValue[] = L"AppsUseLightTheme";

// The number of Win32Window objects that currently exist.
static int g_active_window_count = 0;

using EnableNonClientDpiScaling = BOOL __stdcall(HWND hwnd);

// Scale helper to convert logical scaler values to physical using passed in
// scale factor
int Scale(int source, double scale_factor) {
  return static_cast<int>(source * scale_factor);
}

// Dynamically loads the |EnableNonClientDpiScaling| from the User32 module.
// This API is only needed for PerMonitor V1 awareness mode.
void EnableFullDpiSupportIfAvailable(HWND hwnd) {
  HMODULE user32_module = LoadLibraryA("User32.dll");
  if (!user32_module) {
    return;
  }
  auto enable_non_client_dpi_scaling =
      reinterpret_cast<EnableNonClientDpiScaling*>(
          GetProcAddress(user32_module, "EnableNonClientDpiScaling"));
  if (enable_non_client_dpi_scaling != nullptr) {
    enable_non_client_dpi_scaling(hwnd);
  }
  FreeLibrary(user32_module);
}

}  // namespace

// Manages the Win32Window's window class registration.
class WindowClassRegistrar {
 public:
  ~WindowClassRegistrar() = default;

  // Returns the singleton registrar instance.
  static WindowClassRegistrar* GetInstance() {
    if (!instance_) {
      instance_ = new WindowClassRegistrar();
    }
    return instance_;
  }

  // Returns the name of the window class, registering the class if it hasn't
  // previously been registered.
  const wchar_t* GetWindowClass();

  // Unregisters the window class. Should only be called if there are no
  // instances of the window.
  void UnregisterWindowClass();

 private:
  WindowClassRegistrar() = default;

  static WindowClassRegistrar* instance_;

  bool class_registered_ = false;
};

WindowClassRegistrar* WindowClassRegistrar::instance_ = nullptr;

const wchar_t* WindowClassRegistrar::GetWindowClass() {
  if (!class_registered_) {
    WNDCLASS window_class{};
    window_class.hCursor = LoadCursor(nullptr, IDC_ARROW);
    window_class.lpszClassName = kWindowClassName;
    window_class.style = CS_HREDRAW | CS_VREDRAW;
    window_class.cbClsExtra = 0;
    window_class.cbWndExtra = 0;
    window_class.hInstance = GetModuleHandle(nullptr);
    window_class.hIcon =
        LoadIcon(window_class.hInstance, MAKEINTRESOURCE(IDI_APP_ICON));
    // 窗口背景刷用干净的中性浅灰底色，替代刺眼纯白：
    // 消除引擎首帧渲染前的白屏闪烁，窗口始终保持不透明。
    window_class.hbrBackground = CreateSolidBrush(RGB(244, 245, 247));
    window_class.lpszMenuName = nullptr;
    window_class.lpfnWndProc = Win32Window::WndProc;
    RegisterClass(&window_class);
    class_registered_ = true;
  }
  return kWindowClassName;
}

void WindowClassRegistrar::UnregisterWindowClass() {
  UnregisterClass(kWindowClassName, nullptr);
  class_registered_ = false;
}

Win32Window::Win32Window() {
  ++g_active_window_count;
}

Win32Window::~Win32Window() {
  --g_active_window_count;
  Destroy();
}

bool Win32Window::Create(const std::wstring& title,
                         const Point& origin,
                         const Size& size) {
  Destroy();

  const wchar_t* window_class =
      WindowClassRegistrar::GetInstance()->GetWindowClass();

  const POINT target_point = {static_cast<LONG>(origin.x),
                              static_cast<LONG>(origin.y)};
  HMONITOR monitor = MonitorFromPoint(target_point, MONITOR_DEFAULTTONEAREST);
  UINT dpi = FlutterDesktopGetDpiForMonitor(monitor);
  double scale_factor = dpi / 96.0;

  HWND window = CreateWindow(
      window_class, title.c_str(), WS_OVERLAPPEDWINDOW,
      Scale(origin.x, scale_factor), Scale(origin.y, scale_factor),
      Scale(size.width, scale_factor), Scale(size.height, scale_factor),
      nullptr, nullptr, GetModuleHandle(nullptr), this);

  if (!window) {
    return false;
  }

  if (frameless_) {
    // Borderless but resizable. Keep the full WS_OVERLAPPEDWINDOW style
    // (WS_CAPTION | WS_SYSMENU | WS_THICKFRAME | WS_MINIMIZEBOX |
    // WS_MAXIMIZEBOX): DWM, the hung-window ghost manager, Alt-Tab and the
    // taskbar all key off the standard styles to activate and switch to the
    // window. The frame is removed visually in WM_NCCALCSIZE instead of by
    // stripping styles (the VS Code / Chromium / Windows Terminal approach).
    //
    // DwmExtendFrameIntoClientArea with a 1px bottom glass margin keeps the
    // DWM shadow and the Windows 11 rounded corners while the client area
    // covers the rest of the window. The window stays fully opaque:
    // no Mica / Acrylic glass margins.
    MARGINS margins = {0, 0, 0, 1};
    DwmExtendFrameIntoClientArea(window, &margins);
    SetWindowPos(window, nullptr, 0, 0, 0, 0,
                 SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_FRAMECHANGED);
  }

  UpdateDarkMode(window);

  return OnCreate();
}

void Win32Window::SetFrameless(bool frameless) {
  frameless_ = frameless;
}

void Win32Window::SetMaximizeButtonRect(int right, int top, int width,
                                        int height) {
  // right/top/width/height arrive as logical pixels from the Dart title bar.
  // The cursor and client area below are physical pixels, so scale once here.
  const UINT dpi = GetDpiForWindow(window_handle_);
  const double scale = dpi > 0 ? dpi / 96.0 : 1.0;
  const int physical_right = static_cast<int>(right * scale);
  const int physical_top = static_cast<int>(top * scale);
  const int physical_width = static_cast<int>(width * scale);
  const int physical_height = static_cast<int>(height * scale);
  // right is the distance from the right edge of the client area.
  RECT client = GetClientArea();
  const int client_width = client.right - client.left;
  maximize_button_rect_.left = client_width - physical_right;
  maximize_button_rect_.right = maximize_button_rect_.left + physical_width;
  maximize_button_rect_.top = physical_top;
  maximize_button_rect_.bottom = physical_top + physical_height;
  maximize_button_set_ = true;
}

void Win32Window::SetWindowBackdrop(Backdrop /*backdrop*/, bool dark) {
  // Transparent materials are intentionally ignored: the window stays
  // opaque for responsiveness. Only the dark flag is honored.
  backdrop_dark_override_ = true;
  backdrop_dark_ = dark;
  if (window_handle_ == nullptr) {
    return;
  }
  UpdateDarkMode(window_handle_);
}

bool Win32Window::Show() {
  return ShowWindow(window_handle_, SW_SHOWNORMAL);
}

// static
LRESULT CALLBACK Win32Window::WndProc(HWND const window,
                                      UINT const message,
                                      WPARAM const wparam,
                                      LPARAM const lparam) noexcept {
  if (message == WM_NCCREATE) {
    auto window_struct = reinterpret_cast<CREATESTRUCT*>(lparam);
    SetWindowLongPtr(window, GWLP_USERDATA,
                     reinterpret_cast<LONG_PTR>(window_struct->lpCreateParams));

    auto that = static_cast<Win32Window*>(window_struct->lpCreateParams);
    EnableFullDpiSupportIfAvailable(window);
    that->window_handle_ = window;
  } else if (Win32Window* that = GetThisFromHandle(window)) {
    return that->MessageHandler(window, message, wparam, lparam);
  }

  return DefWindowProc(window, message, wparam, lparam);
}

LRESULT
Win32Window::MessageHandler(HWND hwnd,
                            UINT const message,
                            WPARAM const wparam,
                            LPARAM const lparam) noexcept {
  switch (message) {
    case WM_DESTROY:
      window_handle_ = nullptr;
      Destroy();
      if (quit_on_close_) {
        PostQuitMessage(0);
      }
      return 0;

    case WM_DPICHANGED: {
      auto newRectSize = reinterpret_cast<RECT*>(lparam);
      LONG newWidth = newRectSize->right - newRectSize->left;
      LONG newHeight = newRectSize->bottom - newRectSize->top;

      SetWindowPos(hwnd, nullptr, newRectSize->left, newRectSize->top, newWidth,
                   newHeight, SWP_NOZORDER | SWP_NOACTIVATE);

      return 0;
    }
    case WM_SIZE: {
      RECT rect = GetClientArea();
      if (child_content_ != nullptr) {
        // Size and position the child window.
        MoveWindow(child_content_, rect.left, rect.top, rect.right - rect.left,
                   rect.bottom - rect.top, TRUE);
      }
      return 0;
    }

    case WM_ACTIVATE:
      // Forward activation to the Flutter child only when this window gains
      // activation. Grabbing focus while being deactivated (WA_INACTIVE)
      // fights the window that is supposed to come to the foreground, and
      // swallowing the message (return 0) breaks the normal activation
      // sequence used by Alt-Tab and the taskbar. Always fall through to
      // DefWindowProc.
      if (LOWORD(wparam) != WA_INACTIVE && child_content_ != nullptr) {
        SetFocus(child_content_);
      }
      break;

    case WM_NCCALCSIZE: {
      // Frameless: keep the standard styles but report no non-client area,
      // so the client rect covers the whole window and the Flutter title
      // bar paints flush to the top edge. wparam == TRUE delivers an
      // NCCALCSIZE_PARAMS whose rgrc[0] we adjust in place and return 0.
      if (!frameless_ || wparam != TRUE) break;
      if (IsZoomed(hwnd)) {
        // Maximized frameless windows overhang the monitor by the invisible
        // frame borders; clamp the client rect to the work area so the
        // taskbar (including auto-hide) is never covered. Multi-monitor and
        // mixed-DPI setups are resolved through the window's own monitor.
        HMONITOR monitor = MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST);
        if (monitor != nullptr) {
          MONITORINFO info{};
          info.cbSize = sizeof(info);
          if (GetMonitorInfo(monitor, &info)) {
            auto* params = reinterpret_cast<NCCALCSIZE_PARAMS*>(lparam);
            params->rgrc[0] = info.rcWork;
          }
        }
      }
      // Not maximized: keep rgrc[0] as proposed (0 inset on every edge, so
      // the title bar stays flush with the window top).
      return 0;
    }

    case WM_DWMCOLORIZATIONCOLORCHANGED:
      UpdateDarkMode(hwnd);
      return 0;

    case WM_NCPAINT:
      // Frameless: the client area already covers the whole window, so the
      // non-client area has nothing to paint. Skipping the default border
      // paint avoids the white flash at the edges while dragging.
      if (frameless_) return 0;
      break;

    case WM_ERASEBKGND:
      // The Flutter view paints every frame; erasing the background first
      // would flash white between frames during a live resize.
      if (frameless_) return 1;
      break;

    case WM_GETMINMAXINFO: {
      if (!frameless_) break;
      // Keep the maximized window inside the work area so the taskbar and
      // the auto-hide taskbar are not covered.
      HMONITOR monitor = MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST);
      if (!monitor) break;
      MONITORINFO info{};
      info.cbSize = sizeof(info);
      if (!GetMonitorInfo(monitor, &info)) break;
      auto* minmax = reinterpret_cast<MINMAXINFO*>(lparam);
      minmax->ptMaxPosition.x = info.rcWork.left - info.rcMonitor.left;
      minmax->ptMaxPosition.y = info.rcWork.top - info.rcMonitor.top;
      minmax->ptMaxSize.x = info.rcWork.right - info.rcWork.left;
      minmax->ptMaxSize.y = info.rcWork.bottom - info.rcWork.top;
      // Minimum 900x560 logical pixels. When the work area is smaller than
      // that, clamp to the work area so the window still fits the screen.
      const int work_w = info.rcWork.right - info.rcWork.left;
      const int work_h = info.rcWork.bottom - info.rcWork.top;
      UINT dpi = GetDpiForWindow(hwnd);
      const double scale = dpi > 0 ? dpi / 96.0 : 1.0;
      const long min_w = static_cast<long>(900 * scale);
      const long min_h = static_cast<long>(560 * scale);
      minmax->ptMinTrackSize.x = min_w < work_w ? min_w : work_w;
      minmax->ptMinTrackSize.y = min_h < work_h ? min_h : work_h;
      return 0;
    }

    case WM_NCHITTEST: {
      if (!frameless_) break;
      const LRESULT hit = HitTestNca(hwnd, wparam, lparam);
      if (hit != HTNOWHERE) return hit;
      break;
    }
  }

  return DefWindowProc(window_handle_, message, wparam, lparam);
}

LRESULT Win32Window::HitTestNca(HWND hwnd, WPARAM /*wparam*/,
                                LPARAM lparam) noexcept {
  POINT cursor = {GET_X_LPARAM(lparam), GET_Y_LPARAM(lparam)};
  if (!ScreenToClient(hwnd, &cursor)) return HTNOWHERE;

  RECT client = GetClientArea();
  const int width = client.right - client.left;
  const int height = client.bottom - client.top;
  const int x = cursor.x;
  const int y = cursor.y;

  // Logical-pixel constants scaled to the physical pixels used here.
  const UINT dpi = GetDpiForWindow(hwnd);
  const double scale = dpi > 0 ? dpi / 96.0 : 1.0;
  // Resize border thickness in logical pixels.
  const int border = static_cast<int>(6 * scale);
  // Caption height in logical pixels, matching WindowTitleBar.barHeight.
  const int caption = static_cast<int>(52 * scale);

  const bool left = x < border;
  const bool right = x >= width - border;
  const bool top_edge = y < border;
  const bool bottom = y >= height - border;

  // Edge and corner resize. The frame is removed, so only the runner can map
  // these zones; Flutter never sees them.
  if (top_edge && left) return HTTOPLEFT;
  if (top_edge && right) return HTTOPRIGHT;
  if (bottom && left) return HTBOTTOMLEFT;
  if (bottom && right) return HTBOTTOMRIGHT;
  if (left) return HTLEFT;
  if (right) return HTRIGHT;
  if (top_edge) return HTTOP;
  if (bottom) return HTBOTTOM;

  // Only the maximize button returns HTMAXBUTTON so Windows 11 shows Snap
  // Layouts on hover. Everything else in the caption band must stay client
  // area: the Flutter child window paints the search field and the minimize
  // / maximize / close buttons there, and a HTCAPTION here would swallow
  // their mouse input. Empty-space dragging is handled by Flutter
  // windowManager.startDragging, not by HTCAPTION.
  if (y < caption && maximize_button_set_ &&
      x >= maximize_button_rect_.left && x < maximize_button_rect_.right &&
      y >= maximize_button_rect_.top && y < maximize_button_rect_.bottom) {
    return HTMAXBUTTON;
  }
  return HTCLIENT;
}

void Win32Window::Destroy() {
  OnDestroy();

  if (window_handle_) {
    DestroyWindow(window_handle_);
    window_handle_ = nullptr;
  }
  if (g_active_window_count == 0) {
    WindowClassRegistrar::GetInstance()->UnregisterWindowClass();
  }
}

Win32Window* Win32Window::GetThisFromHandle(HWND const window) noexcept {
  return reinterpret_cast<Win32Window*>(
      GetWindowLongPtr(window, GWLP_USERDATA));
}

void Win32Window::SetChildContent(HWND content) {
  child_content_ = content;
  SetParent(content, window_handle_);
  RECT frame = GetClientArea();

  MoveWindow(content, frame.left, frame.top, frame.right - frame.left,
             frame.bottom - frame.top, true);

  SetFocus(child_content_);
}

RECT Win32Window::GetClientArea() {
  RECT frame;
  GetClientRect(window_handle_, &frame);
  return frame;
}

HWND Win32Window::GetHandle() {
  return window_handle_;
}

void Win32Window::SetQuitOnClose(bool quit_on_close) {
  quit_on_close_ = quit_on_close;
}

bool Win32Window::OnCreate() {
  // No-op; provided for subclasses.
  return true;
}

void Win32Window::OnDestroy() {
  // No-op; provided for subclasses.
}

void Win32Window::UpdateDarkMode(HWND window) const {
  BOOL enable_dark_mode = FALSE;
  if (backdrop_dark_override_) {
    // The Dart title bar reports the effective app theme; once it does, it
    // wins over the system setting.
    enable_dark_mode = backdrop_dark_ ? TRUE : FALSE;
  } else {
    DWORD light_mode;
    DWORD light_mode_size = sizeof(light_mode);
    LSTATUS result = RegGetValue(HKEY_CURRENT_USER, kGetPreferredBrightnessRegKey,
                                 kGetPreferredBrightnessRegValue,
                                 RRF_RT_REG_DWORD, nullptr, &light_mode,
                                 &light_mode_size);

    if (result == ERROR_SUCCESS) {
      enable_dark_mode = light_mode == 0;
    }
  }
  DwmSetWindowAttribute(window, DWMWA_USE_IMMERSIVE_DARK_MODE,
                        &enable_dark_mode, sizeof(enable_dark_mode));
}
