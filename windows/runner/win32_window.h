#ifndef RUNNER_WIN32_WINDOW_H_
#define RUNNER_WIN32_WINDOW_H_

#include <windows.h>

#include <functional>
#include <memory>
#include <string>

// A class abstraction for a high DPI-aware Win32 Window. Intended to be
// inherited from by classes that wish to specialize with custom
// rendering and input handling
class Win32Window {
 public:
  struct Point {
    unsigned int x;
    unsigned int y;
    Point(unsigned int x, unsigned int y) : x(x), y(y) {}
  };

  struct Size {
    unsigned int width;
    unsigned int height;
    Size(unsigned int width, unsigned int height)
        : width(width), height(height) {}
  };

  Win32Window();
  virtual ~Win32Window();

  // Creates a win32 window with |title| that is positioned and sized using
  // |origin| and |size|. New windows are created on the default monitor. Window
  // sizes are specified to the OS in physical pixels, hence to ensure a
  // consistent size this function will scale the inputted width and height as
  // as appropriate for the default monitor. The window is invisible until
  // |Show| is called. Returns true if the window was created successfully.
  bool Create(const std::wstring& title, const Point& origin, const Size& size);

  // Show the current window. Returns true if the window was successfully shown.
  bool Show();

  // Release OS resources associated with window.
  void Destroy();

  // Inserts |content| into the window tree.
  void SetChildContent(HWND content);

  // Returns the backing Window handle to enable clients to set icon and other
  // window properties. Returns nullptr if the window has been destroyed.
  HWND GetHandle();

  // If true, closing this window will quit the application.
  void SetQuitOnClose(bool quit_on_close);

  // Return a RECT representing the bounds of the current client area.
  RECT GetClientArea();

  // When true the window is frameless: no system title bar, edge resize and
  // Snap Layouts still work because WM_NCHITTEST maps the caption and button
  // zones. The Flutter title bar calls SetMaximizeButtonRect so the runner
  // can answer HTMAXBUTTON for that rectangle.
  void SetFrameless(bool frameless);
  void SetMaximizeButtonRect(int right, int top, int width, int height);

  // System backdrop material for Windows 11 22H2+. kMica is the default; on
  // older Windows the DWM call fails and the window keeps its soft solid
  // background, so the effect degrades without flashing white or black.
  enum class Backdrop { kNone, kMica, kAcrylic };

  // Applies a backdrop material and the effective dark-mode flag. Safe to
  // call before Create; it takes effect once the window handle exists.
  void SetWindowBackdrop(Backdrop backdrop, bool dark);

 protected:
  // Processes and route salient window messages for mouse handling,
  // size change and DPI. Delegates handling of these to member overloads that
  // inheriting classes can handle.
  virtual LRESULT MessageHandler(HWND window,
                                 UINT const message,
                                 WPARAM const wparam,
                                 LPARAM const lparam) noexcept;

  // Called when CreateAndShow is called, allowing subclass window-related
  // setup. Subclasses should return false if setup fails.
  virtual bool OnCreate();

  // Called when Destroy is called.
  virtual void OnDestroy();

  // Hit-test helper used by MessageHandler when frameless_. Returns the
  // HT* code for the point, or HTNOWHERE to let DefWindowProc decide.
  LRESULT HitTestNca(HWND window, WPARAM wparam, LPARAM lparam) noexcept;

 private:
  friend class WindowClassRegistrar;

  // OS callback called by message pump. Handles the WM_NCCREATE message which
  // is passed when the non-client area is being created and enables automatic
  // non-client DPI scaling so that the non-client area automatically
  // responds to changes in DPI. All other messages are handled by
  // MessageHandler.
  static LRESULT CALLBACK WndProc(HWND const window,
                                  UINT const message,
                                  WPARAM const wparam,
                                  LPARAM const lparam) noexcept;

  // Retrieves a class instance pointer for |window|
  static Win32Window* GetThisFromHandle(HWND const window) noexcept;

  // Applies backdrop_ to |window|: the DWMWA_SYSTEMBACKDROP_TYPE attribute
  // and the frame margins (full glass when the material is supported, the
  // frameless 1px strip otherwise).
  void ApplyWindowBackdrop(HWND window);

  // Applies the dark-mode window attribute: the explicit backdrop flag once
  // SetWindowBackdrop has been called, the system app theme before that.
  void UpdateDarkMode(HWND window) const;

  bool quit_on_close_ = false;

  // window handle for top level window.
  HWND window_handle_ = nullptr;

  // window handle for hosted content.
  HWND child_content_ = nullptr;

  // Frameless mode with custom hit-testing.
  bool frameless_ = false;

  // Backdrop material state. Defaults to Mica so the window gets a soft
  // native background even before Dart sends setWindowBackdrop.
  Backdrop backdrop_ = Backdrop::kMica;
  bool backdrop_dark_override_ = false;
  bool backdrop_dark_ = false;

  // True while DwmExtendFrameIntoClientArea uses full-glass margins: WM_ERASEBKGND
  // must then fill black, because under DWM glass 0x00000000 composits as
  // transparent while a colored GDI brush would corrupt the glass alpha.
  bool backdrop_glass_ = false;

  // Maximize-button rectangle in logical client coordinates (scaled to
  // physical pixels inside SetMaximizeButtonRect), right-aligned. When the
  // cursor is inside and frameless_ is true, WM_NCHITTEST returns
  // HTMAXBUTTON so Windows 11 shows Snap Layouts on hover.
  RECT maximize_button_rect_ = {0, 0, 0, 0};
  bool maximize_button_set_ = false;
};

#endif  // RUNNER_WIN32_WINDOW_H_
