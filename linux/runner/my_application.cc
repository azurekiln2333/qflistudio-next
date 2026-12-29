#include "my_application.h"

#include <flutter_linux/flutter_linux.h>
#ifdef GDK_WINDOWING_X11
#include <gdk/gdkx.h>
#endif

#include "flutter/generated_plugin_registrant.h"

struct _MyApplication {
  GtkApplication parent_instance;
  char** dart_entrypoint_arguments;
};

G_DEFINE_TYPE(MyApplication, my_application, GTK_TYPE_APPLICATION)

// Called when first Flutter frame received.
static void first_frame_cb(MyApplication* self, FlView* view) {
  gtk_widget_show(gtk_widget_get_toplevel(GTK_WIDGET(view)));
}

// Unsupported is explicit: do not pretend an open-folder or text operation
// is a native file share.
static void platform_method_call(FlMethodChannel* channel, FlMethodCall* call,
                                 gpointer user_data) {
  const gchar* method = fl_method_call_get_name(call);
  g_autoptr(FlMethodResponse) response = nullptr;
  if (g_strcmp0(method, "shareFile") == 0) {
    g_autoptr(FlValue) supported = fl_value_new_bool(FALSE);
    response = FL_METHOD_RESPONSE(fl_method_success_response_new(supported));
  } else if (g_strcmp0(method, "windowButtonLayout") == 0) {
    // Report the desktop's gtk-decoration-layout so the Dart title bar can
    // place minimize / maximize / close on the correct side. The setting
    // looks like "menu:minimize,maximize,close" (left of the colon is the
    // left side). Default: buttons on the right.
    g_autoptr(GtkSettings) settings = gtk_settings_get_default();
    g_autofree gchar* layout = nullptr;
    g_object_get(settings, "gtk-decoration-layout", &layout, nullptr);
    const gchar* value = layout != nullptr ? layout : "menu:minimize,maximize,close";
    response = FL_METHOD_RESPONSE(
        fl_method_success_response_new(fl_value_new_string(value)));
  } else {
    response = FL_METHOD_RESPONSE(fl_method_not_implemented_response_new());
  }
  fl_method_call_respond(call, response, nullptr);
}

// Implements GApplication::activate.
static void my_application_activate(GApplication* application) {
  MyApplication* self = MY_APPLICATION(application);
  GtkWindow* window =
      GTK_WINDOW(gtk_application_window_new(GTK_APPLICATION(application)));

  // The Flutter title bar draws its own caption buttons (window_manager
  // setAsFrameless removes the WM decoration). Button placement follows the
  // desktop's gtk-decoration-layout setting; the Dart side defaults to the
  // right and can query the setting through a platform channel if needed.
  gtk_window_set_title(window, "QFLIStudioN");
  gtk_window_set_decorated(window, FALSE);
  gtk_window_set_default_size(window, 1280, 720);

  // Translucent background for the desktop backdrop. Ask for an RGBA visual
  // only when the screen is composited; plain X11 without a compositor has
  // no alpha to blend with, so it keeps the default opaque visual instead.
  gtk_widget_set_app_paintable(GTK_WIDGET(window), TRUE);
  GdkScreen* screen = gtk_widget_get_screen(GTK_WIDGET(window));
  const gboolean composited =
      screen != nullptr && gdk_screen_is_composited(screen);
  if (composited) {
    GdkVisual* rgba_visual = gdk_screen_get_rgba_visual(screen);
    if (rgba_visual != nullptr) {
      gtk_widget_set_visual(GTK_WIDGET(window), rgba_visual);
    }
  }

  // Minimum 900x560, clamped to the work area when that is smaller.
  GdkGeometry hints{};
  hints.min_width = 900;
  hints.min_height = 560;
  GdkRectangle workarea{};
#if GTK_CHECK_VERSION(3, 22, 0)
  GdkDisplay* display = gtk_widget_get_display(GTK_WIDGET(window));
  GdkMonitor* monitor = gdk_display_get_primary_monitor(display);
  if (monitor != nullptr) {
    gdk_monitor_get_workarea(monitor, &workarea);
    if (workarea.width > 0 && workarea.width < hints.min_width) {
      hints.min_width = workarea.width;
    }
    if (workarea.height > 0 && workarea.height < hints.min_height) {
      hints.min_height = workarea.height;
    }
  }
#endif
  gtk_window_set_geometry_hints(window, nullptr, &hints,
                                static_cast<GdkWindowHints>(GDK_HINT_MIN_SIZE));

  g_autoptr(FlDartProject) project = fl_dart_project_new();
  fl_dart_project_set_dart_entrypoint_arguments(
      project, self->dart_entrypoint_arguments);

  FlView* view = fl_view_new(project);
  GdkRGBA background_color;
  // Transparent when composited so the desktop shows through translucent
  // Flutter colors; opaque black on non-composited X11, which has no alpha
  // to blend and would otherwise show window-content garbage.
  gdk_rgba_parse(&background_color, composited ? "#00000000" : "#000000");
  fl_view_set_background_color(view, &background_color);
  gtk_widget_show(GTK_WIDGET(view));
  gtk_container_add(GTK_CONTAINER(window), GTK_WIDGET(view));

  // Show the window when Flutter renders.
  // Requires the view to be realized so we can start rendering.
  g_signal_connect_swapped(view, "first-frame", G_CALLBACK(first_frame_cb),
                           self);
  gtk_widget_realize(GTK_WIDGET(view));

  fl_register_plugins(FL_PLUGIN_REGISTRY(view));
  g_autoptr(FlStandardMethodCodec) codec = fl_standard_method_codec_new();
  g_autoptr(FlMethodChannel) platform = fl_method_channel_new(
      fl_engine_get_binary_messenger(fl_view_get_engine(view)),
      "qflistudio/platform", FL_METHOD_CODEC(codec));
  fl_method_channel_set_method_call_handler(platform, platform_method_call, nullptr, nullptr);

  gtk_widget_grab_focus(GTK_WIDGET(view));
}

// Implements GApplication::local_command_line.
static gboolean my_application_local_command_line(GApplication* application,
                                                  gchar*** arguments,
                                                  int* exit_status) {
  MyApplication* self = MY_APPLICATION(application);
  // Strip out the first argument as it is the binary name.
  self->dart_entrypoint_arguments = g_strdupv(*arguments + 1);

  g_autoptr(GError) error = nullptr;
  if (!g_application_register(application, nullptr, &error)) {
    g_warning("Failed to register: %s", error->message);
    *exit_status = 1;
    return TRUE;
  }

  g_application_activate(application);
  *exit_status = 0;

  return TRUE;
}

// Implements GApplication::startup.
static void my_application_startup(GApplication* application) {
  // MyApplication* self = MY_APPLICATION(object);

  // Perform any actions required at application startup.

  G_APPLICATION_CLASS(my_application_parent_class)->startup(application);
}

// Implements GApplication::shutdown.
static void my_application_shutdown(GApplication* application) {
  // MyApplication* self = MY_APPLICATION(object);

  // Perform any actions required at application shutdown.

  G_APPLICATION_CLASS(my_application_parent_class)->shutdown(application);
}

// Implements GObject::dispose.
static void my_application_dispose(GObject* object) {
  MyApplication* self = MY_APPLICATION(object);
  g_clear_pointer(&self->dart_entrypoint_arguments, g_strfreev);
  G_OBJECT_CLASS(my_application_parent_class)->dispose(object);
}

static void my_application_class_init(MyApplicationClass* klass) {
  G_APPLICATION_CLASS(klass)->activate = my_application_activate;
  G_APPLICATION_CLASS(klass)->local_command_line =
      my_application_local_command_line;
  G_APPLICATION_CLASS(klass)->startup = my_application_startup;
  G_APPLICATION_CLASS(klass)->shutdown = my_application_shutdown;
  G_OBJECT_CLASS(klass)->dispose = my_application_dispose;
}

static void my_application_init(MyApplication* self) {}

MyApplication* my_application_new() {
  // Set the program name to the application ID, which helps various systems
  // like GTK and desktop environments map this running application to its
  // corresponding .desktop file. This ensures better integration by allowing
  // the application to be recognized beyond its binary name.
  g_set_prgname(APPLICATION_ID);

  return MY_APPLICATION(g_object_new(my_application_get_type(),
                                     "application-id", APPLICATION_ID, "flags",
                                     G_APPLICATION_NON_UNIQUE, nullptr));
}
