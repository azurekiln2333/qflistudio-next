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

/// Window attribute for the Windows 11 22H2 system backdrop material.
///
/// Redefined in case the developer's machine has a Windows SDK older than
/// version 10.0.22621.0. DWM rejects the attribute on older OS builds, so
/// setting it is always safe.
#ifndef DWMWA_SYSTEMBACKDROP_TYPE
#define DWMWA_SYSTEMBACKDROP_TYPE 38
#endif

// DWM_SYSTEMBACKDROP_TYPE values from dwmapi.h (SDK 10.0.22621+). Mirrored
// as local constants so older SDK headers still compile.
constexpr DWORD kSystemBackdropNone = 1;     // DWMSBT_NONE
constexpr DWORD kSystemBackdropMica = 2;     // DWMSBT_MAINWINDOW
constexpr DWORD kSystemBackdropAcrylic = 3;  // DWMSBT_TRANSIENTWINDOW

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
    // 窗口背景刷用柔和底色，替代刺眼纯白：消除引擎首帧渲染前的白屏闪烁，
    // 同时作为 Mica / Acrylic 不可用时的兜底背景。
    window_class.hbrBackground = CreateSolidBrush(RGB(244, 247, 246));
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
    // Borderless but resizable: keep WS_THICKFRAME so edge resize works,
    // remove the caption and system menu. WM_NCHITTEST maps the caption and
    // button zones manually.
    LONG_PTR style = GetWindowLongPtr(window, GWL_STYLE);
    style &= ~(WS_CAPTION | WS_SYSMENU);
    style |= WS_THICKFRAME | WS_MINIMIZEBOX | WS_MAXIMIZEBOX;
    SetWindowLongPtr(window, GWL_STYLE, style);
    // ApplyWindowBackdrop calls DwmExtendFrameIntoClientArea itself: full
    // glass when the OS supports the backdrop material, otherwise the 1px
    // strip that removes the remaining non-client border so the Flutter
    // title bar can paint flush to the window edge.
    ApplyWindowBackdrop(window);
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

void Win32Window::ApplyWindowBackdrop(HWND window) {
  DWORD type = kSystemBackdropNone;
  if (backdrop_ == Backdrop::kMica) {
    type = kSystemBackdropMica;
  } else if (backdrop_ == Backdrop::kAcrylic) {
    type = kSystemBackdropAcrylic;
  }
  // DWMWA_SYSTEMBACKDROP_TYPE requires Windows 11 22H2 (build 22621+). On
  // older builds the call fails; the window then keeps the 1px frame strip
  // and the soft background brush instead of flashing white or black.
  const HRESULT result = DwmSetWindowAttribute(
      window, DWMWA_SYSTEMBACKDROP_TYPE, &type, sizeof(type));
  const bool glass = SUCCEEDED(result) && type != kSystemBackdropNone;
  // Full-glass margins let DWM paint the material behind the client area.
  const MARGINS margins =
      glass ? MARGINS{-1, -1, -1, -1} : MARGINS{0, 0, 0, 1};
  backdrop_glass_ = glass;
  DwmExtendFrameIntoClientArea(window, &margins);
}

void Win32Window::SetWindowBackdrop(Backdrop backdrop, bool dark) {
  backdrop_ = backdrop;
  backdrop_dark_override_ = true;
  backdrop_dark_ = dark;
  if (window_handle_ == nullptr) {
    return;
  }
  ApplyWindowBackdrop(window_handle_);
  UpdateDarkMode(window_handle_);
  SetWindowPos(window_handle_, nullptr, 0, 0, 0, 0,
               SWP_NOMOVE | SWP_NOSIZE | SWP_NOZORDER | SWP_FRAMECHANGED);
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
      if (child_content_ != nullptr) {
        SetFocus(child_content_);
      }
      return 0;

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
      // Full glass: a colored GDI brush writes alpha=0 with non-zero RGB and
      // corrupts DWM composition. Black (0x00000000) is transparent glass.
      // GetStockObject borrows the brush; no GDI handle is created or leaked.
      if (backdrop_glass_) {
        RECT client = GetClientArea();
        FillRect(reinterpret_cast<HDC>(wparam), &client,
                 static_cast<HBRUSH>(GetStockObject(BLACK_BRUSH)));
        return 1;
      }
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
