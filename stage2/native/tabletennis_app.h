// tabletennis_app.h - ReXGlue application configuration for Rockstar Games presents Table Tennis

#pragma once

#include <rex/cvar.h>
#include <cmath>
#include <cstdint>
#include <cstdlib>
#include <string>
#include <string_view>
#include <rex/filesystem.h>
#include "offline_menu_device.h"
#include "intro_skip.h"
#if defined(_WIN32)
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#endif
#if defined(__ANDROID__)
#include <SDL3/SDL_system.h>
#endif
#include <rex/logging.h>
#include <rex/memory.h>
#include <rex/system/xmemory.h>
#include <rex/rex_app.h>
#include <rex/ui/imgui_dialog.h>
#include <rex/ui/imgui_drawer.h>
#include <rex/ui/keybinds.h>
#include <rex/ui/window.h>
#include <imgui.h>

#include <cstring>
#if defined(__ANDROID__) || defined(__linux__)
#include <unistd.h>
#endif
#include <filesystem>
#include <fstream>
#include <memory>
#include <string>

REXCVAR_DECLARE(bool, show_fps);
REXCVAR_DECLARE(int32_t, framerate);
#include <atomic>
#include <algorithm>
#include <cstdlib>
extern std::atomic<float> g_tt_game_fps;
extern std::atomic<float> g_tt_game_worst_ms;

void TtStartProfiler();  // tt_profiler.cpp
void TtSetGuestTranslator(const uint8_t* (*translate)(uint32_t));
inline rex::memory::Memory* g_tt_memory = nullptr;

// Black Mesa Tennis logo, the same round badge as the
// README icon (tools/logo/make_logo.py): dot-grid paddles (grey and red, white handles) on a
// 6-pixel dot pitch, moved down 10/384 of the badge, inside a 3-row dotted border whose dots
// are the handles' white, 10% darker. One character per paddle dot, 7 colours (see colour);
// '.' = empty. Paddle dots are 4x4-pixel round dots drawn as whole-pixel rectangles so they
// stay sharp; the border dots sit on circles, so they are drawn as small filled circles.
// 40% brightness, drawn faint behind the loading text.
inline void TtDrawLoadingLogo(ImDrawList* draw, ImVec2 centre) {
  static const char* const kDots[] = {
      ".........ddddd...............RRRRRR........",
      ".......ggggggggg..........RRrrrrrrrrRR.....",
      "....dgggggggggggggd......rrrrrrrrrrrrrR....",
      "...dgggggggggggggggd...Rrrrrrrrrrrrrrrrr...",
      "..dgggggggggggggggggG.RrrrrrrrrrrrrrrrrrR..",
      "..ggggggggggggggggggGRrrrrrrrrrrrrrrrrrrrR.",
      "..gggggggggggggggggGRrrrrrrrrrrrrrrrrrrrrr.",
      ".ggggggggggggggggggrrrrrrrrrrrrrrrrrrrrrrr.",
      ".ggggggggggggggggggrrrrrrrrrrrrrrrrrrrrrrrr",
      "Ggggggggggggggggggrrrrrrrrrrrrrrrrrrrrrrrrr",
      "Ggggggggggggggggggrrrrrrrrrrrrrrrrrrrrrrrrr",
      "Gggggggggggggggggrrrrrrrrrrrrrrrrrrrrrrrrrr",
      "GgggggggggggggggGRrrrrrrrrrrrrrrrrrrrrrrrrr",
      "GgggggggggggggggGRrrrrrrrrrrrrrrrrrrrrrrrrr",
      ".gggggggggggggggGRrrrrrrrrrrrrrrrrrrrrrrrrr",
      ".gggggggggggggggGRrrrrrrrrrrrrrrrrrrrrrrrrR",
      ".gggggggggggggggGRrrrrrrrrrrrrrrrrrrrrrrrrR",
      "..gggggggggggggggrrrrrrrrrrrrrrrrrrrrrrrrr.",
      "..gggggggggggggggddrrrrrrrrrrrrrrrrrrrrrrR.",
      "...gggggggggggggggdlrRrrrrrrrrrrrrrrrrrrR..",
      "...gggggggggggggggdlwwRrrrrrrrrrrrrrrrrr...",
      "....ggggggggggggggGGwwwrrrrrrrrrrrrrrrrR...",
      "....dggggggggggggdGdwwwwwrRrrrrrrrrrrrR....",
      ".....dggggggggggdlwdwwwwwwwRrrrrrrrrrR.....",
      ".......ggggggGGgwwldwwwwwwwwrRrrrrrrR......",
      ".........gggdGdwwwwwwwwwwwwww.RRrr.........",
      ".............ddd..Gwwwwwww.................",
      "..................l..wwwg..................",
      "..................l..wwwdg.................",
      ".................l...wwd.l.................",
      "................l....wg...l................",
      "................l...wggg..gg...............",
      "...............l...lwlgw...ld..............",
      "..............ld...wl.gwl..dl..............",
      "..............w...ww...lw...l..............",
      ".............wwwwwww....wl..lw.............",
      ".............wwwwww.....lwwwww.............",
      "..............wwww.......wwwwwd............",
      "...............ww.........wwwd.............",
      "..........................GG...............",
  };
  constexpr int kRows = sizeof(kDots) / sizeof(kDots[0]);
  constexpr int kCols = 43, kPitch = 6;
  // One 4x4 round dot, row by row: {row, first x, end x}.
  static const int kRuns[][3] = {{0, 1, 3}, {1, 0, 4}, {2, 0, 4}, {3, 1, 3}};
  auto colour = [](char v) -> ImU32 {
    switch (v) {
      case 'r': return IM_COL32(76, 0, 2, 255);
      case 'R': return IM_COL32(36, 1, 1, 255);
      case 'g': return IM_COL32(56, 56, 55, 255);
      case 'G': return IM_COL32(37, 37, 35, 255);
      case 'd': return IM_COL32(17, 17, 15, 255);
      case 'w': return IM_COL32(100, 100, 100, 255);
      case 'l': return IM_COL32(81, 81, 80, 255);
      default: return 0;
    }
  };
  constexpr float kBadge = kCols * kPitch / 0.70f;  // the paddles fill 70% of the badge
  constexpr float kDot = 4.0f;
  const ImU32 ring = IM_COL32(90, 90, 90, 255);  // 252 * 0.9 (border) * 0.4 (faint)
  for (int j = 0; j < 3; j++) {
    const float rad = kBadge / 2 - kDot / 2 - j * kPitch;
    const int n = static_cast<int>(std::lround(2 * 3.14159265f * rad / kPitch));
    for (int i = 0; i < n; i++) {
      const float a = 2 * 3.14159265f * (i + 0.5f * (j % 2)) / n;
      draw->AddCircleFilled(ImVec2(centre.x + rad * std::cos(a), centre.y + rad * std::sin(a)),
                            kDot / 2, ring, 8);
    }
  }
  const float left = std::floor(centre.x - kCols * kPitch / 2.0f);
  const float top = std::floor(centre.y - kRows * kPitch / 2.0f + kBadge * 10.0f / 384.0f);
  for (int r = 0; r < kRows; r++) {
    for (int c = 0; c < kCols; c++) {
      const ImU32 col = colour(kDots[r][c]);
      if (!col) continue;
      const float x = left + c * kPitch + 1, y = top + r * kPitch + 1;
      for (const auto& run : kRuns) {
        draw->AddRectFilled(ImVec2(x + run[1], y + run[0]), ImVec2(x + run[2], y + run[0] + 1), col);
      }
    }
  }
}

// The FPS counter, in the start screen's Scoreboard look (Board.java): a purple "FPS" tab and the
// frame rate in dot-matrix digits, mint from 55, amber from 30, red below. Sizes are pixels of a
// 1080-line screen, scaled to the screen's height, so it stays just above the player's score.
// The label is Silkscreen and the digits are VT323 (both SIL OFL), kept here as bitmaps and drawn
// as plain rectangles, so they're sharp and need no font.
inline void TtDrawFpsCounter(ImDrawList* draw, ImVec2 origin, float screen_height, int fps) {
  static const uint32_t kDigits[10][7] = {  // bit 0 = left; each row is 4 pixels high
      {0x00F80, 0x07060, 0x0F078, 0x0F078, 0x0F078, 0x07060, 0x00F80},
      {0x00F00, 0x00FE0, 0x00F00, 0x00F00, 0x00F00, 0x00F00, 0x07FF0},
      {0x07FE0, 0x0F038, 0x0F000, 0x03C00, 0x00F00, 0x001E0, 0x0FFF8},
      {0x07FE0, 0x0F078, 0x0F000, 0x07F00, 0x1F000, 0x0F078, 0x07FE0},
      {0x07E00, 0x079C0, 0x07860, 0x07838, 0x1FFFC, 0x0F800, 0x07800},
      {0x0FFF8, 0x00078, 0x03F78, 0x0F0F8, 0x1E000, 0x0F038, 0x03FE0},
      {0x07F00, 0x000F0, 0x00078, 0x07F78, 0x1E0FC, 0x1E0F0, 0x03F00},
      {0x0FFF8, 0x0F000, 0x07800, 0x03E00, 0x00F00, 0x00780, 0x001E0},
      {0x03FC0, 0x0F078, 0x0F078, 0x03FC0, 0x0F078, 0x0F078, 0x03FC0},
      {0x007E0, 0x07878, 0x1F878, 0x1E7F0, 0x1E000, 0x07800, 0x007F0},
  };
  static const char* const kLabel[5] = {  // each dot is 3 pixels
      "###...###....###.",
      "#.....#..#..#....",
      "###...###....##..",
      "#.....#........#.",
      "#.....#.....###..",
  };
  constexpr int kLeft = 40, kTop = 26, kHeight = 58, kBorder = 4;
  constexpr int kTab = 91, kSide = 20, kDigitWidth = 19;
  const float unit = screen_height / 1080.0f;
  auto rect = [&](int x0, int y0, int x1, int y1, ImU32 colour) {
    draw->AddRectFilled(ImVec2(origin.x + (kLeft + x0) * unit, origin.y + (kTop + y0) * unit),
                        ImVec2(origin.x + (kLeft + x1) * unit, origin.y + (kTop + y1) * unit),
                        colour);
  };
  const std::string number = std::to_string(fps);
  const int digits_x = kBorder + kTab + kSide;
  const int width = digits_x + int(number.size()) * kDigitWidth + kSide + kBorder - 1;
  rect(0, 0, width, kHeight, IM_COL32(46, 53, 36, 255));
  rect(kBorder, kBorder, width - kBorder, kHeight - kBorder, IM_COL32(11, 15, 9, 255));
  rect(kBorder, kBorder, kBorder + kTab, kHeight - kBorder, IM_COL32(90, 89, 166, 255));
  for (int row = 0; row < 5; ++row) {
    for (int dot = 0; kLabel[row][dot]; ++dot) {
      if (kLabel[row][dot] != '#') continue;
      const int x = kBorder + kSide + dot * 3, y = 22 + row * 3;
      rect(x, y, x + 3, y + 3, IM_COL32(244, 242, 255, 255));
    }
  }
  const ImU32 colour = fps >= 55   ? IM_COL32(191, 242, 204, 255)
                       : fps >= 30 ? IM_COL32(233, 169, 63, 255)
                                   : IM_COL32(224, 58, 40, 255);
  for (size_t i = 0; i < number.size(); ++i) {
    const auto& digit = kDigits[number[i] - '0'];
    for (int row = 0; row < 7; ++row) {
      const int y = 15 + row * 4;
      for (int x = 0; x < kDigitWidth; ++x) {
        if (!(digit[row] >> x & 1)) continue;
        int end = x;
        while (end < kDigitWidth && (digit[row] >> end & 1)) ++end;
        rect(digits_x + int(i) * kDigitWidth + x, y, digits_x + int(i) * kDigitWidth + end, y + 4,
             colour);
        x = end;
      }
    }
  }
}

class FpsOverlayDialog : public rex::ui::ImGuiDialog {
 public:
  explicit FpsOverlayDialog(rex::ui::ImGuiDrawer* drawer, ImFont* loading_font,
                            ImFont* loading_sub_font)
      : rex::ui::ImGuiDialog(drawer), loading_font_(loading_font),
        loading_sub_font_(loading_sub_font) {}

  void SetVisible(bool visible) { visible_ = visible; }
  bool IsVisible() const { return visible_; }
  void Toggle() { visible_ = !visible_; }

 protected:
  void OnDraw(ImGuiIO& io) override {
    tabletennis::intro::PollGamepads();
    if (tabletennis::intro::ShowTransition()) {
      const auto* viewport = ImGui::GetMainViewport();
      auto* draw = ImGui::GetForegroundDrawList();
      draw->AddRectFilled(viewport->Pos,
          ImVec2(viewport->Pos.x + viewport->Size.x, viewport->Pos.y + viewport->Size.y),
          IM_COL32(6, 8, 5, 255));
      TtDrawLoadingLogo(draw, ImVec2(viewport->Pos.x + viewport->Size.x * 0.5f,
                                     viewport->Pos.y + viewport->Size.y * 0.5f));
      if (loading_sub_font_) {
        // Start-screen look (Android launcher / title card): near-black, Silkscreen pixel font,
        // mint title, olive line under it, left-aligned and vertically centred. Positions are
        // whole pixels and the font is baked at whole multiples of its pixel grid, so the
        // glyphs stay sharp.
        const char* title = "Rockstar Table Tennis";
        const char* line = "Loading main menu...";
        const float title_px = loading_font_->LegacySize, line_px = loading_sub_font_->LegacySize;
        const float gap = std::floor(line_px * 0.6f);
        const float x = std::floor(viewport->Pos.x + viewport->Size.y * 0.08f);
        const float y = std::floor(viewport->Pos.y +
                                   (viewport->Size.y - (title_px + gap + line_px)) * 0.5f);
        draw->AddText(loading_font_, title_px, ImVec2(x, y), IM_COL32(191, 242, 204, 255), title);
        draw->AddText(loading_sub_font_, line_px, ImVec2(x, y + title_px + gap),
                      IM_COL32(138, 147, 122, 255), line);
      } else {
        const char* message = "LOADING MAIN MENU...";
        auto* font = loading_font_ ? loading_font_ : ImGui::GetFont();
        // Use the baked loading face size, independent of the smaller overlay font.
        const float font_size = loading_font_ ? loading_font_->LegacySize
                                              : ImGui::GetFontSize() * 3.0f;
        const auto size = font->CalcTextSizeA(font_size, FLT_MAX, 0.0f, message);
        draw->AddText(font, font_size,
                      ImVec2(viewport->Pos.x + (viewport->Size.x - size.x) * 0.5f,
                            viewport->Pos.y + (viewport->Size.y - size.y) * 0.5f),
                      IM_COL32(255, 255, 255, 255), message);
      }
    }
    // Pace presentation thread to target framerate limit
    int32_t target_fps = REXCVAR_GET(framerate);
#if defined(__ANDROID__)
    // The presenter itself paints once per new game frame (patch_sdk_vulkan_fixes.py F14),
    // so no cap here; the game is paced separately in the VdSwap hook.
    target_fps = 0;
#endif
    if (target_fps > 0) {
      using clock = std::chrono::steady_clock;
      static auto last_draw = clock::now();
      const auto target_dur = std::chrono::nanoseconds(1'000'000'000LL / target_fps);
      auto now = clock::now();
      auto elapsed = now - last_draw;
      if (elapsed < target_dur) {
        auto sleep_dur = target_dur - elapsed;
        if (sleep_dur > std::chrono::milliseconds(2)) {
          std::this_thread::sleep_for(sleep_dur - std::chrono::milliseconds(1));
        }
        while (clock::now() - last_draw < target_dur) {
#if defined(_M_X64) || defined(__x86_64__)
          _mm_pause();
#endif
        }
      }
      last_draw = clock::now();
    }

    static int perf_log_counter = 0;
    if (++perf_log_counter % 120 == 0) {
      REXLOG_INFO("PERF TICK: Current FPS: {:.1f} ({:.2f} ms)", io.Framerate, (io.Framerate > 0.0f ? 1000.0f / io.Framerate : 0.0f));
    }

    // Not over the loading screen. A red 0 is kept on purpose: it shows the game has stopped
    // drawing (v107's black screen).
    if (!visible_ || tabletennis::intro::ShowTransition()) {
      return;
    }

    const int fps = std::max(0, int(std::lround(g_tt_game_fps.load())));
    const auto* viewport = ImGui::GetMainViewport();
    TtDrawFpsCounter(ImGui::GetForegroundDrawList(), viewport->Pos, viewport->Size.y, fps);
  }

 private:
  ImFont* loading_font_ = nullptr;
  ImFont* loading_sub_font_ = nullptr;  // set only when the start-screen font is available
  bool visible_ = false;
};

class TabletennisApp : public rex::ReXApp {
 public:
  TabletennisApp(rex::ui::WindowedAppContext& ctx, const std::string_view name,
                 const rex::PPCImageInfo& ppc_info)
      : rex::ReXApp(ctx, name, ppc_info) {
    rex::cvar::SetFlagByName("protect_zero", "false");
    rex::cvar::SetFlagByName("gpu_allow_invalid_fetch_constants", "true");
  }

  ~TabletennisApp() override {
    tabletennis::intro::Uninstall();
    rex::ui::UnregisterBind("bind_toggle_fps");
    rex::ui::UnregisterBind("bind_quit_game");
    if (imgui_drawer_ && fps_overlay_) {
      imgui_drawer_->RemoveDialog(fps_overlay_.get());
    }
    fps_overlay_.reset();
  }

  static std::unique_ptr<rex::ui::WindowedApp> Create(
      rex::ui::WindowedAppContext& ctx) {
    return std::unique_ptr<TabletennisApp>(new TabletennisApp(ctx, "tabletennis",
        PPCImageConfig));
  }

 protected:
  void OnConfigurePaths(rex::PathConfig& paths) override {
    rex::cvar::SetFlagByName("protect_zero", "false");
    rex::cvar::SetFlagByName("gpu_allow_invalid_fetch_constants", "true");

#if defined(__ANDROID__)
    // On Android the .so lives in a read-only install dir. Game data, settings.ini
    // and the ISO live in the app's external files dir (Android/data/<pkg>/files).
    std::filesystem::path exe_dir;
    if (const char* ext = SDL_GetAndroidExternalStoragePath()) exe_dir = ext;
    auto root_dir = exe_dir / "game";
#else
    auto exe_dir = rex::filesystem::GetExecutableFolder();
    auto root_dir = exe_dir.parent_path();
#endif

    // Scan settings.ini in executable folder
    std::filesystem::path settings_path = exe_dir / "settings.ini";
    if (std::filesystem::exists(settings_path)) {
      std::ifstream ini_file(settings_path);
      std::string line;
      while (std::getline(ini_file, line)) {
        if (line.rfind("iso_path=", 0) == 0 && (paths.game_data_root.empty() || !std::filesystem::exists(paths.game_data_root))) {
          std::string val = line.substr(9);
          while (!val.empty() && (val.back() == '\r' || val.back() == '\n' || val.back() == ' ' || val.back() == '"')) val.pop_back();
          if (!val.empty() && val.front() == '"') val = val.substr(1);
          if (!val.empty() && std::filesystem::exists(val)) {
            paths.game_data_root = val;
            REXLOG_INFO("TabletennisApp: Found ISO from settings.ini: {}", paths.game_data_root.string());
          }
        } else if (line.rfind("framerate=", 0) == 0) {
          std::string val = line.substr(10);
          try {
            int target = std::stoi(val);
            if (target >= 0) {
              REXCVAR_SET(framerate, target);
              REXLOG_INFO("TabletennisApp: Target framerate from settings.ini: {} FPS", target);
            }
          } catch (...) {}
        }
      }
    }

    // Auto-detect ISO if still empty
    if (paths.game_data_root.empty() || !std::filesystem::exists(paths.game_data_root)) {
      for (const auto& dir : {exe_dir, root_dir}) {
        if (std::filesystem::exists(dir)) {
          for (const auto& entry : std::filesystem::directory_iterator(dir)) {
            if (entry.is_regular_file() && entry.path().extension() == ".iso") {
              paths.game_data_root = entry.path();
              REXLOG_INFO("TabletennisApp: Auto-detected ISO: {}", paths.game_data_root.string());
              break;
            }
          }
        }
        if (!paths.game_data_root.empty()) break;
      }
    }

    // Set isolated user_data and cache directories
    if (paths.user_data_root.empty() || paths.user_data_root == rex::filesystem::GetUserFolder() / GetName()) {
      auto custom_user = root_dir / "user_data";
      if (std::filesystem::exists(custom_user) || std::filesystem::exists(root_dir / "reports")) {
        paths.user_data_root = custom_user;
      }
    }

    if (paths.cache_root.empty() || paths.cache_root == paths.user_data_root / "cache") {
      auto custom_cache = root_dir / "cache";
      if (std::filesystem::exists(custom_cache) || std::filesystem::exists(root_dir / "reports")) {
        paths.cache_root = custom_cache;
      }
    }

    // Validate ISO if specified
    if (!paths.game_data_root.empty() && std::filesystem::is_regular_file(paths.game_data_root)) {
      ValidateIsoSource(paths.game_data_root);
    }
  }

  void OnPreSetup(rex::RuntimeConfig& config) override {
#if defined(__ANDROID__) || defined(__linux__)
    // Record the launcher's settings and every TT_* switch in the game log.
    if (const char* described = std::getenv("TT_SETTINGS")) {
      REXLOG_INFO("tt: session settings: {}", described);
    }
    for (char** env = environ; env && *env; ++env) {
      if (std::strncmp(*env, "TT_", 3) == 0 && std::strncmp(*env, "TT_SETTINGS=", 12) != 0) {
        REXLOG_INFO("tt: env {}", *env);
      }
    }
#endif
    rex::cvar::SetFlagByName("protect_zero", "false");
    rex::cvar::SetFlagByName("gpu_allow_invalid_fetch_constants", "true");
    if (config.gpu_plugin.empty()) {
      config.gpu_plugin = "xenos";
    }

    // Always keep guest video mode refresh rate at 60.0 Hz.
    // This ensures guest VBlank interrupts fire at 60Hz so video player,
    // audio clocks, and menu background matches run at normal 1.0x real-time speed.
    rex::cvar::SetFlagByName("video_mode_refresh_rate", "60.0");

    int32_t target_hz = REXCVAR_GET(framerate);
    if (target_hz != 60) {
      // High refresh rate / uncapped presentation via D3D12 tearing
      rex::cvar::SetFlagByName("vsync", "false");
#if defined(_WIN32)
      rex::cvar::SetFlagByName("d3d12_allow_variable_refresh_rate_and_tearing", "true");
#endif
      REXLOG_INFO("TabletennisApp::OnPreSetup - High Framerate Mode: target {} FPS (vsync=false, guest_vblank=60Hz)", target_hz);
    } else {
      rex::cvar::SetFlagByName("vsync", "true");
      REXLOG_INFO("TabletennisApp::OnPreSetup - Standard 60 Hz VSync enabled");
    }

    REXLOG_INFO("TabletennisApp::OnPreSetup - GPU plugin: {}, protect_zero: false", config.gpu_plugin);
  }

  void OnPostLoadXexImage() override {
    auto vfs = runtime()->kernel_state()->file_system();
    if (vfs) {
      vfs->RegisterSymbolicLink("cache:", "\\Device\\Harddisk0\\Cache0");

#if defined(_WIN32)
      wchar_t exe_path_buf[MAX_PATH];
      GetModuleFileNameW(NULL, exe_path_buf, MAX_PATH);
      std::filesystem::path exe_dir = std::filesystem::path(exe_path_buf).parent_path();
#elif defined(__ANDROID__)
      std::filesystem::path exe_dir;
      if (const char* ext = SDL_GetAndroidExternalStoragePath()) exe_dir = ext;
#else
      std::filesystem::path exe_dir = rex::filesystem::GetExecutableFolder();
#endif
      std::filesystem::path flash_override = exe_dir / "assets" / "resource" / "flash";
      if (std::filesystem::exists(flash_override / "flash.rpf")) {
        if (auto* root = vfs->ResolvePath("game:")) {
          auto dev = std::make_unique<OfflineMenuDevice>(flash_override, root->device());
          if (dev->Initialize() && vfs->RegisterDevice(std::move(dev))) {
            vfs->UnregisterSymbolicLink("game:");
            vfs->UnregisterSymbolicLink("d:");
            vfs->RegisterSymbolicLink("game:", "\\Device\\TabletennisOfflineMenu");
            vfs->RegisterSymbolicLink("d:", "\\Device\\TabletennisOfflineMenu");
            REXLOG_INFO("Tabletennis: Offline main-menu override mounted from {}", flash_override.string());
          }
        }
      }
      if (auto entry = vfs->ResolvePath("game:\\assets\\resource\\flash\\flash.rpf")) {
        REXLOG_INFO("Tabletennis: flash.rpf resolves to device {} ({} bytes)",
                    entry->device()->mount_path(), entry->size());
      }
    }
  }

  void OnConfigureFonts(ImFontAtlas* atlas) override {
    // Keep the regular overlay font first. The loading message gets its own
    // TrueType face baked at 3x size, with extra raster resolution for DPI.
    if (atlas->Fonts.empty()) atlas->AddFontDefault();
#if defined(__ANDROID__)
    // The app copies the start screen's Silkscreen pixel font out of the APK and passes its
    // path in TT_UI_FONT. The font is 10.24 of its own pixels high, so 30.72 px and 20.48 px
    // give exactly 3 and 2 whole pixels per font pixel; no oversampling keeps the edges hard.
    if (const char* ui_font = std::getenv("TT_UI_FONT");
        ui_font && std::filesystem::exists(ui_font)) {
      ImFontConfig pixel;
      pixel.OversampleH = 1;
      pixel.OversampleV = 1;
      pixel.PixelSnapH = true;
      static const ImWchar pixel_ranges[] = {0x20, 0x7E, 0};
      loading_font_ = atlas->AddFontFromFileTTF(ui_font, 30.72f, &pixel, pixel_ranges);
      loading_sub_font_ = atlas->AddFontFromFileTTF(ui_font, 20.48f, &pixel, pixel_ranges);
      if (loading_font_ && loading_sub_font_) {
        REXLOG_INFO("Tabletennis: loading screen uses the start-screen font {}", ui_font);
        return;
      }
      loading_font_ = loading_sub_font_ = nullptr;
    }
#endif
#if defined(_WIN32)
    wchar_t windows_dir[MAX_PATH]{};
    if (!GetWindowsDirectoryW(windows_dir, MAX_PATH)) return;
    const auto font_dir = std::filesystem::path(windows_dir) / L"Fonts";
    const auto font_names = {L"seguisb.ttf", L"segoeui.ttf", L"arial.ttf"};
#else
    const std::filesystem::path font_dir = "/system/fonts";
    const auto font_names = {"Roboto-Medium.ttf", "Roboto-Regular.ttf", "DroidSans.ttf"};
#endif
    ImFontConfig config;
    config.OversampleH = 2;
    config.OversampleV = 2;
    config.PixelSnapH = false;
    config.RasterizerDensity = 2.0f;
    static const ImWchar ranges[] = {0x20, 0x7E, 0};
    for (const auto* filename : font_names) {
      const auto path = font_dir / filename;
      if (!std::filesystem::exists(path)) continue;
      loading_font_ = atlas->AddFontFromFileTTF(path.string().c_str(), 39.0f, &config, ranges);
      if (loading_font_) {
        REXLOG_INFO("Tabletennis: Loading text TrueType font: {} (39px, 2x raster density)", path.string());
        break;
      }
    }
  }

  void OnCreateDialogs(rex::ui::ImGuiDrawer* drawer) override {
    imgui_drawer_ = drawer;
    if (drawer) {
      fps_overlay_ = std::make_unique<FpsOverlayDialog>(drawer, loading_font_, loading_sub_font_);
      bool initial_visible = REXCVAR_GET(show_fps);
      fps_overlay_->SetVisible(initial_visible);
      drawer->AddDialog(fps_overlay_.get());
      REXLOG_INFO("TabletennisApp: FPS overlay created (initial state: {})", initial_visible ? "ON" : "OFF");
    }

    // Hotkey F10 toggles FPS overlay during gameplay
    rex::ui::RegisterBind("bind_toggle_fps", "F10", "Toggle In-Game FPS Counter", [this] {
      if (fps_overlay_) {
        fps_overlay_->Toggle();
        REXLOG_INFO("FPS counter toggled via F10: {}", fps_overlay_->IsVisible() ? "ON" : "OFF");
      }
    });

    // Hotkey ESC quits game cleanly to Windows
    rex::ui::RegisterBind("bind_quit_game", "Escape", "Quit Game", [this] {
      REXLOG_INFO("ESC pressed. Exiting cleanly...");
      if (window()) {
        window()->RequestClose();
      } else {
        std::_Exit(0);
      }
    });

    REXLOG_INFO("TabletennisApp: Binds for ESC (Quit) and F10 (FPS Toggle) are active");
  }

  void OnPostSetup() override {
    tabletennis::intro::Install();
    g_tt_memory = runtime()->memory();
    TtSetGuestTranslator([](uint32_t address) -> const uint8_t* {
      return g_tt_memory ? g_tt_memory->TranslateVirtual<const uint8_t*>(address) : nullptr;
    });
    TtStartProfiler();  // no-op unless the launcher set TT_PROFILE
    REXLOG_INFO("TabletennisApp::OnPostSetup - Runtime and VFS fully initialized");
  }

 private:
  void ValidateIsoSource(const std::filesystem::path& iso_path) {
    std::ifstream f(iso_path, std::ios::binary);
    if (!f.is_open()) {
      REXLOG_ERROR("Could not open ISO file: {}", iso_path.string());
      return;
    }

    // Check GDFX magic at sector 32 of game partition (offset 0xFDA0000 in XGD2)
    f.seekg(0xFDA0000);
    char magic[20] = {0};
    f.read(magic, 20);
    if (std::memcmp(magic, "MICROSOFT*XBOX*MEDIA", 20) == 0) {
      REXLOG_INFO("ISO validation PASSED: GDFX filesystem identified at sector 32 (offset 0xFDA0000)");
    } else {
      REXLOG_WARN("ISO validation WARNING: GDFX magic not found at 0xFDA0000. Image may be corrupt or non-standard.");
    }
  }

  ImFont* loading_font_ = nullptr;
  ImFont* loading_sub_font_ = nullptr;
  std::unique_ptr<FpsOverlayDialog> fps_overlay_;
  rex::ui::ImGuiDrawer* imgui_drawer_ = nullptr;
};
