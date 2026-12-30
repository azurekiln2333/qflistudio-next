#ifndef RUNNER_FLUTTER_WINDOW_H_
#define RUNNER_FLUTTER_WINDOW_H_

#include <flutter/dart_project.h>
#include <flutter/flutter_view_controller.h>
#include <flutter/method_channel.h>
#include <flutter/encodable_value.h>
#include <wrl/client.h>

#include <memory>

#include "win32_window.h"
#include "archive_share.h"

// A window that does nothing but host a Flutter view.
class FlutterWindow : public Win32Window {
 public:
  // Creates a new FlutterWindow hosting a Flutter view running |project|.
  explicit FlutterWindow(const flutter::DartProject& project);
  virtual ~FlutterWindow();

 protected:
  // Win32Window:
  bool OnCreate() override;
  void OnDestroy() override;
  LRESULT MessageHandler(HWND window, UINT const message, WPARAM const wparam,
                         LPARAM const lparam) noexcept override;

 private:
  // The project to run.
  flutter::DartProject project_;

  // The Flutter instance hosted by this window.
  std::unique_ptr<flutter::FlutterViewController> flutter_controller_;
  std::unique_ptr<flutter::MethodChannel<flutter::EncodableValue>> platform_channel_;
  std::unique_ptr<WindowsArchiveShare> archive_share_;

  // Sends queued directory drops to Dart and reports rejected input.
  std::unique_ptr<flutter::MethodChannel<flutter::EncodableValue>> drop_channel_;
  // Reports the maximize-button rectangle so WM_NCHITTEST can return
  // HTMAXBUTTON for Snap Layouts on Windows 11.
  std::unique_ptr<flutter::MethodChannel<flutter::EncodableValue>> title_bar_channel_;
  Microsoft::WRL::ComPtr<class FolderDrop> drop_target_;
  // False when RegisterDragDrop failed; takePending then reports UNAVAILABLE.
  bool drop_registered_ = false;
};

#endif  // RUNNER_FLUTTER_WINDOW_H_
